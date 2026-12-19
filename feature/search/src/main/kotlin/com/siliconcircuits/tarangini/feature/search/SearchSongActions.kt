/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.search

import com.siliconcircuits.tarangini.core.domain.library.SongRowSources
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.domain.playback.PlaybackController
import com.siliconcircuits.tarangini.core.domain.playback.PlaybackQueue
import com.siliconcircuits.tarangini.core.domain.repository.FavouriteRepository
import com.siliconcircuits.tarangini.core.domain.repository.PlaylistRepository
import com.siliconcircuits.tarangini.core.ui.component.SongRowActions
import com.siliconcircuits.tarangini.core.ui.component.SongRowActionsBuilder
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope

/** Builds the actions of a song row of the search results: play, queue, favourite, playlist, download. */
internal class SearchSongActions @Inject constructor(
    private val playback: PlaybackController,
    private val queue: PlaybackQueue,
    private val favourites: FavouriteRepository,
    private val playlists: PlaylistRepository,
    private val sources: SongRowSources,
) {
    /** The actions for a screen that lives in [scope]. A tap on a song calls [onPlay]. */
    fun create(scope: CoroutineScope, onPlay: (Song) -> Unit): SongRowActions =
        SongRowActionsBuilder(playback, queue, favourites, playlists, sources).build(scope, onPlay)
}
