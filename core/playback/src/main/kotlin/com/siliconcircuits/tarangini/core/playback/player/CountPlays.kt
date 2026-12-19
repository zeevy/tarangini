/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.player

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import com.siliconcircuits.tarangini.core.domain.library.SongLookup
import com.siliconcircuits.tarangini.core.domain.repository.PlayHistory
import kotlin.math.ceil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Counts an item as played once [NEEDED_SHARE] of its length was heard, or [NEEDED_MS] when its
 * length is not known. Only time while the sound plays counts, so a jump forward adds nothing, and
 * time in pause does not count. An item is counted once each time it starts, so a song on repeat
 * counts again.
 *
 * @param lengthMs gives the length of the item that plays now, or null while it is not known. It is
 *   asked again at every step, because the player often tells the length only after the item started
 * @param played is told the queue id of the item that was heard
 */
internal class CountPlays(
    private val scope: CoroutineScope,
    private val lengthMs: () -> Long? = { null },
    private val played: suspend (mediaId: String) -> Unit,
) {
    private var item: String? = null
    private var isPlaying = false
    private var heardMs = 0L
    private var counted = false
    private var watch: Job? = null

    /** A new item starts, or the same one starts again. Null when nothing is loaded. */
    fun itemStarted(mediaId: String?) {
        item = mediaId
        heardMs = 0
        counted = false
        watchAgain()
    }

    /**
     * The player jumped to [toMs] in the same item. A jump back to the start is a new play, as when the song
     * that plays is tapped again in a list: that only goes back to the start of the loaded song.
     */
    fun sought(toMs: Long) {
        if (toMs < RESTART_MS) itemStarted(item)
    }

    /** Sound starts or stops. */
    fun playing(now: Boolean) {
        isPlaying = now
        watchAgain()
    }

    private fun watchAgain() {
        watch?.cancel()
        val heard = item
        if (!isPlaying || counted || heard == null) return
        watch = scope.launch {
            while (heardMs < neededMs()) {
                delay(STEP_MS)
                heardMs += STEP_MS
            }
            counted = true
            // The write is its own job: a pause or a skip right now ends the watch, but not the write.
            // A play that cannot be saved is lost. The music goes on.
            scope.launch { runCatching { played(heard) } }
        }
    }

    private fun neededMs(): Long = lengthMs()?.takeIf { it > 0 }?.let { ceil(it * NEEDED_SHARE).toLong() } ?: NEEDED_MS

    companion object {
        /** The part of a song that must be heard to count. Less is a skip. */
        const val NEEDED_SHARE = 0.2

        /** How long an item of unknown length must be heard to count. */
        const val NEEDED_MS = 10_000L

        /** A jump to a place before this is a jump to the start of the song. */
        const val RESTART_MS = 1_000L
        private const val STEP_MS = 1_000L
    }
}

/** Writes a song into the play history once a good part of it was heard. A stream is no song and is left out. */
internal fun playCounter(
    player: Player,
    scope: CoroutineScope,
    songs: SongLookup,
    history: PlayHistory,
): Player.Listener {
    val counter = CountPlays(scope, lengthMs = { player.duration.takeIf { it != C.TIME_UNSET } }) { mediaId ->
        songs.byMediaUri(listOf(mediaId))[mediaId]?.let { song -> history.songPlayed(song.id) }
    }
    return object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = counter.itemStarted(mediaItem?.mediaId)

        override fun onIsPlayingChanged(isPlaying: Boolean) = counter.playing(isPlaying)

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            val sameItem = oldPosition.mediaItemIndex == newPosition.mediaItemIndex
            if (reason == Player.DISCONTINUITY_REASON_SEEK && sameItem) counter.sought(newPosition.positionMs)
        }
    }
}
