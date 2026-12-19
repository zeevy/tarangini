/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.search

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.siliconcircuits.tarangini.core.domain.download.DownloadState
import com.siliconcircuits.tarangini.core.domain.download.SongDownloads
import com.siliconcircuits.tarangini.core.domain.model.SearchPlace
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.domain.playback.PlaybackController
import com.siliconcircuits.tarangini.core.domain.repository.SearchRepository
import com.siliconcircuits.tarangini.core.domain.search.RecentSearches
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The search screen: finds songs, albums and artists while the person types. */
@HiltViewModel
internal class SearchViewModel @Inject constructor(
    private val search: SearchRepository,
    private val recent: RecentSearches,
    private val playback: PlaybackController,
    private val downloads: SongDownloads,
    rowActions: SearchSongActions,
) : ViewModel() {
    /**
     * What is in the search field. A text field needs its text back in the
     * same moment it changes, or typed letters get lost, so this is Compose
     * state and not part of [state].
     */
    var text by mutableStateOf("")
        private set

    private val typed = MutableStateFlow("")
    private val found = MutableStateFlow(SearchUiState())
    private val picked = MutableStateFlow(SearchPlace.ALL)
    private val pickedKind = MutableStateFlow(SearchKind.ALL)

    /** The results with the recent searches. */
    val state: StateFlow<SearchUiState> = combine(found, recent.texts()) { now, saved -> now.copy(recent = saved) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, SearchUiState())

    /** Where the songs come from. The chip lights at once, before the results are in. */
    val place: StateFlow<SearchPlace> = picked.asStateFlow()

    /** Which group the chips show. The chip lights at once, before the results are in. */
    val kind: StateFlow<SearchKind> = pickedKind.asStateFlow()

    /** True when there is a cloud storage, so the songs can be narrowed to the phone, the cloud or the downloads. */
    val canPickPlace: Boolean get() = downloads.isAvailable

    /** A tap plays the song with the songs that were found as the queue, in the order shown. */
    val songActions = rowActions.create(viewModelScope, ::play)

    init {
        viewModelScope.launch { searchWhileTyping() }
    }

    /** Takes over what the person typed. The search follows after a short pause in typing. */
    fun onTextChange(new: String) {
        text = new.take(MAX_TEXT)
        typed.value = text
    }

    /** Narrows the songs to [place] and searches again at once. */
    fun onPlaceChange(place: SearchPlace) {
        picked.value = place
    }

    /** Shows only the group [kind], with more rows than the overview has, and searches again at once. */
    fun onKindChange(kind: SearchKind) {
        pickedKind.value = kind
    }

    /** Puts a text from the recent searches into the field. */
    fun onRecent(saved: String) = onTextChange(saved)

    /** Forgets the recent searches. */
    fun onClearRecent() {
        viewModelScope.launch { runCatching { recent.clear() } }
    }

    /**
     * Keeps the text that was searched in the recent searches, when it found something. It is
     * called when the person picks a result or presses the search key, so a text typed on the way
     * is not saved.
     */
    fun remember() {
        val now = found.value
        if (now.results?.isEmpty != false) return
        // A text that cannot be saved is only a missing line in the list.
        viewModelScope.launch { runCatching { recent.add(now.searched) } }
    }

    // mapLatest drops the search of a text that was typed over. It and flatMapLatest are still marked experimental.
    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun searchWhileTyping() {
        combine(
            typed.map { it.trim() }.distinctUntilChanged(),
            picked.flatMapLatest(::askAgainFor),
            pickedKind,
        ) { wanted, place, kind -> Ask(wanted, place, kind) }
            .mapLatest { ask ->
                if (ask.text.none(Char::isLetterOrDigit)) {
                    // Nothing to search for. The old results go at once, not after the pause.
                    SearchUiState(place = ask.place, kind = ask.kind)
                } else {
                    // Only a new text waits for the pause in typing; a new chip or download is searched at once.
                    if (ask.text != found.value.searched) delay(TYPING_PAUSE_MS)
                    runCatching {
                        answerOf(ask.text, ask.place, ask.kind, search.search(ask.text, limitFor(ask.kind), ask.place))
                    }
                        .onFailure { if (it is CancellationException) throw it }
                        .getOrElse { SearchUiState(ask.text, failed = true, place = ask.place, kind = ask.kind) }
                }
            }
            .collect { found.value = it }
    }

    private class Ask(val text: String, val place: SearchPlace, val kind: SearchKind)

    /**
     * [place], once, and for the downloaded songs again each time a download is done or removed,
     * so a removed download leaves the list. A download that only moves on does not count.
     */
    private fun askAgainFor(place: SearchPlace): Flow<SearchPlace> = if (place == SearchPlace.DOWNLOADED) {
        downloads.states()
            .map { all -> all.filterValues { it.state == DownloadState.DONE }.keys }
            .distinctUntilChanged()
            .map { place }
            // Downloads that cannot be read must not stop the search: it runs once, and says if it fails.
            .catch { emit(place) }
    } else {
        flowOf(place)
    }

    /**
     * Plays [song] with the songs that were found as the queue. The overview shows only a few
     * songs, so when there are more, the queue is read again with all of them.
     */
    private fun play(song: Song) {
        remember()
        val now = found.value
        viewModelScope.launch {
            val shown = now.results?.songs.orEmpty()
            val queue = if (SearchKind.SONGS in now.more) {
                runCatching { search.search(now.searched, SearchRepository.MAX_LIMIT, now.place).songs }
                    .getOrDefault(shown)
            } else {
                shown
            }
            val uris = queue.map { it.mediaUri }
            val index = uris.indexOf(song.mediaUri)
            if (index >= 0) playback.play(uris, index) else playback.play(listOf(song.mediaUri))
        }
    }

    companion object {
        /**
         * The pause in typing before a search starts. Results must be there
         * 300 ms after the last key, and a search takes a few tens of them.
         */
        const val TYPING_PAUSE_MS = 200L

        /** The search itself reads no more than this many characters. */
        private const val MAX_TEXT = 256
    }
}
