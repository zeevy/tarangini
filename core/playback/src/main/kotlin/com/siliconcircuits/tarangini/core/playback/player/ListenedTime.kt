/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.player

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Adds up the time a person hears sound, for the Your stats screen. Only time while the sound plays
 * counts: a pause adds nothing, and one song adds at most its length in one play, so a song stuck
 * on a stalled stream or left on repeat in a pause is not counted as listening.
 *
 * The time is handed on in pieces: every [WRITE_MS], when the sound stops and when the item changes.
 * A play of the same song again starts a new count of its length.
 *
 * @param lengthMs the length of the item that plays now, or null while it is not known (no cap then)
 * @param inCar tells whether Android Auto shows the phone now; checked once a second
 * @param record is told the queue id of the item, the time heard and the part of it heard in the car
 */
internal class ListenedTime(
    private val scope: CoroutineScope,
    private val lengthMs: () -> Long? = { null },
    private val inCar: () -> Boolean = { false },
    private val record: suspend (mediaId: String?, ms: Long, carMs: Long) -> Unit,
) {
    private var item: String? = null
    private var isPlaying = false
    private var heardOfItem = 0L
    private var pendingMs = 0L
    private var pendingCarMs = 0L
    private var watch: Job? = null

    /** A new item starts, or the same one starts again. Null when nothing is loaded. */
    fun itemStarted(mediaId: String?) {
        pass()
        item = mediaId
        heardOfItem = 0
        watchAgain()
    }

    /** Sound starts or stops. */
    fun playing(now: Boolean) {
        isPlaying = now
        if (!now) pass()
        watchAgain()
    }

    private fun watchAgain() {
        watch?.cancel()
        if (!isPlaying) return
        watch = scope.launch {
            while (true) {
                delay(STEP_MS)
                val cap = lengthMs()?.takeIf { it > 0 }
                if (cap == null || heardOfItem < cap) {
                    val step = if (cap == null) STEP_MS else minOf(STEP_MS, cap - heardOfItem)
                    heardOfItem += step
                    pendingMs += step
                    if (inCar()) pendingCarMs += step
                }
                if (pendingMs >= WRITE_MS) pass()
            }
        }
    }

    /** Hands on what was added. A failed write is lost: the music goes on. */
    private fun pass() {
        val ms = pendingMs
        val carMs = pendingCarMs
        if (ms <= 0) return
        pendingMs = 0
        pendingCarMs = 0
        val heard = item
        scope.launch { runCatching { record(heard, ms, carMs) } }
    }

    private companion object {
        const val STEP_MS = 1_000L
        const val WRITE_MS = 30_000L
    }
}

/**
 * Adds the time the person hears sound to the play history and the byte counters to the database. A
 * stream is no song: its time counts for the day, with no song.
 */
internal fun listenedTime(
    player: Player,
    scope: CoroutineScope,
    stores: ListenedStores,
    inCar: () -> Boolean,
): Player.Listener {
    val time = ListenedTime(
        scope,
        lengthMs = { player.duration.takeIf { it != C.TIME_UNSET } },
        inCar = inCar,
    ) { mediaId, ms, carMs ->
        val song = mediaId?.let { stores.songs.byMediaUri(listOf(it))[it] }
        stores.history.addListened(song?.id, ms, carMs)
    }
    return object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = time.itemStarted(mediaItem?.mediaId)

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            time.playing(isPlaying)
            if (!isPlaying) scope.launch { runCatching { stores.counter().flush() } }
        }
    }
}
