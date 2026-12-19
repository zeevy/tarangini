/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.siliconcircuits.tarangini.core.domain.library.LibraryLetters
import com.siliconcircuits.tarangini.core.domain.library.LibraryScanner
import com.siliconcircuits.tarangini.core.domain.library.ScanReason
import com.siliconcircuits.tarangini.core.domain.model.Album
import com.siliconcircuits.tarangini.core.domain.model.AlbumSort
import com.siliconcircuits.tarangini.core.domain.model.Artist
import com.siliconcircuits.tarangini.core.domain.model.Folder
import com.siliconcircuits.tarangini.core.domain.model.LetterIndex
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.domain.model.SongList
import com.siliconcircuits.tarangini.core.domain.model.SongSort
import com.siliconcircuits.tarangini.core.domain.model.toLetterIndex
import com.siliconcircuits.tarangini.core.domain.repository.LibraryRepository
import com.siliconcircuits.tarangini.core.domain.repository.SettingsRepository
import com.siliconcircuits.tarangini.feature.library.list.PagedList
import com.siliconcircuits.tarangini.feature.library.list.SongActions
import com.siliconcircuits.tarangini.feature.library.list.attempt
import com.siliconcircuits.tarangini.feature.library.list.readOnLibraryChange
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The Library tab: all songs, albums and artists, and the top folders. */
@HiltViewModel
internal class LibraryViewModel @Inject constructor(
    private val library: LibraryRepository,
    private val letters: LibraryLetters,
    private val settings: SettingsRepository,
    private val scanner: LibraryScanner,
    private val actions: SongActions,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val sort = MutableStateFlow(SongSort.TITLE)
    private val albumSort = saved.getStateFlow(ALBUM_SORT_KEY, AlbumSort.TITLE.name)
    private val topFolders = MutableStateFlow<List<Folder>?>(null)
    private val listLetters = MutableStateFlow<ListLetters?>(null)

    val songs = PagedList(viewModelScope, Song::id) { library.songs(sort.value, it) }
    val albums = PagedList(viewModelScope, Album::id) { library.albums(it, currentAlbumSort()) }
    val artists = PagedList(viewModelScope, Artist::id, library::artists)

    /** What the four lists show now. */
    val state: StateFlow<LibraryState> =
        combine(songs.state, albums.state, artists.state, topFolders, sort) { songs, albums, artists, folders, sort ->
            LibraryState(songs, albums, artists, folders, sort)
        }.combine(listLetters) { state, letters -> state.withLetters(letters) }
            .combine(albumSort) { state, albumSort -> state.withAlbumSort(albumSort.toAlbumSort()) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, LibraryState())

    /** A tap plays the song with all songs, in the order shown, as the queue. */
    val songActions = actions.rowActions(viewModelScope) { actions.urisOf(SongList.All(sort.value)) }

    init {
        // The phone tells nobody when the audio permission is allowed. This screen shows only
        // with the permission, so the first scan after the answer starts here. The cloud is only
        // listed when its scan is due: opening the tab must not cost a request each time.
        viewModelScope.launch { attempt { scanner.scan(ScanReason.CLOUD_IF_DUE) } }
        viewModelScope.launch {
            settings.songSort().collect { saved ->
                sort.value = saved
                songs.refresh(fromTop = true)
            }
        }
        readOnLibraryChange(library) { reload() }
    }

    /** Saves the order of the songs list. The list follows when the setting is stored. */
    fun setSort(sort: SongSort) {
        viewModelScope.launch { settings.setSongSort(sort) }
    }

    /** Saves the order of the albums list and reads the list again from the top. */
    fun setAlbumSort(sort: AlbumSort) {
        saved[ALBUM_SORT_KEY] = sort.name
        albums.refresh(fromTop = true)
    }

    /** Plays every song of the library in a random order. */
    fun shuffleAll() {
        actions.shuffle(viewModelScope) { actions.urisOf(SongList.All(SongSort.TITLE)) }
    }

    /** Looks for new and deleted files now. The lists follow by themselves. */
    fun rescan() {
        // A scan that fails must not end the screen. The scanner keeps what went wrong in its state.
        viewModelScope.launch { attempt { scanner.scan() } }
    }

    /** Reads the four lists again, after a read that failed. */
    fun retry() {
        viewModelScope.launch { reload() }
    }

    private suspend fun reload() {
        songs.refresh()
        albums.refresh()
        artists.refresh()
        // The letters count the same rows as the lists, so their sums are the sizes of the lists.
        listLetters.value = attempt {
            ListLetters(
                letters.ofSongs().toLetterIndex(),
                letters.ofAlbums().toLetterIndex(),
                letters.ofArtists().toLetterIndex(),
            )
        }.getOrNull() ?: listLetters.value
        // Folders that cannot be read show as none, with the button to look again.
        topFolders.value = attempt { library.folders(parentId = null) }.getOrElse { topFolders.value.orEmpty() }
    }

    private fun currentAlbumSort(): AlbumSort = albumSort.value.toAlbumSort()

    private companion object {
        const val ALBUM_SORT_KEY = "album_sort"
    }
}

private fun String.toAlbumSort(): AlbumSort = AlbumSort.entries.firstOrNull { it.name == this } ?: AlbumSort.TITLE

// The letters stand for the order by name only. In another order they would head the wrong rows.
private fun LibraryState.withLetters(read: ListLetters?): LibraryState {
    if (read == null) return this
    return copy(
        counts = ListCounts(read.songs.total, read.albums.total, read.artists.total),
        letters = ListLetters(
            songs = if (sort == SongSort.TITLE) read.songs else LetterIndex.None,
            albums = read.albums,
            artists = read.artists,
        ),
    )
}

private fun LibraryState.withAlbumSort(albumSort: AlbumSort): LibraryState = copy(
    albumSort = albumSort,
    letters = if (albumSort == AlbumSort.TITLE) letters else letters.copy(albums = LetterIndex.None),
)
