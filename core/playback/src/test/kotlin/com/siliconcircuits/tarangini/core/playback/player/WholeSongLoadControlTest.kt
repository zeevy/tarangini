/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.player

import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.analytics.PlayerId
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.SinglePeriodTimeline
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.exoplayer.trackselection.ExoTrackSelection
import androidx.media3.exoplayer.upstream.Allocator
import androidx.media3.exoplayer.upstream.DefaultAllocator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// The load control and its parameters are API that Media3 may still change.
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class WholeSongLoadControlTest {
    private val cloudSong = MediaItem.fromUri("tarangini-storage://s3/Music%2Fsong.mp3")
    private val phoneSong = MediaItem.fromUri("content://media/external/audio/media/12")

    /** The default rule, set to say no, so every yes comes from the whole song rule. */
    private val defaultSaysNo = FixedRule(answer = false)

    @Test
    fun `a cloud song is read on to its end once it has played 30 seconds`() {
        val control = WholeSongLoadControl(defaultSaysNo)

        assertTrue(control.shouldContinueLoading(parameters(cloudSong, positionSeconds = 30)))
        assertTrue(control.shouldContinueLoading(parameters(cloudSong, positionSeconds = 200)))
    }

    @Test
    fun `a cloud song in its first 30 seconds follows the default rule`() {
        val control = WholeSongLoadControl(defaultSaysNo)

        assertFalse(control.shouldContinueLoading(parameters(cloudSong, positionSeconds = 29)))
    }

    @Test
    fun `the next song, not yet heard, follows the default rule`() {
        val control = WholeSongLoadControl(defaultSaysNo)

        // The position is that of the song being read, so the next song is before its start.
        assertFalse(control.shouldContinueLoading(parameters(cloudSong, positionSeconds = -120)))
    }

    @Test
    fun `a phone file follows the default rule`() {
        val control = WholeSongLoadControl(defaultSaysNo)

        assertFalse(control.shouldContinueLoading(parameters(phoneSong, positionSeconds = 200)))
    }

    @Test
    fun `reading stops at the memory cap`() {
        val full = FixedRule(answer = false)
        repeat(4) { full.allocator.allocate() }
        val control = WholeSongLoadControl(full, maxBytes = 4L * SEGMENT)

        assertFalse(control.shouldContinueLoading(parameters(cloudSong, positionSeconds = 200)))
    }

    @Test
    fun `a yes of the default rule always stands`() {
        val control = WholeSongLoadControl(FixedRule(answer = true))

        assertTrue(control.shouldContinueLoading(parameters(phoneSong, positionSeconds = 5)))
    }

    @Test
    fun `two minutes of played sound stay in memory for a seek back`() {
        val control = WholeSongLoadControl()

        assertEquals(120_000_000L, control.getBackBufferDurationUs(PlayerId.UNSET))
    }

    @Test
    fun `every other call reaches the default rule`() {
        val inner = RecordingRule()
        val control = WholeSongLoadControl(inner)
        val parameters = parameters(cloudSong, positionSeconds = 5)

        control.onPrepared(PlayerId.UNSET)
        control.onTracksSelected(parameters, TrackGroupArray.EMPTY, emptyArray())
        control.onStopped(PlayerId.UNSET)
        control.onReleased(PlayerId.UNSET)
        control.getBackBufferDurationUs(PlayerId.UNSET)
        control.retainBackBufferFromKeyframe(PlayerId.UNSET)
        control.shouldStartPlayback(parameters)
        control.shouldContinuePreloading(PlayerId.UNSET, parameters.timeline, parameters.mediaPeriodId, 0L)

        assertEquals(
            listOf("prepared", "tracks", "stopped", "released", "back", "keyframe", "start", "preload"),
            inner.calls,
        )
    }

    private fun parameters(item: MediaItem, positionSeconds: Long): LoadControl.Parameters {
        val timeline = SinglePeriodTimeline(SONG_US, true, false, false, null, item)
        return LoadControl.Parameters(
            PlayerId.UNSET,
            timeline,
            MediaSource.MediaPeriodId(timeline.getUidOfPeriod(0)),
            positionSeconds * 1_000_000,
            BUFFERED_US,
            1f,
            true,
            false,
            0L,
            0L,
        )
    }

    /** A default rule with a fixed answer and an allocator the test can fill. */
    private class FixedRule(private val answer: Boolean) : LoadControl {
        val allocator = DefaultAllocator(true, SEGMENT)

        override fun getAllocator(playerId: PlayerId): Allocator = allocator

        override fun shouldContinueLoading(parameters: LoadControl.Parameters): Boolean = answer
    }

    /** A default rule that writes down each call. */
    private class RecordingRule : LoadControl {
        val calls = mutableListOf<String>()

        override fun getAllocator(playerId: PlayerId): Allocator = DefaultAllocator(true, SEGMENT)

        override fun onPrepared(playerId: PlayerId) {
            calls += "prepared"
        }

        override fun onTracksSelected(
            parameters: LoadControl.Parameters,
            trackGroups: TrackGroupArray,
            trackSelections: Array<out ExoTrackSelection?>,
        ) {
            calls += "tracks"
        }

        override fun onStopped(playerId: PlayerId) {
            calls += "stopped"
        }

        override fun onReleased(playerId: PlayerId) {
            calls += "released"
        }

        override fun getBackBufferDurationUs(playerId: PlayerId): Long = 0L.also { calls += "back" }

        override fun retainBackBufferFromKeyframe(playerId: PlayerId): Boolean = false.also { calls += "keyframe" }

        override fun shouldStartPlayback(parameters: LoadControl.Parameters): Boolean = true.also { calls += "start" }

        override fun shouldContinuePreloading(
            playerId: PlayerId,
            timeline: Timeline,
            mediaPeriodId: MediaSource.MediaPeriodId,
            bufferedDurationUs: Long,
        ): Boolean = false.also { calls += "preload" }
    }

    private companion object {
        const val SEGMENT = 64 * 1024
        const val SONG_US = 400_000_000L
        const val BUFFERED_US = 60_000_000L
    }
}
