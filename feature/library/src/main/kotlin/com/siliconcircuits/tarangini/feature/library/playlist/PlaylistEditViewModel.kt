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
import com.siliconcircuits.tarangini.core.domain.repository.PlaylistRepository
import com.siliconcircuits.tarangini.feature.library.list.attempt
import com.siliconcircuits.tarangini.feature.library.navigation.PlaylistRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * A copy of a playlist that the person changes. Nothing is written before Save.
 *
 * @property rows the songs as they are on screen
 * @property original the ids of the places as they were read
 * @property ticked the ids of the ticked places
 * @property removed the ids of the places taken out on this screen
 * @property failed true when the playlist could not be read
 * @property isSaved true once the changes are written; the screen then closes
 */
internal data class PlaylistEditState(
    val rows: List<PlaylistSong> = emptyList(),
    val original: List<Long> = emptyList(),
    val ticked: Set<Long> = emptySet(),
    val removed: Set<Long> = emptySet(),
    val isLoading: Boolean = true,
    val failed: Boolean = false,
    val isSaved: Boolean = false,
) {
    /** True when Save would change the playlist. */
    val isChanged: Boolean get() = removed.isNotEmpty() || rows.map { it.itemId } != original
}

@HiltViewModel
internal class PlaylistEditViewModel @Inject constructor(
    saved: SavedStateHandle,
    private val playlists: PlaylistRepository,
) : ViewModel() {
    private val playlistId: Long = checkNotNull(saved[PlaylistRoute.PLAYLIST_ID])

    private val shown = MutableStateFlow(PlaylistEditState())

    val state: StateFlow<PlaylistEditState> = shown.asStateFlow()

    init {
        load()
    }

    /** Reads the playlist again, after a read that failed. */
    fun load() {
        shown.value = PlaylistEditState()
        viewModelScope.launch {
            val read = attempt { playlists.wholeList(playlistId) }
            val rows = read.getOrDefault(emptyList())
            shown.value = PlaylistEditState(rows, rows.map { it.itemId }, isLoading = false, failed = read.isFailure)
        }
    }

    fun tick(itemId: Long) = shown.update {
        it.copy(ticked = if (itemId in it.ticked) it.ticked - itemId else it.ticked + itemId)
    }

    /** Moves the row at [from] to the place [to]. */
    fun move(from: Int, to: Int) = shown.update {
        val rows = it.rows.toMutableList()
        rows.add(to, rows.removeAt(from))
        it.copy(rows = rows)
    }

    fun removeTicked() = shown.update { now ->
        now.copy(
            rows = now.rows.filterNot { it.itemId in now.ticked },
            removed = now.removed + now.ticked,
            ticked = emptySet(),
        )
    }

    fun save() {
        val now = shown.value
        viewModelScope.launch {
            attempt { playlists.edit(playlistId, now.rows.map { it.itemId }, now.removed) }
                .onSuccess { shown.update { it.copy(isSaved = true) } }
        }
    }
}
