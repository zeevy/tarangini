/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library.playlist

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.siliconcircuits.tarangini.core.domain.model.PlaylistSong
import com.siliconcircuits.tarangini.core.domain.model.QueueSource
import com.siliconcircuits.tarangini.core.domain.model.QueueSourceKind
import com.siliconcircuits.tarangini.core.domain.model.SongList
import com.siliconcircuits.tarangini.core.domain.playback.PlaybackController
import com.siliconcircuits.tarangini.core.domain.playlist.PlaylistFiles
import com.siliconcircuits.tarangini.core.domain.repository.LibraryRepository
import com.siliconcircuits.tarangini.core.domain.repository.PlaylistRepository
import com.siliconcircuits.tarangini.feature.library.list.PagedList
import com.siliconcircuits.tarangini.feature.library.list.attempt
import com.siliconcircuits.tarangini.feature.library.navigation.PlaylistRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch

/**
 * One playlist: its name and its songs in order.
 *
 * @property name the name now; it changes after a rename
 * @property isGone true once the playlist was removed, here or elsewhere; the screen then closes
 */
internal data class PlaylistUiState(val name: String, val isGone: Boolean = false)

@HiltViewModel
internal class PlaylistViewModel @Inject constructor(
    saved: SavedStateHandle,
    private val playlists: PlaylistRepository,
    library: LibraryRepository,
    private val playback: PlaybackController,
    files: PlaylistFiles,
    private val services: PlaylistSongServices,
) : ViewModel() {
    private val playlistId: Long = checkNotNull(saved[PlaylistRoute.PLAYLIST_ID])

    /** Writes this playlist to a file. */
    val export = PlaylistFileExport(viewModelScope, files, playlistId)

    /** Downloads the cloud songs of this playlist, or removes those downloads. */
    val downloads = PlaylistDownloads(viewModelScope, services.downloads) {
        playlists.wholeList(playlistId).map { it.song }
    }

    /** The actions of a song row. A tap is handled by the screen, which plays from the place. */
    val songActions = services.rows.rowActions(viewModelScope) { services.rows.urisOf(SongList.OfPlaylist(playlistId)) }

    private val shown = MutableStateFlow(PlaylistUiState(saved.get<String>(PlaylistRoute.NAME).orEmpty()))

    val state: StateFlow<PlaylistUiState> = shown.asStateFlow()

    val songs = PagedList(viewModelScope, PlaylistSong::itemId) { playlists.songs(playlistId, it) }

    init {
        // A rescan can take the file of a song away or bring it back.
        viewModelScope.launch {
            merge(playlists.changes(), library.changes()).collect {
                attempt {
                    val now = playlists.playlists().firstOrNull { it.id == playlistId }
                    shown.value = PlaylistUiState(now?.name ?: shown.value.name, isGone = now == null)
                    songs.refresh()
                }
            }
        }
    }

    fun rename(name: String) = change { playlists.rename(playlistId, name) }

    fun delete() = change { playlists.delete(playlistId) }

    fun remove(place: PlaylistSong) = change { playlists.remove(place.itemId) }

    /** Plays the playlist in its order from [from] on, or from its start. */
    fun play(from: PlaylistSong? = null) = start(shuffled = false, from)

    /** Plays the playlist in a new order each time. */
    fun shuffle() = start(shuffled = true, from = null)

    private fun start(shuffled: Boolean, from: PlaylistSong?) {
        viewModelScope.launch {
            val uris = attempt { services.rows.urisOf(SongList.OfPlaylist(playlistId)) }.getOrDefault(emptyList())
            val source = QueueSource.named(QueueSourceKind.PLAYLIST, state.value.name)
            when {
                uris.isEmpty() -> Unit

                shuffled -> playback.playShuffled(uris, source)

                // The Play button plays the playlist in its order; a tap on one song keeps the shuffle as it is.
                from == null -> playback.play(uris, 0, source, shuffle = false)

                else -> playback.play(uris, placeOf(from, uris), source)
            }
        }
    }

    /**
     * The place of a tapped row in [uris]. A song can be in a playlist twice, so the place on screen
     * counts first; when the list changed since it was read, the first place of the song is taken.
     */
    private fun placeOf(row: PlaylistSong, uris: List<String>): Int {
        val shownAt = songs.state.value.items.indexOfFirst { it.itemId == row.itemId }
        val sameSong = uris.getOrNull(shownAt) == row.song.mediaUri
        return if (sameSong) shownAt else uris.indexOf(row.song.mediaUri).coerceAtLeast(0)
    }

    private fun change(block: suspend () -> Unit) {
        viewModelScope.launch { attempt { block() } }
    }
}
