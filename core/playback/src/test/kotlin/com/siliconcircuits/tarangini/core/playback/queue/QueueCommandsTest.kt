/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.queue

import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import com.siliconcircuits.tarangini.core.domain.model.QueueSource
import com.siliconcircuits.tarangini.core.domain.model.QueueSourceKind
import com.siliconcircuits.tarangini.core.playback.controller.FakePlayer
import com.siliconcircuits.tarangini.core.playback.mapper.toQueueSource
import kotlin.random.Random
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// The fake player is built on API that Media3 may still change.
@OptIn(UnstableApi::class)
// Moving the test clock by hand is an experimental coroutine API.
@kotlin.OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class QueueCommandsTest {
    private val player = FakePlayer()
    private val window = QueueWindow(player, player, Random(5))
    private val album = QueueSource(QueueSourceKind.ALBUM, "Morning Ragas")

    private fun TestScope.commands(texts: suspend (List<MediaItem>) -> List<MediaItem> = { it }) =
        QueueCommands(window, backgroundScope, texts)

    private fun uris(count: Int) = List(count) { "s$it" }

    private fun held() = List(player.mediaItemCount) { player.getMediaItemAt(it).mediaId }

    private fun ids() = window.entries.list.map { it.item.mediaId }

    private fun titled(items: List<MediaItem>) = items.map { item ->
        item.buildUpon().setMediaMetadata(MediaMetadata.Builder().setTitle("Title of ${item.mediaId}").build()).build()
    }

    @Test
    fun `a new list reads the texts of the songs the player gets first, and the others in parts after it plays`() =
        runTest {
            val parts = mutableListOf<Int>()
            val queue = commands { items ->
                parts += items.size
                titled(items)
            }

            queue.replace(uris(2_000), startIndex = 0, source = null, shuffle = null)
            runCurrent()
            assertEquals(QueueEntries.AFTER + 1, parts.first())
            assertEquals("Title of s1", player.getMediaItemAt(1).mediaMetadata.title)

            advanceUntilIdle()
            assertEquals(2_000, parts.sum())
            assertTrue(parts.drop(1).all { it <= QueueEntries.SIZE })
            assertTrue(window.entries.list.all { it.textsRead })
            assertEquals("Title of s1999", window.entries.list.last().item.mediaMetadata.title)
        }

    @Test
    fun `a song far from the one that plays is taken out with no work for the player`() = runTest {
        val queue = commands()
        window.setMediaItems(uris(2_000).map { MediaItem.Builder().setMediaId(it).build() }, 1_000, 0)
        player.commands.clear()

        queue.remove(10)

        assertTrue(player.commands.isEmpty())
        assertEquals(1_999, window.entries.size)
        assertEquals(999, window.currentIndex())
    }

    @Test
    fun `a song far from the one that plays is played, and the window follows it`() = runTest {
        val queue = commands()
        window.setMediaItems(uris(2_000).map { MediaItem.Builder().setMediaId(it).build() }, 1_000, 0)

        queue.playAt(1_500)

        assertEquals("s1500", player.currentMediaItem?.mediaId)
        assertEquals("s1300", held().first())
        assertEquals("s1799", held().last())
        assertEquals(1_500, window.currentIndex())
    }

    @Test
    fun `a tap on a song of the list that already is the queue goes to it and loads nothing`() = runTest {
        val queue = commands()
        queue.replace(uris(5), startIndex = 0, source = album, shuffle = null)
        runCurrent()
        player.commands.clear()

        queue.replace(uris(5), startIndex = 2, source = album, shuffle = null)
        runCurrent()

        assertEquals(listOf("seek to item 2 at 0", "play"), player.commands)
    }

    @Test
    fun `the same songs from another list load again`() = runTest {
        val queue = commands()
        queue.replace(uris(5), startIndex = 0, source = album, shuffle = null)
        runCurrent()
        player.commands.clear()

        queue.replace(uris(5), startIndex = 0, source = null, shuffle = null)
        runCurrent()

        assertTrue(player.commands.first().startsWith("load "))
        assertNull(window.playlistMetadata.toQueueSource())
    }

    @Test
    fun `a shuffled start keeps the list order and starts the play order at the song, also for the list it has`() =
        runTest {
            val queue = commands()

            queue.replace(uris(20), startIndex = 4, source = null, shuffle = true)
            runCurrent()
            assertEquals(uris(20), ids())
            assertTrue(player.shuffleModeEnabled)
            assertEquals(4, window.entries.playOrder()?.first())
            assertEquals("s4", player.currentMediaItem?.mediaId)

            queue.replace(uris(20), startIndex = 9, source = null, shuffle = true)
            runCurrent()
            assertEquals(9, window.entries.playOrder()?.first())
            assertEquals("s9", player.currentMediaItem?.mediaId)
            assertEquals(uris(20), ids())
        }

    @Test
    fun `a list started from an album names it, and a song added by hand takes the name away`() = runTest {
        val queue = commands()

        queue.replace(uris(3), startIndex = 0, source = album, shuffle = null)
        runCurrent()
        assertEquals(album, window.playlistMetadata.toQueueSource())

        queue.add(listOf("x"), next = true)
        runCurrent()
        assertNull(window.playlistMetadata.toQueueSource())
        assertEquals(listOf("s0", "x", "s1", "s2"), ids())
    }

    @Test
    fun `songs added while a list is loading come after that list`() = runTest {
        val texts = CompletableDeferred<Unit>()
        val queue = commands {
            texts.await()
            it
        }

        queue.replace(uris(3), startIndex = 0, source = null, shuffle = null)
        queue.add(listOf("x"), next = false)
        runCurrent()
        texts.complete(Unit)
        runCurrent()

        assertEquals(listOf("s0", "s1", "s2", "x"), ids())
    }

    @Test
    fun `songs added to an empty queue start to play`() = runTest {
        commands().add(listOf("x", "y"), next = false)
        runCurrent()

        assertEquals(listOf("x", "y"), held())
        assertTrue(player.playWhenReady)
    }

    @Test
    fun `with shuffle on a song to play next comes right after the song that plays`() = runTest {
        val queue = commands()
        queue.replace(uris(10), startIndex = 3, source = null, shuffle = true)
        runCurrent()

        queue.add(listOf("x"), next = true)
        runCurrent()

        val order = requireNotNull(window.entries.playOrder())
        assertEquals("x", window.entries.list[order[1]].item.mediaId)
        assertEquals("x", player.getMediaItemAt(player.currentMediaItemIndex + 1).mediaId)
    }

    @Test
    fun `with shuffle on a move changes the order of play and the queue stays`() = runTest {
        val queue = commands()
        queue.replace(uris(10), startIndex = 3, source = album, shuffle = true)
        runCurrent()
        val before = requireNotNull(window.entries.playOrder())

        queue.move(from = before[5], to = before[1])
        val up = requireNotNull(window.entries.playOrder())
        queue.move(from = before[5], to = before[2])
        val down = requireNotNull(window.entries.playOrder())

        assertEquals(uris(10), ids())
        assertEquals(before.toMutableList().apply { add(1, removeAt(5)) }, up)
        assertEquals(up.toMutableList().apply { add(3, removeAt(1)) }, down)
        assertEquals(down.map { "s$it" }, held())
        assertEquals("s3", player.currentMediaItem?.mediaId)
        assertEquals(album, window.playlistMetadata.toQueueSource())
    }

    @Test
    fun `with shuffle on a move in a long queue changes what the player holds`() = runTest {
        val queue = commands()
        queue.replace(uris(2_000), startIndex = 0, source = null, shuffle = true)
        runCurrent()
        val before = requireNotNull(window.entries.playOrder())

        queue.move(from = before[1_500], to = before[1])

        assertEquals("s${before[1_500]}", player.getMediaItemAt(player.currentMediaItemIndex + 1).mediaId)
        assertEquals(uris(2_000), ids())
    }

    @Test
    fun `keeping only the song that plays takes the whole queue away, also the songs the player does not hold`() =
        runTest {
            val queue = commands()
            window.setMediaItems(uris(2_000).map { MediaItem.Builder().setMediaId(it).build() }, 1_000, 0)

            queue.keepOnlyCurrent()

            assertEquals(listOf("s1000"), ids())
            assertEquals(listOf("s1000"), held())
        }

    @Test
    fun `a far song whose texts were not read yet gets them before it goes into the player`() = runTest {
        val texts = CompletableDeferred<Unit>()
        val queue = commands { items ->
            texts.await()
            titled(items)
        }
        queue.replace(uris(2_000), startIndex = 0, source = null, shuffle = null)
        texts.complete(Unit)
        runCurrent()
        queue.cancel()

        queue.playAt(1_900)
        runCurrent()

        assertEquals("s1900", player.currentMediaItem?.mediaId)
        assertEquals("Title of s1900", player.currentMediaItem?.mediaMetadata?.title)
    }
}
