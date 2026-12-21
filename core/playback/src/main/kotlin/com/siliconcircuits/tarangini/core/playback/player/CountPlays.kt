/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.player

import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import com.siliconcircuits.tarangini.core.domain.library.SongLookup
import com.siliconcircuits.tarangini.core.domain.playback.PlayCountTime
import com.siliconcircuits.tarangini.core.domain.repository.PlayHistory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Counts an item as played once the picked [PlayCountTime] of it was heard. A shorter item counts
 * near its end. Only time while the sound plays counts, so a jump forward adds nothing, and time in
 * pause does not count. An item is counted once each time it starts, so a song on repeat counts again.
 *
 * @param lengthMs gives the length of the item that plays now, or null while it is not known. It is
 *   asked again at every step, because the player often tells the length only after the item started
 * @param neededTime gives the picked time, asked again at every step
 * @param speed gives the playback speed, so the time heard is counted in song time
 * @param now the clock the time heard is read from. A timer alone is late by a little at every step,
 *   and a long song would end before it counts
 * @param played is told the queue id of the item that was heard
 */
internal class CountPlays(
    private val scope: CoroutineScope,
    private val lengthMs: () -> Long? = { null },
    private val neededTime: () -> PlayCountTime = { PlayCountTime.DEFAULT },
    private val speed: () -> Float = { 1f },
    private val now: () -> Long = SystemClock::elapsedRealtime,
    private val played: suspend (mediaId: String) -> Unit,
) {
    private var item: String? = null
    private var isPlaying = false
    private var heardMs = 0L

    /** Since when the sound of the item plays without being added to [heardMs] yet, or null. */
    private var since: Long? = null
    private var counted = false
    private var watch: Job? = null

    /** A new item starts, or the same one starts again. Null when nothing is loaded. */
    fun itemStarted(mediaId: String?) {
        item = mediaId
        since = null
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
    fun playing(on: Boolean) {
        if (!on) addHeard()
        isPlaying = on
        watchAgain()
    }

    /** Adds the time heard since the last step. The part of a step before a pause counts too. */
    private fun addHeard() {
        val from = since ?: return
        val to = now()
        heardMs += ((to - from) * speed()).toLong()
        since = to.takeIf { isPlaying }
    }

    private fun watchAgain() {
        watch?.cancel()
        val heard = item
        if (!isPlaying || counted || heard == null) {
            since = null
            return
        }
        if (since == null) since = now()
        watch = scope.launch {
            while (heardMs < neededMs()) {
                delay(STEP_MS)
                addHeard()
            }
            counted = true
            // The write is its own job: a pause or a skip right now ends the watch, but not the write.
            // A play that cannot be saved is lost. The music goes on.
            scope.launch { runCatching { played(heard) } }
        }
    }

    private fun neededMs(): Long {
        val picked = neededTime().seconds?.let { it * MS_PER_SECOND }
        val length = lengthMs()?.takeIf { it > 0 } ?: return picked ?: UNKNOWN_FULL_MS
        // The steps and the start of the next song never fit the length exactly, so the end is given some room.
        val nearEnd = (length - END_ROOM_MS).coerceAtLeast(length / 2)
        return minOf(picked ?: length, nearEnd)
    }

    companion object {
        /** The time needed for the full song when its length is not known. */
        const val UNKNOWN_FULL_MS = 10_000L

        /** How long before its end a song counts as heard in full. */
        const val END_ROOM_MS = 2_000L

        /** A jump to a place before this is a jump to the start of the song. */
        const val RESTART_MS = 1_000L
        private const val STEP_MS = 500L
        private const val MS_PER_SECOND = 1_000L
    }
}

/** Writes a song into the play history once the picked time of it was heard. A stream is no song and is left out. */
internal fun playCounter(
    player: Player,
    scope: CoroutineScope,
    songs: SongLookup,
    history: PlayHistory,
    neededTime: () -> PlayCountTime,
): Player.Listener {
    val counter = CountPlays(
        scope,
        lengthMs = { player.duration.takeIf { it != C.TIME_UNSET } },
        neededTime = neededTime,
        speed = { player.playbackParameters.speed },
    ) { mediaId ->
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
