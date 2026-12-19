/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.queue

import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.siliconcircuits.tarangini.core.playback.controller.FakePlayer
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// The fake player is built on API that Media3 may still change.
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class QueueWindowTest {
    private val player = FakePlayer()
    private val window = QueueWindow(player, player, Random(3))

    private fun songs(count: Int) = List(count) { MediaItem.Builder().setMediaId("s$it").build() }

    private fun held() = List(player.mediaItemCount) { player.getMediaItemAt(it).mediaId }

    private fun playing() = player.currentMediaItem?.mediaId

    @Test
    fun `a short list goes into the player whole`() {
        window.setMediaItems(songs(3), 1, 0)

        assertEquals(listOf("s0", "s1", "s2"), held())
        assertEquals("s1", playing())
        assertEquals(1, window.currentIndex())
    }

    @Test
    fun `a long list goes into the player as a window around the song that plays`() {
        window.setMediaItems(songs(2_000), 1_000, 0)

        assertEquals(QueueEntries.SIZE, player.mediaItemCount)
        assertEquals("s800", held().first())
        assertEquals("s1000", playing())
        assertEquals(2_000, window.entries.size)
        assertEquals(1_000, window.currentIndex())
    }

    @Test
    fun `the window moves near its edge in one add and one removal, and the songs that stay are not touched`() {
        window.setMediaItems(songs(2_000), 1_000, 0)
        player.commands.clear()

        player.report { setCurrentMediaItemIndex(460) }

        assertEquals("s1260", playing())
        assertEquals("s1060", held().first())
        assertEquals("s1559", held().last())
        assertEquals(2, player.commands.size)
        assertTrue(player.commands[0].startsWith("add [s1300, "))
        assertEquals("remove 0 until 260", player.commands[1])
    }

    @Test
    fun `shuffle plays the whole queue from the song that plays, and the player holds the songs in that order`() {
        window.setMediaItems(songs(2_000), 1_000, 0)

        window.shuffleModeEnabled = true

        val order = requireNotNull(window.entries.playOrder())
        assertTrue(player.shuffleModeEnabled)
        assertEquals(1_000, order.first())
        assertEquals(order.take(QueueEntries.AFTER + 1).map { "s$it" }, held())
        assertEquals("s1000", playing())
        assertEquals(songs(2_000).map { it.mediaId }, window.entries.list.map { it.item.mediaId })
        assertEquals(1_000, window.currentIndex())
    }

    @Test
    fun `with repeat all a long queue goes on past its end with the first songs, and stops there again without it`() {
        window.setMediaItems(songs(2_000), 1_900, 0)
        window.repeatMode = Player.REPEAT_MODE_ALL

        player.report { setCurrentMediaItemIndex(260) }

        assertEquals("s1960", playing())
        assertEquals("s259", held().last())
        assertEquals(QueueEntries.SIZE, player.mediaItemCount)

        window.repeatMode = Player.REPEAT_MODE_OFF

        assertEquals("s1999", held().last())
        assertEquals("s1960", playing())
    }

    @Test
    fun `songs the car adds, takes out and moves in the window change the whole queue at that place`() {
        window.setMediaItems(songs(2_000), 1_000, 0)
        val ids = { window.entries.list.subList(1_000, 1_004).map { it.item.mediaId } }

        window.addMediaItem(201, MediaItem.Builder().setMediaId("x").build())
        assertEquals(listOf("s1000", "x", "s1001", "s1002"), ids())
        assertEquals("x", player.getMediaItemAt(201).mediaId)

        window.removeMediaItem(201)
        assertEquals(listOf("s1000", "s1001", "s1002", "s1003"), ids())

        window.moveMediaItem(201, 203)
        assertEquals(listOf("s1000", "s1002", "s1003", "s1001"), ids())
        assertEquals(held().subList(200, 204), ids())
        assertEquals(2_000, window.entries.size)
    }

    @Test
    fun `a list set by the session replaces the whole queue`() {
        window.setMediaItems(songs(2_000), 1_000, 0)

        window.setMediaItems(songs(2), 0, 0)

        assertEquals(listOf("s0", "s1"), held())
        assertEquals(2, window.entries.size)

        window.clearMediaItems()
        assertEquals(0, window.entries.size)
        assertEquals(0, player.mediaItemCount)
    }

    @Test
    fun `taking out the whole window goes on from the next song, and the rest of the queue stays`() {
        window.setMediaItems(songs(2_000), 1_000, 0)

        window.removeMediaItems(0, player.mediaItemCount)

        assertEquals(1_500, window.entries.size)
        assertEquals("s1300", playing())
        assertEquals(800, window.currentIndex())
    }

    @Test
    fun `a cleared queue keeps shuffle on for the songs that come next`() {
        window.setMediaItems(songs(3), 0, 0)
        window.shuffleModeEnabled = true

        window.clearMediaItems()
        window.addMediaItems(songs(50))

        assertTrue(window.entries.shuffled)
        assertEquals(50, window.entries.sequence.size)
    }
}
