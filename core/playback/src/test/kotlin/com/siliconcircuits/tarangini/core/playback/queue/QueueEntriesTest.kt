/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.queue

import androidx.media3.common.MediaItem
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class QueueEntriesTest {
    private fun songs(count: Int) = List(count) { QueueEntry(MediaItem.Builder().setMediaId("s$it").build(), true) }

    private fun List<QueueEntry>.ids() = map { it.item.mediaId }

    private fun queue(count: Int, start: Int = 0, shuffle: Boolean = false) =
        QueueEntries(Random(7)).apply { set(songs(count), start, shuffle) }

    @Test
    fun `a short queue is the window as a whole`() {
        val queue = queue(QueueEntries.SIZE)

        assertEquals(queue.list.ids(), queue.window(queue.list[300], wraps = false).ids())
    }

    @Test
    fun `a long queue gives the songs around the current one, and stops at the start and the end`() {
        val queue = queue(2_000)

        val middle = queue.window(queue.list[1_000], wraps = false)
        assertEquals(QueueEntries.SIZE, middle.size)
        assertEquals("s800", middle.first().item.mediaId)
        assertEquals("s1299", middle.last().item.mediaId)

        assertEquals("s0", queue.window(queue.list[10], wraps = false).first().item.mediaId)
        assertEquals(310, queue.window(queue.list[10], wraps = false).size)
        assertEquals("s1999", queue.window(queue.list[1_990], wraps = false).last().item.mediaId)
    }

    @Test
    fun `with repeat all the window goes on past the end with the first songs`() {
        val queue = queue(2_000)

        val window = queue.window(queue.list[1_900], wraps = true)

        assertEquals(QueueEntries.SIZE, window.size)
        assertEquals("s1700", window.first().item.mediaId)
        assertEquals("s199", window.last().item.mediaId)
    }

    @Test
    fun `shuffle starts at the song asked for and has every song once, and the list keeps its order`() {
        val queue = queue(1_000, start = 400, shuffle = true)

        assertTrue(queue.shuffled)
        assertEquals("s400", queue.sequence.first().item.mediaId)
        assertEquals(queue.list.ids().toSet(), queue.sequence.ids().toSet())
        assertEquals(1_000, queue.sequence.size)
        assertEquals(songs(1_000).ids(), queue.list.ids())
        assertEquals(400, queue.playOrder()?.first())
        assertEquals(queue.sequence.ids(), queue.playOrder()?.map { queue.list[it].item.mediaId })

        queue.unshuffle()
        assertNull(queue.playOrder())
        assertEquals(queue.list, queue.sequence)
    }

    @Test
    fun `songs added at the end of a shuffled queue play after the given song, never before it`() {
        val queue = queue(100, shuffle = true)
        val current = queue.sequence[50]
        val added = songs(20).map { QueueEntry(it.item.buildUpon().setMediaId("new ${it.item.mediaId}").build(), true) }

        queue.addAfter(current, added)

        assertEquals(added, queue.list.takeLast(20))
        val placeOfCurrent = queue.indexInSequence(current)
        assertEquals(50, placeOfCurrent)
        assertTrue(added.all { queue.indexInSequence(it) > placeOfCurrent })
        assertEquals(120, queue.sequence.size)
    }

    @Test
    fun `a window fits until the current song comes near an edge that has more songs behind it`() {
        val queue = queue(2_000)
        val window = queue.window(queue.list[1_000], wraps = false)

        assertTrue(queue.fits(window, current = 200, wraps = false))
        assertFalse(queue.fits(window, current = QueueEntries.SIZE - 10, wraps = false))
        assertFalse(queue.fits(window, current = 10, wraps = false))

        val start = queue.window(queue.list[0], wraps = false)
        assertTrue(queue.fits(start, current = 0, wraps = false))
        assertFalse(queue.fits(start, current = 0, wraps = true))
        assertFalse(queue.fits(window.minus(window[300]), current = 200, wraps = false))
    }

    @Test
    fun `a move, a removal and a new list of one song change the list and the play order`() {
        val queue = queue(5)

        queue.moveInSequence(listOf(queue.list[4]), before = queue.list[1], after = null)
        assertEquals(listOf("s0", "s4", "s1", "s2", "s3"), queue.list.ids())

        queue.remove(listOf(queue.list[0], queue.list[2]))
        assertEquals(listOf("s4", "s2", "s3"), queue.list.ids())

        queue.shuffle(queue.list[1])
        queue.set(listOf(queue.list[1]), 0, queue.shuffled)
        assertEquals(listOf("s2"), queue.list.ids())
        assertTrue(queue.shuffled)
        assertEquals(listOf("s2"), queue.sequence.ids())
    }
}
