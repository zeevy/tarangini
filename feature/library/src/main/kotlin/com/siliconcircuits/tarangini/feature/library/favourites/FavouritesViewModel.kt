/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library.favourites

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.siliconcircuits.tarangini.core.domain.model.FavouriteSort
import com.siliconcircuits.tarangini.core.domain.model.QueueSource
import com.siliconcircuits.tarangini.core.domain.model.QueueSourceKind
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.domain.model.SongList
import com.siliconcircuits.tarangini.core.domain.repository.FavouriteRepository
import com.siliconcircuits.tarangini.core.domain.repository.LibraryRepository
import com.siliconcircuits.tarangini.feature.library.list.PagedList
import com.siliconcircuits.tarangini.feature.library.list.SongActions
import com.siliconcircuits.tarangini.feature.library.list.readOnLibraryChange
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/** The favourite songs, the one marked last first or A to Z. */
@HiltViewModel
internal class FavouritesViewModel @Inject constructor(
    private val favourites: FavouriteRepository,
    library: LibraryRepository,
    private val actions: SongActions,
) : ViewModel() {
    /** The order of the list. It is kept while the screen lives, not saved. */
    var sort by mutableStateOf(FavouriteSort.RECENT)
        private set

    val songs = PagedList(viewModelScope, Song::id) { favourites.songs(it, sort) }

    /** A tap plays the song with the favourites as the queue. */
    val songActions = actions.rowActions(viewModelScope, QueueSource(QueueSourceKind.FAVOURITES)) {
        actions.urisOf(SongList.Favourites(sort))
    }

    private val list = actions.listPlay(viewModelScope, QueueSource(QueueSourceKind.FAVOURITES)) {
        actions.urisOf(SongList.Favourites(sort))
    }

    /** How many songs "Add to queue" put in the queue, for the message. */
    val added = list.added

    /** Shows the list in the order [order] and reads it again. */
    fun sortBy(order: FavouriteSort) {
        if (order == sort) return
        sort = order
        songs.refresh()
    }

    /** Plays the favourites in the order they are shown. */
    fun play() = list.onPlay()

    /** Plays the favourites in a random order. */
    fun shuffle() = list.onShuffle()

    /** Adds the favourites to the end of the queue. */
    fun addToQueue() = list.onAddToQueue()

    init {
        // A rescan can take the file of a favourite away or bring it back.
        readOnLibraryChange(library) { songs.refresh() }
        // The first set is what the read above shows already.
        viewModelScope.launch { favourites.songIds().drop(1).collect { songs.refresh() } }
    }
}
