/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.service

import android.os.Bundle
import android.os.Looper
import android.os.Process
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaLibraryInfo
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import com.siliconcircuits.tarangini.core.playback.TestPlaybackApp
import com.siliconcircuits.tarangini.core.testing.storage.FakeStorageSource
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

// The player classes of Media3 are API that may still change.
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = TestPlaybackApp::class)
class PlaybackServiceListenedTest {
    private val app = RuntimeEnvironment.getApplication() as TestPlaybackApp
    private val address = StorageAddress("s3", "a.wav").uri

    init {
        app.storageSources += FakeStorageSource(id = "s3").apply { put("a.wav", silence()) }
    }

    /**
     * A silent song that is longer than the test listens. A short song on repeat starts again a
     * different number of times on each machine, and every new start writes the time heard.
     */
    private fun silence(): ByteArray {
        val data = SONG_SECONDS * BYTES_PER_SECOND
        val wav = ByteBuffer.allocate(WAV_HEADER + data).order(ByteOrder.LITTLE_ENDIAN)
        wav.put("RIFF".toByteArray()).putInt(WAV_HEADER - 8 + data).put("WAVEfmt ".toByteArray())
        // PCM, one channel, 16 bit.
        wav.putInt(16).putShort(1).putShort(1).putInt(BYTES_PER_SECOND / 2).putInt(BYTES_PER_SECOND)
        wav.putShort(2).putShort(16).put("data".toByteArray()).putInt(data)
        return wav.array()
    }

    private fun runUntil(done: () -> Boolean) {
        val main = shadowOf(Looper.getMainLooper())
        var tries = 0
        while (tries++ < TRIES && !done()) {
            main.idleFor(Duration.ofMillis(STEP_MS))
            Thread.sleep(SLEEP_MS)
        }
    }

    private fun PlaybackService.player(): Player {
        val caller = MediaSession.ControllerInfo.createTestOnlyControllerInfo(
            app.packageName,
            1,
            Process.myUid(),
            MediaLibraryInfo.VERSION_INT,
            MediaLibraryInfo.INTERFACE_VERSION,
            true,
            Bundle.EMPTY,
            true,
        )
        return requireNotNull(onGetSession(caller)).player
    }

    @Test
    fun `the time heard is added to the history once`() {
        val service = Robolectric.buildService(PlaybackService::class.java).also { it.create() }
        // The service must end even when a check fails, or the tests after this one cannot start theirs.
        try {
            val player = service.get().player()
            player.setMediaItem(MediaItem.Builder().setMediaId(address).setUri(address).build())
            player.prepare()
            player.play()
            runUntil { player.isPlaying }
            assertTrue("the song did not start", player.isPlaying)
            val main = shadowOf(Looper.getMainLooper())
            main.idleFor(Duration.ofSeconds(3))
            player.pause()
            runUntil { app.history.listened.isNotEmpty() }
            main.idleFor(Duration.ofSeconds(1))

            assertEquals(1, app.history.listened.size)
        } finally {
            service.destroy()
        }
    }

    private companion object {
        const val STEP_MS = 100L
        const val SLEEP_MS = 10L
        const val TRIES = 2_000
        const val SONG_SECONDS = 30
        const val BYTES_PER_SECOND = 16_000
        const val WAV_HEADER = 44
    }
}
