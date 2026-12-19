/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.player.queue

import com.siliconcircuits.tarangini.core.domain.library.SongLookup
import com.siliconcircuits.tarangini.core.domain.library.SongRowSources
import com.siliconcircuits.tarangini.core.domain.model.PlaybackItem
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.domain.playback.PlaybackController
import com.siliconcircuits.tarangini.core.domain.playback.PlaybackQueue
import com.siliconcircuits.tarangini.core.domain.repository.FavouriteRepository
import com.siliconcircuits.tarangini.core.domain.repository.PlaylistRepository
import com.siliconcircuits.tarangini.core.ui.component.SongRowActions
import com.siliconcircuits.tarangini.core.ui.component.SongRowActionsBuilder
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted

/**
 * What the song menu of a queue row needs.
 *
 * @property actions what the song sheet does for a song of the library, as in the Library tab
 * @property songOf the song of the library that a queue item plays, or null for a stream or an item
 * the library does not know; such an item gets only the queue lines
 */
internal class QueueMenu(val actions: SongRowActions, val songOf: suspend (PlaybackItem) -> Song?)

/**
 * Makes the song sheet of Up next. A queue item holds only the address it plays from, so the song is
 * looked up when the person opens the menu, one song at a time.
 */
internal class QueueSongMenu @Inject constructor(
    private val songs: SongLookup,
    private val queue: PlaybackQueue,
    private val playback: PlaybackController,
    private val favourites: FavouriteRepository,
    private val playlists: PlaylistRepository,
    private val sources: SongRowSources,
) {
    /** The menu with its actions tied to [scope]. */
    fun menuIn(scope: CoroutineScope) = QueueMenu(rowActions(scope), ::find)

    private fun rowActions(scope: CoroutineScope) =
        SongRowActionsBuilder(playback, queue, favourites, playlists, sources).build(
            scope,
            onPlay = { playback.play(listOf(it.mediaUri)) },
            // The sheet is open only for a short time, so the hearts are read only while it shows them.
            favouritesSharing = SharingStarted.WhileSubscribed(STOP_AFTER_MS),
        )

    private suspend fun find(item: PlaybackItem): Song? {
        if (item.isStream) return null
        return try {
            songs.byMediaUri(listOf(item.id))[item.id]
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private companion object {
        const val STOP_AFTER_MS = 5_000L
    }
}
