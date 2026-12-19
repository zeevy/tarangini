/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import com.siliconcircuits.tarangini.core.domain.library.SongRowSources
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.domain.playback.PlaybackController
import com.siliconcircuits.tarangini.core.domain.playback.PlaybackQueue
import com.siliconcircuits.tarangini.core.domain.repository.FavouriteRepository
import com.siliconcircuits.tarangini.core.domain.repository.PlaylistRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Builds what the rows and the menu of a song do. The library, the search results and Up next use it,
 * so a song behaves the same everywhere. Only a tap differs, so each list gives its own.
 */
class SongRowActionsBuilder(
    private val playback: PlaybackController,
    private val queue: PlaybackQueue,
    private val favourites: FavouriteRepository,
    private val playlists: PlaylistRepository,
    private val sources: SongRowSources,
) {
    /**
     * The actions for a list whose work runs in [scope]. A tap on a song calls [onPlay].
     * [favouritesSharing] says how long the hearts are kept up to date.
     */
    fun build(
        scope: CoroutineScope,
        onPlay: (Song) -> Unit,
        favouritesSharing: SharingStarted = SharingStarted.Eagerly,
    ): SongRowActions = SongRowActions(
        onPlay = onPlay,
        onPlayNext = { queue.playNext(listOf(it.mediaUri)) },
        onAddToQueue = { queue.addToEnd(listOf(it.mediaUri)) },
        favourites = favourites.songIds().stateIn(scope, favouritesSharing, emptySet()),
        // A mark that cannot be saved leaves the row as it was. That says enough.
        onSetFavourite = { song, favourite ->
            scope.launch { attempt { favourites.setFavourite(song.id, favourite) } }
        },
        playlists = playlists.pickIn(scope),
        // The row lamp stops following the player a short while after the list closes.
        playing = playback.state.map { it.currentItem?.id }.distinctUntilChanged()
            .stateIn(scope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), null),
        downloads = sources.downloads.pickIn(scope),
        plays = { sources.history.playsOf(it.id) },
        offline = sources.offlineIn(scope),
    )
}
