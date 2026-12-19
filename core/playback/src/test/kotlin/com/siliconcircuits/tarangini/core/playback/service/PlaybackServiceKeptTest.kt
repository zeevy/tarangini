/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.service

import android.net.Uri
import android.os.Bundle
import android.os.Looper
import android.os.Process
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaLibraryInfo
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSourceUtil
import androidx.media3.datasource.DataSpec
import androidx.media3.session.MediaSession
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import com.siliconcircuits.tarangini.core.playback.TestPlaybackApp
import com.siliconcircuits.tarangini.core.playback.kept.keptKey
import com.siliconcircuits.tarangini.core.playback.storage.storageDataSourceFactory
import com.siliconcircuits.tarangini.core.testing.storage.FakeStorageSource
import com.siliconcircuits.tarangini.core.testing.storage.storageSourcesOf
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

// The data source classes of Media3 are API that may still change.
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = TestPlaybackApp::class)
class PlaybackServiceKeptTest {
    private val app = RuntimeEnvironment.getApplication() as TestPlaybackApp
    private val bytes = javaClass.getResourceAsStream("/gapless/with-delay-header-1.mp3")!!.use { it.readBytes() }
    private val cloud = FakeStorageSource(id = "s3").apply { put("a.mp3", bytes) }
    private val address = StorageAddress("s3", "a.mp3").uri
    private val key = keptKey(address, "${bytes.size}-1")

    init {
        app.storageSources += cloud
        app.songs.versions[address] = "${bytes.size}-1"
    }

    private fun service() = Robolectric.buildService(PlaybackService::class.java).also { it.create() }

    private fun runUntil(done: () -> Boolean) {
        val main = shadowOf(Looper.getMainLooper())
        var tries = 0
        while (tries++ < TRIES && !done()) {
            main.idleFor(Duration.ofMillis(STEP_MS))
            Thread.sleep(STEP_MS)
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
    fun `what an earlier run left in the middle of a song is removed when the service starts`() {
        val source = app.keptCache.readingThrough(
            storageDataSourceFactory {
                storageSourcesOf(cloud)
            },
        ) { key }.createDataSource()
        source.open(DataSpec(Uri.parse(address)))
        DataSourceUtil.readToEnd(source)
        source.close()

        val service = service()
        runUntil { app.keptCache.keys().isEmpty() }

        assertEquals(emptySet<String>(), app.keptCache.keys())
        service.destroy()
    }

    @Test
    fun `a cloud song is copied while it streams, and the copy goes when it was not heard`() {
        val service = service()
        val player = service.get().player()
        player.setMediaItem(MediaItem.Builder().setMediaId(address).setUri(address).build())
        player.prepare()
        runUntil { app.keptCache.keys().isNotEmpty() && key !in app.keptCache.open }
        val copied = app.keptCache.keys()

        player.clearMediaItems()
        runUntil { app.keptCache.keys().isEmpty() }

        assertEquals(setOf(key), copied)
        assertTrue(app.keptCache.keys().isEmpty())
        service.destroy()
    }

    private companion object {
        const val STEP_MS = 10L
        const val TRIES = 500
    }
}
