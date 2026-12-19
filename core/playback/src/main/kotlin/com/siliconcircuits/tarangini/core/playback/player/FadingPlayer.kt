/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.player

import androidx.annotation.OptIn
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The player that the session hands to every controller: the phone, the car, the notification and
 * Bluetooth. A pause or a stop first fades the sound out over the fade time; play fades it in. A song
 * change by Next, Previous or a tap in Up next fades out over half the time, changes, and fades in over
 * the other half, so the change takes the fade time. A new list starts at once and fades in, because
 * the queue loader adds the rest of a long list right after it, and that order must not change.
 *
 * A song that ends by itself goes on to the next with no fade, so gapless albums stay gapless; that
 * is the work of crossfade. The player pauses at once when the headphones are pulled or another
 * app takes the sound, because the system asks the inner player, not this one.
 *
 * Any other command that comes while a pause or a change waits for its fade first does the waiting
 * command at once, so commands always run in the order they came. Play during a fade out cancels the
 * pause and fades back in; so does play during the fade of a stop. A waiting song change is dropped
 * when the song changed by itself in the meantime, so it never skips two songs. The volume goes up
 * and down on a square curve, which the ear hears as even. This player owns the volume: a volume set
 * on it (by the sleep timer too) is what every fade ends on. Everything runs on the main thread, the
 * thread of the player.
 *
 * @param scope a scope on the main thread
 * @param lengthMs the fade time in milliseconds, read at each command; 0 or less is off
 */
