/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.player

import android.content.Context
import android.net.Uri
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import java.io.File
import java.time.Duration
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/**
 * Pins what Media3 does with an MP3 that has a long run of zero bytes between its tag and its first
 * frame, as some files in a music collection have. Media3 gives up looking for a frame and reports a
 * container it does not know. [SkipUnplayableFile] skips on that code; this test fails when a Media3
 * update reports such a file another way.
 */
@RunWith(RobolectricTestRunner::class)
class BrokenFileTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val context: Context = RuntimeEnvironment.getApplication()
    private val player: ExoPlayer = ExoPlayer.Builder(context).build()

    @After
    fun release() = player.release()

    /** An ID3 tag header with no frames, then zeros, then a good MP3 file. */
    private fun brokenFile(): Uri {
        val good = javaClass.getResourceAsStream("/gapless/no-delay-header-1.mp3")!!.use { it.readBytes() }
        val emptyTag = byteArrayOf('I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), 4, 0, 0, 0, 0, 0, 0)
        val file = File(folder.root, "broken.mp3")
        file.writeBytes(emptyTag + ByteArray(ZEROS) + good)
        return Uri.fromFile(file)
    }

    private fun goodFile(): Uri {
        val file = File(folder.root, "good.mp3")
        javaClass.getResourceAsStream("/gapless/no-delay-header-2.mp3")!!.use { file.writeBytes(it.readBytes()) }
        return Uri.fromFile(file)
    }

    /** Runs the player threads until [done] is true, for 10 seconds at most. */
    private fun runUntil(done: () -> Boolean) {
        val main = shadowOf(Looper.getMainLooper())
        repeat(TRIES) {
            if (done()) return
            main.idleFor(Duration.ofMillis(STEP_MS))
            Thread.sleep(STEP_MS)
        }
    }

    @Test
    fun `zeros before the first frame are reported as a container Media3 does not know`() {
        player.setMediaItem(MediaItem.fromUri(brokenFile()))
        player.prepare()

        runUntil { player.playerError != null }

        assertEquals(PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED, player.playerError?.errorCode)
    }

    @Test
    fun `the player goes on with the next song after such a file`() {
        player.addListener(SkipUnplayableFile(player))
        player.setMediaItems(listOf(MediaItem.fromUri(brokenFile()), MediaItem.fromUri(goodFile())))
        player.prepare()

        runUntil { player.currentMediaItemIndex == 1 && player.playbackState != Player.STATE_IDLE }

        assertEquals(1, player.currentMediaItemIndex)
        assertTrue(player.playbackState != Player.STATE_IDLE)
    }

    private companion object {
        /** About the size of the gap in the file that showed the fault. */
        const val ZEROS = 900_000
        const val STEP_MS = 10L
        const val TRIES = 1_000
    }
}
