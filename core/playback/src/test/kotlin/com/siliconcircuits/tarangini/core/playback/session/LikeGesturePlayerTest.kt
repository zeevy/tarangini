/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.session

import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.siliconcircuits.tarangini.core.playback.controller.FakePlayer
import com.siliconcircuits.tarangini.core.playback.player.FadingPlayer
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLooper

// The base class of the fake player is API that Media3 may still change.
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class LikeGesturePlayerTest {
    private val liked = mutableListOf<String>()
    private val inner = FakePlayer()
    private val gesture = LikeGesture(inCar = { true }, like = { liked += it })
    private lateinit var player: Player

    @Before
    fun playTwoSongs() {
        inner.report {
            setPlaylist(listOf(FakePlayer.queued("song.1"), FakePlayer.queued("song.2")))
            setCurrentMediaItemIndex(0)
            setPlaybackState(Player.STATE_READY)
            setPlayWhenReady(true, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
        }
        player = LikeGesturePlayer(inner, gesture)
        inner.positionMs = 40_000
    }

    private fun rewind() {
        player.seekTo(0)
        ShadowLooper.idleMainLooper()
    }

    private fun pauseAndPlay() {
        player.pause()
        player.play()
        ShadowLooper.idleMainLooper()
    }

    @Test
    fun `a rewind to the start, a pause and play adds the song`() {
        rewind()
        pauseAndPlay()

        assertEquals(listOf("song.1"), liked)
    }

    @Test
    fun `a song that ends during the gesture ends it`() {
        rewind()
        player.pause()
        ShadowLooper.idleMainLooper()
        player.seekTo(1, 0)
        player.play()
        ShadowLooper.idleMainLooper()

        assertEquals(emptyList<String>(), liked)
    }

    @Test
    fun `a quick pause and play during the fade of the pause counts`() {
        // The fading player cancels a pause that still fades out, so the inner player never pauses.
        val scope = TestScope(UnconfinedTestDispatcher())
        player = LikeGesturePlayer(FadingPlayer(inner, scope) { FADE_MS }, gesture)
        rewind()
        player.pause()
        scope.advanceTimeBy(FADE_MS / 4L)
        player.play()
        ShadowLooper.idleMainLooper()

        assertEquals(true, inner.playWhenReady)
        assertEquals(listOf("song.1"), liked)
    }

    @Test
    fun `a pause the system makes counts as quiet`() {
        rewind()
        inner.pause()
        ShadowLooper.idleMainLooper()
        player.play()
        ShadowLooper.idleMainLooper()

        assertEquals(listOf("song.1"), liked)
    }

    @Test
    fun `the car taking the sound for a moment counts as quiet`() {
        rewind()
        inner.report { setPlaybackSuppressionReason(Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS) }
        inner.report { setPlaybackSuppressionReason(Player.PLAYBACK_SUPPRESSION_REASON_NONE) }

        assertEquals(listOf("song.1"), liked)
    }

    @Test
    fun `waiting for data after the rewind is not quiet`() {
        rewind()
        inner.report { setPlaybackState(Player.STATE_BUFFERING) }
        inner.report { setPlaybackState(Player.STATE_READY) }

        assertEquals(emptyList<String>(), liked)
    }

    @Test
    fun `a seek into the middle of the song is no rewind`() {
        player.seekTo(20_000)
        ShadowLooper.idleMainLooper()
        pauseAndPlay()

        assertEquals(emptyList<String>(), liked)
    }

    @Test
    fun `a move to the start of another song is no rewind`() {
        player.seekTo(1, 0)
        ShadowLooper.idleMainLooper()
        pauseAndPlay()

        assertEquals(emptyList<String>(), liked)
    }

    private companion object {
        const val FADE_MS = 2_000
    }
}
