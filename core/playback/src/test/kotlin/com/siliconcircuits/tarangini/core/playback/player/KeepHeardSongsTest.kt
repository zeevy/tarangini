/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.player

import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import com.siliconcircuits.tarangini.core.playback.controller.FakePlayer
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// The state of a player written by hand is API that Media3 may still change.
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class KeepHeardSongsTest {
    private data class Ended(val song: String, val heard: Boolean, val upNext: Set<String>)

    private val ended = mutableListOf<Ended>()
    private val player = FakePlayer()
    private val listener by lazy {
        KeepHeardSongs(player) { song, heard, upNext -> ended += Ended(song, heard, upNext) }
            .also(player::addListener)
    }

    /** Loads songs of 100 seconds each and plays the first one. */
    private fun play(vararg songs: String) {
        listener
        player.report {
            setPlaylist(songs.map { FakePlayer.queued(item(it), durationMs = LENGTH) })
            setPlaybackState(Player.STATE_READY)
            setPlayWhenReady(true, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
        }
    }

    private fun item(song: String) = MediaItem.Builder().setMediaId(song).setUri(song).build()

    /** The song plays on to [ms]. */
    private fun hearTo(ms: Long) {
        player.positionMs = ms
    }

    private fun jump(ms: Long, reason: Int = Player.DISCONTINUITY_REASON_SEEK, index: Int = 0) {
        player.report {
            setCurrentMediaItemIndex(index)
            setContentPositionMs(ms)
            setPositionDiscontinuity(reason, ms)
        }
        player.positionMs = ms
        player.report { setContentPositionMs(SimpleBasePlayer.PositionSupplier { player.positionMs }) }
    }

    private fun skipTo(index: Int) = jump(0, index = index)

    private fun pause(paused: Boolean) = player.report {
        setPlayWhenReady(!paused, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
    }

    @Test
    fun `a song heard for most of its length counts, with the songs the player has now`() {
        play("a", "b", "c")
        hearTo(LENGTH)

        jump(0, Player.DISCONTINUITY_REASON_AUTO_TRANSITION, index = 1)

        assertEquals(listOf(Ended("a", true, setOf("b", "c"))), ended)
    }

    @Test
    fun `a skip before nine tenths does not count`() {
        play("a", "b")
        hearTo(89_000)

        skipTo(1)

        assertEquals(listOf(Ended("a", false, setOf("b"))), ended)
    }

    @Test
    fun `the part a seek jumped over was not heard`() {
        play("a", "b")
        hearTo(20_000)
        jump(50_000)
        hearTo(LENGTH)

        skipTo(1)

        assertEquals(false, ended.single().heard)
    }

    @Test
    fun `a part heard twice counts once`() {
        play("a", "b")
        hearTo(50_000)
        jump(0)
        hearTo(50_000)

        skipTo(1)

        assertEquals(false, ended.single().heard)
    }

    @Test
    fun `parts heard after seeks and pauses add up`() {
        play("a", "b")
        hearTo(60_000)
        pause(true)
        pause(false)
        jump(30_000)
        hearTo(95_000)

        skipTo(1)

        assertEquals(true, ended.single().heard)
    }

    @Test
    fun `a move while paused is not heard`() {
        play("a", "b")
        hearTo(10_000)
        pause(true)
        jump(95_000)

        skipTo(1)

        assertEquals(false, ended.single().heard)
    }

    @Test
    fun `the last song counts when the queue ends`() {
        play("a")
        hearTo(LENGTH)

        player.report { setPlaybackState(Player.STATE_ENDED) }

        assertEquals(listOf(Ended("a", true, emptySet())), ended)
    }

    @Test
    fun `a song on repeat counts each time round`() {
        play("a")
        hearTo(LENGTH)
        jump(0, Player.DISCONTINUITY_REASON_AUTO_TRANSITION)
        player.report { setContentPositionMs(0) }
        hearTo(5_000)

        player.report { setPlaybackState(Player.STATE_ENDED) }

        assertEquals(listOf(true, false), ended.map { it.heard })
    }

    private companion object {
        const val LENGTH = 100_000L
    }
}
