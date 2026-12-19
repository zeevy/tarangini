/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.player

import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
class FadingPlayerTest {
    // The playback scope runs on the main thread at once, as an unconfined dispatcher does.
    private val scope = TestScope(UnconfinedTestDispatcher())
    private val inner = VolumePlayer()
    private var fadeMs = 2_000
    private val player = FadingPlayer(inner, scope) { fadeMs }

    private fun pass(ms: Long) {
        scope.advanceTimeBy(ms)
        scope.runCurrent()
        ShadowLooper.idleMainLooper()
    }

    @Test
    fun `a pause fades the sound out over the fade time, then pauses and puts the volume back`() {
        inner.playing()

        player.pause()
        pass(1_000)
        val halfway = inner.volume
        val beforeEnd = inner.commands.toList()
        pass(1_100)

        assertTrue("halfway the sound is lower: $halfway", halfway in 0.1f..0.5f)
        assertEquals(emptyList<String>(), beforeEnd)
        assertEquals(listOf("pause"), inner.commands)
        assertEquals(1f, inner.volume)
    }

    @Test
    fun `play fades in from silence`() {
        player.play()
        ShadowLooper.idleMainLooper()
        val atStart = inner.volume
        pass(2_100)

        assertEquals(listOf("play"), inner.commands)
        assertEquals(0f, atStart)
        assertEquals(1f, inner.volume)
    }

    @Test
    fun `next fades out over half the time, changes the song, and fades in over the other half`() {
        inner.playing()

        player.seekToNext()
        pass(500)
        val early = inner.commands.toList()
        pass(600)
        val changedAt = inner.volume
        pass(1_100)

        assertEquals(emptyList<String>(), early)
        assertEquals(listOf("seek 1"), inner.commands)
        assertTrue("the new song starts low: $changedAt", changedAt < 0.2f)
        assertEquals(1f, inner.volume)
    }

    @Test
    fun `play during the fade of a pause cancels the pause and fades back in`() {
        inner.playing()

        player.pause()
        pass(800)
        player.play()
        pass(3_000)

        assertEquals(emptyList<String>(), inner.commands)
        assertEquals(1f, inner.volume)
    }

    @Test
    fun `a command during a fade first does the waiting one, so the order stays`() {
        inner.playing()

        player.seekToNext()
        pass(300)
        player.seekTo(2, 0)
        pass(3_000)

        assertEquals(listOf("seek 1", "seek 2"), inner.commands)
        assertEquals(1f, inner.volume)
    }

    @Test
    fun `with the fade off, or while paused, every command runs at once at full volume`() {
        fadeMs = 0
        inner.playing()
        player.pause()
        fadeMs = 2_000
        player.seekToNext()
        ShadowLooper.idleMainLooper()

        assertEquals(listOf("pause", "seek 1"), inner.commands)
        assertEquals(1f, inner.volume)
    }

    @Test
    fun `a lower volume set before the fade is the volume the fade ends on`() {
        inner.playing()
        player.volume = 0.5f

        player.pause()
        pass(2_100)

        assertEquals(0.5f, inner.volume)
    }

    @Test
    fun `a volume set during a fade, as the sleep timer does, is what the fade ends on`() {
        inner.playing()

        player.pause()
        pass(1_000)
        player.volume = 0.3f
        pass(1_100)

        assertEquals(listOf("pause"), inner.commands)
        assertEquals(0.3f, inner.volume)
        assertEquals(0.3f, player.volume)
    }

    @Test
    fun `a release during a fade stops the fade, and the waiting pause never runs`() {
        inner.playing()

        player.pause()
        pass(500)
        player.release()
        val volume = inner.volume
        pass(3_000)

        assertEquals(emptyList<String>(), inner.commands)
        assertEquals(volume, inner.volume)
    }

    @Test
    fun `a waiting next is dropped when the song changed by itself, so it never skips two songs`() {
        inner.playing()

        player.seekToNext()
        pass(300)
        inner.goesOnTo(1)
        pass(3_000)

        assertEquals(emptyList<String>(), inner.commands)
        assertEquals(1f, inner.volume)
    }

    @Test
    fun `a stop fades out first, and play during that fade keeps playing`() {
        inner.playing()

        player.stop()
        pass(2_100)
        val stopped = inner.commands.toList()
        inner.commands.clear()
        inner.playing()
        player.stop()
        pass(500)
        player.play()
        pass(3_000)

        assertEquals(listOf("stop"), stopped)
        assertEquals(emptyList<String>(), inner.commands)
        assertEquals(1f, inner.volume)
    }

    @Test
    fun `a new list while playing starts at once and fades in`() {
        inner.playing()

        player.setMediaItems(listOf(MediaItem.fromUri("content://media/external/audio/media/1")))
        val atStart = inner.volume
        pass(1_100)

        assertEquals(listOf("set 1 items"), inner.commands)
        assertEquals(0f, atStart)
        assertEquals(1f, inner.volume)
    }
}

/** A player that plays three items, keeps its volume and writes down play, pause and seek. */
// The base class for a player written by hand is API that Media3 may still change.
@OptIn(UnstableApi::class)
private class VolumePlayer : SimpleBasePlayer(Looper.getMainLooper()) {
    private var now: State = State.Builder()
        .setAvailableCommands(Player.Commands.Builder().addAllCommands().build())
        .setPlaylist(listOf("a", "b", "c").map { MediaItemData.Builder(it).build() })
        .setPlaybackState(Player.STATE_READY)
        .build()

    /** Play, pause and seek commands, oldest first. Volume changes are not listed. */
    val commands = mutableListOf<String>()

    /** Starts to play without a command, as after a play that came before the test. */
    fun playing() {
        now = now.buildUpon().setPlayWhenReady(true, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST).build()
        invalidateState()
        ShadowLooper.idleMainLooper()
    }

    override fun getState(): State = now

    override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
        commands += if (playWhenReady) "play" else "pause"
        now = now.buildUpon().setPlayWhenReady(playWhenReady, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST).build()
        return Futures.immediateVoidFuture()
    }

    override fun handleSetVolume(volume: Float, volumeOperationType: Int): ListenableFuture<*> {
        now = now.buildUpon().setVolume(volume).build()
        return Futures.immediateVoidFuture()
    }

    override fun handleSeek(mediaItemIndex: Int, positionMs: Long, seekCommand: Int): ListenableFuture<*> {
        commands += "seek $mediaItemIndex"
        now = now.buildUpon().setCurrentMediaItemIndex(mediaItemIndex).build()
        return Futures.immediateVoidFuture()
    }

    /** Moves on to [index] by itself, as at the end of a song. */
    fun goesOnTo(index: Int) {
        now = now.buildUpon().setCurrentMediaItemIndex(index).build()
        invalidateState()
        ShadowLooper.idleMainLooper()
    }

    override fun handleSetMediaItems(
        mediaItems: MutableList<MediaItem>,
        startIndex: Int,
        startPositionMs: Long,
    ): ListenableFuture<*> {
        commands += "set ${mediaItems.size} items"
        now = now.buildUpon()
            .setPlaylist(mediaItems.map { MediaItemData.Builder(it.mediaId.ifEmpty { "x" }).setMediaItem(it).build() })
            .setCurrentMediaItemIndex(0)
            .build()
        return Futures.immediateVoidFuture()
    }

    override fun handleRelease(): ListenableFuture<*> = Futures.immediateVoidFuture()

    override fun handleStop(): ListenableFuture<*> {
        commands += "stop"
        return Futures.immediateVoidFuture()
    }
}
