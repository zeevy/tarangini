/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library.list

import com.siliconcircuits.tarangini.core.domain.library.SongAddresses
import com.siliconcircuits.tarangini.core.domain.library.SongRowSources
import com.siliconcircuits.tarangini.core.domain.model.Page
import com.siliconcircuits.tarangini.core.domain.model.QueueSource
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.domain.model.SongList
import com.siliconcircuits.tarangini.core.domain.playback.PlaybackController
import com.siliconcircuits.tarangini.core.domain.playback.PlaybackQueue
import com.siliconcircuits.tarangini.core.domain.repository.FavouriteRepository
import com.siliconcircuits.tarangini.core.domain.repository.PlaylistRepository
import com.siliconcircuits.tarangini.core.ui.component.SongRowActions
import com.siliconcircuits.tarangini.core.ui.component.SongRowActionsBuilder
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** What a tap on a song or on its menu does. Every list of songs uses it, so they all behave the same. */
internal class SongActions @Inject constructor(
    private val playback: PlaybackController,
    private val queue: PlaybackQueue,
    private val favourites: FavouriteRepository,
    private val playlists: PlaylistRepository,
    private val sources: SongRowSources,
    private val addresses: SongAddresses,
) {
    /**
     * The actions for the rows of one list. [uris] gives the media addresses of that list
     * in the order the screen shows it. A tap plays the song with the
     * whole list as the queue, and a second tap takes the place of a first
     * one that still reads the list. [source] names the list for now playing.
     */
    fun rowActions(
        scope: CoroutineScope,
        source: QueueSource? = null,
        uris: suspend () -> List<String>,
    ): SongRowActions {
        var starting: Job? = null
        val builder = SongRowActionsBuilder(playback, queue, favourites, playlists, sources)
        return builder.build(scope, onPlay = { song ->
            starting?.cancel()
            starting = scope.launch { play(song, source, uris) }
        })
    }

    /**
     * Play all, Shuffle and Add to queue for the whole list whose media addresses [uris] gives. [source] names the
     * list for now playing. Each Add to queue that added songs tells [ListPlay.added] how many. The
     * channel keeps only the last count, so a count nobody saw is not shown much later.
     */
    fun listPlay(scope: CoroutineScope, source: QueueSource? = null, uris: suspend () -> List<String>): ListPlay {
        val added = Channel<Int>(Channel.CONFLATED)
        return ListPlay(
            onPlay = { playAll(scope, source, uris) },
            onShuffle = { shuffle(scope, source, uris) },
            onAddToQueue = {
                scope.launch {
                    val found = attempt { uris() }.getOrDefault(emptyList())
                    if (found.isNotEmpty()) {
                        queue.addToEnd(found)
                        added.send(found.size)
                    }
                }
            },
            added = added.receiveAsFlow(),
        )
    }

    /** Plays the whole list whose media addresses [uris] gives in its order, from its first song. */
    fun playAll(scope: CoroutineScope, source: QueueSource? = null, uris: suspend () -> List<String>) {
        scope.launch {
            val found = attempt { uris() }.getOrDefault(emptyList())
            if (found.isNotEmpty()) playback.play(found, 0, source, shuffle = false)
        }
    }

    /** Plays the whole list whose media addresses [uris] gives in a random order, from a random song. */
    fun shuffle(scope: CoroutineScope, source: QueueSource? = null, uris: suspend () -> List<String>) {
        scope.launch {
            val found = attempt { uris() }.getOrDefault(emptyList())
            if (found.isNotEmpty()) playback.playShuffled(found, source)
        }
    }

    /**
     * The place of the song is looked up in what is read now, because the
     * list may have changed since the screen read it. A song that is not in
     * the list any more, or a list that cannot be read, plays the song alone.
     */
    private suspend fun play(song: Song, source: QueueSource?, uris: suspend () -> List<String>) {
        val found = attempt { uris() }.getOrDefault(emptyList())
        val index = found.indexOf(song.mediaUri)
        // A song played alone is not the list any more, so it has no source.
        if (index >= 0) playback.play(found, index, source) else playback.play(listOf(song.mediaUri))
    }

    /** The media addresses of the whole of [list], read with no song objects. */
    suspend fun urisOf(list: SongList): List<String> = addresses.mediaUris(list)

    /** The media addresses of a list that is no list of the library, read page by page through [read]. */
    suspend fun urisOf(read: suspend (Page) -> List<Song>): List<String> {
        val uris = mutableListOf<String>()
        do {
            val page = read(Page(Page.MAX_LIMIT, uris.size))
            uris += page.map { it.mediaUri }
        } while (page.size == Page.MAX_LIMIT)
        return uris
    }
}