// ForwardingPlayer is API that Media3 may still change.
@OptIn(UnstableApi::class)
@Suppress("TooManyFunctions") // One override for each command a person can send.
internal class FadingPlayer(
    private val player: Player,
    private val scope: CoroutineScope,
    private val lengthMs: () -> Int,
) : ForwardingPlayer(player) {
    private var fade: Job? = null
    private var waiting: (() -> Unit)? = null
    private var waitingIsPause = false
    private var level = 1f
    private var fullVolume = player.volume

    override fun getVolume(): Float = fullVolume

    override fun setVolume(volume: Float) {
        fullVolume = volume
        setLevel(level)
    }

    override fun release() {
        fade?.cancel()
        fade = null
        waiting = null
        waitingIsPause = false
        super.release()
    }

    override fun play() {
        if (waiting != null && waitingIsPause) {
            waiting = null
            waitingIsPause = false
            rampTo(1f, lengthMs())
            return
        }
        flush()
        if (player.playWhenReady || lengthMs() <= 0) {
            super.play()
            return
        }
        setLevel(0f)
        super.play()
        rampTo(1f, lengthMs())
    }

    override fun pause() = outThen(isPause = true, lengthMs()) { super.pause() }

    override fun stop() = outThen(isPause = true, lengthMs()) { super.stop() }

    override fun setPlayWhenReady(playWhenReady: Boolean) = if (playWhenReady) play() else pause()

    override fun seekToNext() = change { super.seekToNext() }

    override fun seekToPrevious() = change { super.seekToPrevious() }

    override fun seekToNextMediaItem() = change { super.seekToNextMediaItem() }

    override fun seekToPreviousMediaItem() = change { super.seekToPreviousMediaItem() }

    override fun seekTo(mediaItemIndex: Int, positionMs: Long) = change { super.seekTo(mediaItemIndex, positionMs) }

    override fun seekToDefaultPosition(mediaItemIndex: Int) = change { super.seekToDefaultPosition(mediaItemIndex) }

    override fun setMediaItem(mediaItem: MediaItem) = newList { super.setMediaItem(mediaItem) }

    override fun setMediaItem(mediaItem: MediaItem, startPositionMs: Long) =
        newList { super.setMediaItem(mediaItem, startPositionMs) }

    override fun setMediaItem(mediaItem: MediaItem, resetPosition: Boolean) =
        newList { super.setMediaItem(mediaItem, resetPosition) }

    override fun seekToDefaultPosition() = flushed { super.seekToDefaultPosition() }

    override fun seekBack() = flushed { super.seekBack() }

    override fun seekForward() = flushed { super.seekForward() }

    override fun prepare() = flushed { super.prepare() }

    override fun addMediaItem(mediaItem: MediaItem) = flushed { super.addMediaItem(mediaItem) }

    override fun addMediaItem(index: Int, mediaItem: MediaItem) = flushed { super.addMediaItem(index, mediaItem) }

    override fun removeMediaItem(index: Int) = flushed { super.removeMediaItem(index) }

    override fun moveMediaItem(currentIndex: Int, newIndex: Int) = flushed {
        super.moveMediaItem(currentIndex, newIndex)
    }

    override fun replaceMediaItem(index: Int, mediaItem: MediaItem) =
        flushed { super.replaceMediaItem(index, mediaItem) }

    override fun replaceMediaItems(fromIndex: Int, toIndex: Int, mediaItems: List<MediaItem>) =
        flushed { super.replaceMediaItems(fromIndex, toIndex, mediaItems) }

    override fun setShuffleModeEnabled(shuffleModeEnabled: Boolean) =
        flushed { super.setShuffleModeEnabled(shuffleModeEnabled) }

    override fun setRepeatMode(repeatMode: Int) = flushed { super.setRepeatMode(repeatMode) }

    override fun setPlaybackParameters(playbackParameters: PlaybackParameters) =
        flushed { super.setPlaybackParameters(playbackParameters) }

    override fun setPlaybackSpeed(speed: Float) = flushed { super.setPlaybackSpeed(speed) }

    // A move inside the song keeps the sound as it is.
    override fun seekTo(positionMs: Long) = flushed { super.seekTo(positionMs) }

    override fun setMediaItems(mediaItems: List<MediaItem>) = newList { super.setMediaItems(mediaItems) }

    override fun setMediaItems(mediaItems: List<MediaItem>, resetPosition: Boolean) =
        newList { super.setMediaItems(mediaItems, resetPosition) }

    override fun setMediaItems(mediaItems: List<MediaItem>, startIndex: Int, startPositionMs: Long) =
        newList { super.setMediaItems(mediaItems, startIndex, startPositionMs) }

    override fun addMediaItems(mediaItems: List<MediaItem>) = flushed { super.addMediaItems(mediaItems) }

    override fun addMediaItems(index: Int, mediaItems: List<MediaItem>) =
        flushed { super.addMediaItems(index, mediaItems) }

    override fun removeMediaItems(fromIndex: Int, toIndex: Int) = flushed { super.removeMediaItems(fromIndex, toIndex) }

    override fun moveMediaItems(fromIndex: Int, toIndex: Int, newIndex: Int) =
        flushed { super.moveMediaItems(fromIndex, toIndex, newIndex) }

    override fun clearMediaItems() = flushed { super.clearMediaItems() }

    /**
     * A song change while the sound plays: out over half the fade time, the change, in over the other
     * half. When the song changed by itself while this one waited, the change is dropped.
     */
    private fun change(action: () -> Unit) {
        // A change that waited runs first, so the song this one moves from is the one after it.
        flush()
        val from = player.currentMediaItemIndex
        outThen(isPause = false, lengthMs() / 2) { if (player.currentMediaItemIndex == from) action() }
    }

    /** A command that has no fade: a command that waits for its fade runs first, so the order stays. */
    private inline fun flushed(action: () -> Unit) {
        flush()
        action()
    }

    /** A new list starts at once and fades in, so the commands of the queue loader keep their order. */
    private fun newList(action: () -> Unit) {
        flush()
        val half = lengthMs() / 2
        if (!player.playWhenReady || half <= 0) {
            action()
            return
        }
        setLevel(0f)
        action()
        rampTo(1f, half)
    }

    private fun outThen(isPause: Boolean, fadeMs: Int, action: () -> Unit) {
        flush()
        // Nothing is heard while the player waits for data or has ended, so there is nothing to fade.
        if (!player.isPlaying || fadeMs <= 0) {
            cancelFade()
            action()
            return
        }
        waiting = action
        waitingIsPause = isPause
        rampTo(0f, fadeMs) { runWaiting(fadeMs) }
    }

    /** Does the command that waits for its fade out, and then fades in after a song change. */
    private fun runWaiting(fadeMs: Int) {
        val action = waiting ?: return
        val wasPause = waitingIsPause
        waiting = null
        waitingIsPause = false
        action()
        if (wasPause) setLevel(1f) else rampTo(1f, fadeMs)
    }

    /** A new command came while one waits for its fade: the waiting one runs first, at once. */
    private fun flush() {
        if (waiting == null) return
        fade?.cancel()
        fade = null
        runWaiting(lengthMs() / 2)
    }

    private fun cancelFade() {
        fade?.cancel()
        fade = null
        if (level != 1f) setLevel(1f)
    }

    private fun setLevel(value: Float) {
        level = value
        player.volume = fullVolume * value * value
    }

    private fun rampTo(target: Float, fadeMs: Int, then: () -> Unit = {}) {
        fade?.cancel()
        fade = null
        if (fadeMs <= 0 || level == target) {
            setLevel(target)
            then()
            return
        }
        // The step is a share of the whole range, so a fade from half way takes half the time.
        val step = TICK_MS.toFloat() / fadeMs
        fade = scope.launch {
            while (level != target) {
                delay(TICK_MS)
                setLevel(if (target > level) minOf(target, level + step) else maxOf(target, level - step))
            }
            // A new fade may already have taken the place of this one.
            if (fade === currentCoroutineContext()[Job]) fade = null
            then()
        }
    }

    private companion object {
        // 50 steps a second: no step can be heard, and the main thread has little to do.
        const val TICK_MS = 20L
    }
}
