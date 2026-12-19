/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.kept

import android.content.Context
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.exoplayer.ExoPlayer
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import com.siliconcircuits.tarangini.core.playback.player.createPlayer
import com.siliconcircuits.tarangini.core.playback.storage.storageDataSourceFactory
import com.siliconcircuits.tarangini.core.testing.storage.FakeStorageSource
import com.siliconcircuits.tarangini.core.testing.storage.storageSourcesOf
import java.time.Duration
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/**
 * Pins that the real player of the app leaves the whole file in the cache of the kept songs: a
 * song whose reader stops early must still be kept. It fails when a Media3 update reads another way.
 */
// The player is built with API that may still change.
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class KeptPlaybackTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val context: Context = RuntimeEnvironment.getApplication()
    private val kept by lazy { KeptCache({ folder.root }, { StandaloneDatabaseProvider(context) }) }
    private val cloud = FakeStorageSource(id = "s3")
    private var player: ExoPlayer? = null

    @After
    fun release() {
        player?.release()
    }

    private fun resource(name: String) = javaClass.getResourceAsStream("/gapless/$name")!!.use { it.readBytes() }

    /** Loads the file into the player, waits until it is read, and tells whether the copy is whole. */
    private fun loadedWhole(path: String, bytes: ByteArray): Boolean {
        cloud.put(path, bytes)
        val address = StorageAddress("s3", path).uri
        val key = keptKey(address, "${bytes.size}-1")
        val storage = kept.readingThrough(storageDataSourceFactory { storageSourcesOf(cloud) }) { key }
        val player = createPlayer(context, storage = storage) { OkHttpClient() }.also { this.player = it }
        player.setMediaItem(MediaItem.fromUri(address))
        player.prepare()

        val main = shadowOf(Looper.getMainLooper())
        var tries = 0
        fun reading() = kept.keys().isEmpty() || key in kept.open || player.isLoading
        while (tries++ < TRIES && reading()) {
            main.idleFor(Duration.ofMillis(STEP_MS))
            Thread.sleep(STEP_MS)
        }
        assertNull(player.playerError)
        return kept.keepIfWhole(key)
    }

    @Test
    fun `an MP3 with a tag after its last frame is whole`() {
        val tag = "TAG".toByteArray() + ByteArray(125)

        assertTrue(loadedWhole("a.mp3", resource("with-delay-header-1.mp3") + tag))
    }

    @Test
    fun `an M4A file is whole`() {
        assertTrue(loadedWhole("a.m4a", resource("with-edit-list-skip-1.m4a")))
    }

    private companion object {
        const val STEP_MS = 10L
        const val TRIES = 500
    }
}
