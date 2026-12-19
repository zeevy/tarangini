/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.siliconcircuits.tarangini.core.domain.model.Page
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.domain.repository.LibraryRepository
import com.siliconcircuits.tarangini.core.domain.repository.PlayHistory
import com.siliconcircuits.tarangini.feature.library.list.PagedList
import com.siliconcircuits.tarangini.feature.library.list.SongActions
import com.siliconcircuits.tarangini.feature.library.list.readOnLibraryChange
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

/**
 * The Recent, Most played and Never played lists of the Library tab. The first two are short (at
 * most [PlayHistory.MAX_RECENT] songs), so each is read in one go. Never played is read page by
 * page, as the Songs list is. All are read again after every play and every library change.
 */
@HiltViewModel
internal class HistoryViewModel @Inject constructor(
    private val history: PlayHistory,
    library: LibraryRepository,
    private val actions: SongActions,
) : ViewModel() {
    val recent = HistoryPart(HistoryList.RECENT)
    val mostPlayed = HistoryPart(HistoryList.MOST_PLAYED)
    val neverPlayed = HistoryPart(HistoryList.NEVER_PLAYED)

    init {
        readOnLibraryChange(library) { refresh() }
        viewModelScope.launch { history.changes().collect { refresh() } }
    }

    /** The part of [list]. */
    fun part(list: HistoryList): HistoryPart = when (list) {
        HistoryList.RECENT -> recent
        HistoryList.MOST_PLAYED -> mostPlayed
        HistoryList.NEVER_PLAYED -> neverPlayed
    }

    private fun refresh() {
        recent.songs.refresh()
        mostPlayed.songs.refresh()
        neverPlayed.songs.refresh()
    }

    private suspend fun read(list: HistoryList, page: Page): List<Song> {
        // The first two are short and read whole; Never played can be the whole library, so it is paged.
        val songs = when (list) {
            HistoryList.RECENT -> history.recentSongs()
            HistoryList.MOST_PLAYED -> history.mostPlayedSongs()
            HistoryList.NEVER_PLAYED -> return history.neverPlayedSongs(page)
        }
        return songs.drop(page.offset).take(page.limit)
    }

    /**
     * One history list: its songs, the actions of its rows (a tap plays the song with the list as
     * the queue) and Play all, Shuffle and Add to queue.
     */
    inner class HistoryPart(list: HistoryList) {
        val songs = PagedList(viewModelScope, Song::id) { read(list, it) }
        val songActions = actions.rowActions(viewModelScope) { actions.urisOf { read(list, it) } }
        val play = actions.listPlay(viewModelScope) { actions.urisOf { read(list, it) } }
    }
}
