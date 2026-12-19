/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.card

import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.exoplayer.ExoPlayer
import com.siliconcircuits.tarangini.core.domain.playback.NowPlayingCard
import com.siliconcircuits.tarangini.core.domain.playback.NowPlayingCards
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class NowPlayingFeedTest {
    private val player = ExoPlayer.Builder(RuntimeEnvironment.getApplication()).build()
    private val scope: CoroutineScope = MainScope()
    private val shown = mutableListOf<NowPlayingCard?>()
    private val view = NowPlayingCards { card -> shown += card }

    private fun song(id: Int, title: String) = MediaItem.Builder()
        .setMediaId("content://media/external/audio/media/$id")
        .setUri("content://media/external/audio/media/$id")
        .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setArtist("Ravi").build())
        .build()

    private fun settle() = shadowOf(Looper.getMainLooper()).idle()

    @After
    fun release() {
        player.release()
        scope.cancel()
    }

    @Test
    fun `a view gets the song and then play, and not the empty player at the start`() {
        player.addListener(NowPlayingFeed(player, setOf(view), scope, Dispatchers.Unconfined))
        settle()

        player.setMediaItems(listOf(song(1, "Bhairavi")))
        settle()
        player.play()
        settle()

        val bhairavi = NowPlayingCard("Bhairavi", "Ravi", "content://media/external/audio/media/1", showsPause = false)
        assertEquals(listOf(bhairavi, bhairavi.copy(showsPause = true)), shown)
    }

    @Test
    fun `the next song is passed on, a seek sends nothing`() {
        player.setMediaItems(listOf(song(1, "Bhairavi"), song(2, "Yaman")))
        settle()
        player.addListener(NowPlayingFeed(player, setOf(view), scope, Dispatchers.Unconfined))
        settle()

        player.seekTo(0, 30_000)
        settle()
        player.seekToNextMediaItem()
        settle()

        assertEquals(listOf("Yaman"), shown.map { it?.title })
    }

    @Test
    fun `a stream has no cover address`() {
        val address = "https://radio.example/live"
        val stream = MediaItem.Builder().setMediaId(address).setUri(address).build()
        player.setMediaItems(listOf(stream))
        settle()

        assertNull(cardOf(player)?.songUri)
    }

    @Test
    fun `at the end of the service the views show a play button`() {
        player.setMediaItems(listOf(song(1, "Bhairavi")))
        player.play()
        val feed = NowPlayingFeed(player, setOf(view), scope, Dispatchers.Unconfined)
        settle()

        feed.end()
        settle()

        assertEquals(listOf(false), shown.map { it?.showsPause })
    }

    @Test
    fun `a view that fails does not stop the others`() {
        val broken = NowPlayingCards { error("The view is gone") }
        player.setMediaItems(listOf(song(1, "Bhairavi")))
        settle()

        player.addListener(NowPlayingFeed(player, linkedSetOf(broken, view), scope, Dispatchers.Unconfined))
        settle()
        player.play()
        settle()

        assertEquals(listOf("Bhairavi"), shown.map { it?.title })
    }

    @Test
    fun `a view is called on the dispatcher for the disk, not on the main thread`() {
        val threads = CopyOnWriteArrayList<String>()
        val called = CountDownLatch(1)
        val onDisk = NowPlayingCards {
            threads += Thread.currentThread().name.substringBefore(" @")
            called.countDown()
        }
        val executor = Executors.newSingleThreadExecutor { Thread(it, "disk") }
        executor.asCoroutineDispatcher().use { disk ->
            player.setMediaItems(listOf(song(1, "Bhairavi")))
            player.addListener(NowPlayingFeed(player, setOf(onDisk), scope, disk))
            settle()
            player.play()
            settle()

            assertTrue(called.await(5, TimeUnit.SECONDS))
            assertEquals(setOf("disk"), threads.toSet())
        }
    }

    @Test
    fun `the last card at the end comes after a slow view has written the one before`() {
        val shown = CopyOnWriteArrayList<Boolean?>()
        val writing = CountDownLatch(1)
        val finish = CountDownLatch(1)
        val slow = NowPlayingCards { card ->
            if (card?.showsPause == true) {
                writing.countDown()
                finish.await(5, TimeUnit.SECONDS)
            }
            shown += card?.showsPause
        }
        Executors.newFixedThreadPool(2).asCoroutineDispatcher().use { disk ->
            player.setMediaItems(listOf(song(1, "Bhairavi")))
            val feed = NowPlayingFeed(player, setOf(slow), scope, disk)
            player.addListener(feed)
            settle()
            player.play()
            settle()
            assertTrue(writing.await(5, TimeUnit.SECONDS))

            feed.end()
            settle()
            // Time for the last card to overtake the slow one, if it could.
            Thread.sleep(200)
            finish.countDown()
            val until = System.currentTimeMillis() + 5_000
            while (shown.size < 2 && System.currentTimeMillis() < until) {
                settle()
                Thread.sleep(10)
            }

            assertEquals(listOf(true, false), shown.toList())
        }
    }
}
