/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.session

import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi

/**
 * A way to like the song that plays in the car without looking at the screen: go back to the start of
 * the song, then make it quiet and let the sound come back, all within [WINDOW_MS] of going back. The
 * song is then added to the favourites. The gesture only adds, it never removes a favourite.
 *
 * The phone often cannot see the mute key of a car: many cars mute their own amplifier and the phone
 * plays on. So "quiet" is what the phone does see: a pause, or the car or another app taking the sound
 * for a moment. The gesture counts only while Android Auto is connected, so a pause on the phone after
 * a restart does not add a favourite.
 *
 * Everything runs on the main thread, the thread of the player.
 *
 * @param inCar tells whether the car is connected to the session now
 * @param like is told the queue id of the song to add
 * @param now the time in milliseconds of a clock that only goes forward
 */
internal class LikeGesture(
    private val inCar: () -> Boolean,
    private val like: (mediaId: String) -> Unit,
    private val now: () -> Long = SystemClock::elapsedRealtime,
) {
    private var mediaId: String? = null
    private var rewoundAt = 0L
    private var wentQuiet = false

    /**
     * The song went back to its start. A song that is already quiet does not start the gesture,
     * as the quiet must come after the rewind.
     */
    fun rewound(mediaId: String?, isQuiet: Boolean) {
        reset()
        if (mediaId == null || isQuiet || !inCar()) return
        this.mediaId = mediaId
        rewoundAt = now()
    }

    /** Another song plays, or none. A gesture that was started ends. */
    fun songChanged() = reset()

    /** The sound went quiet (true) or came back (false). */
    fun quiet(isQuiet: Boolean) {
        val song = mediaId ?: return
        when {
            now() - rewoundAt > WINDOW_MS -> reset()

            isQuiet -> wentQuiet = true

            wentQuiet -> {
                reset()
                if (inCar()) like(song)
            }
        }
    }

    private fun reset() {
        mediaId = null
        wentQuiet = false
    }

    companion object {
        /** The time from the rewind in which the sound must go quiet and come back. */
        const val WINDOW_MS = 10_000L

        /** A seek to a place before this is a seek to the start of the song. */
        const val START_MS = 1_000L
    }
}

/**
 * The player of the session with the gesture on it. It feeds [gesture] a seek back to the start of the
 * same song, a song change, and each time the sound goes quiet or comes back.
 *
 * Pause and play are taken from the commands, not from the events of [player]: the fading player waits
 * for its fade before it pauses, and a play during that fade cancels the pause, so a quick pause and play
 * would never show in the events. Waiting for data is not quiet: the player waits for a moment after
 * every seek.
 */
// ForwardingPlayer is API that Media3 may still change.
@OptIn(UnstableApi::class)
internal class LikeGesturePlayer(player: Player, private val gesture: LikeGesture) : ForwardingPlayer(player) {
    private var paused = !player.playWhenReady
    private var wasQuiet = isQuiet()

    init {
        player.addListener(
            object : Player.Listener {
                override fun onPositionDiscontinuity(
                    oldPosition: Player.PositionInfo,
                    newPosition: Player.PositionInfo,
                    reason: Int,
                ) {
                    val toStart = newPosition.positionMs < LikeGesture.START_MS
                    val sameSong = oldPosition.mediaItemIndex == newPosition.mediaItemIndex
                    if (reason == Player.DISCONTINUITY_REASON_SEEK && sameSong && toStart) {
                        wasQuiet = isQuiet()
                        gesture.rewound(currentMediaItem?.mediaId, wasQuiet)
                    }
                }

                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = gesture.songChanged()

                // A pause the system makes, such as for unplugged headphones, also counts.
                override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                    paused = !playWhenReady
                    check()
                }

                override fun onPlaybackSuppressionReasonChanged(playbackSuppressionReason: Int) = check()
            },
        )
    }

    override fun play() {
        paused = false
        super.play()
        check()
    }

    override fun pause() {
        paused = true
        super.pause()
        check()
    }

    override fun setPlayWhenReady(playWhenReady: Boolean) = if (playWhenReady) play() else pause()

    private fun check() {
        val quiet = isQuiet()
        if (quiet == wasQuiet) return
        wasQuiet = quiet
        gesture.quiet(quiet)
    }

    private fun isQuiet(): Boolean = paused || playbackSuppressionReason != Player.PLAYBACK_SUPPRESSION_REASON_NONE
}
