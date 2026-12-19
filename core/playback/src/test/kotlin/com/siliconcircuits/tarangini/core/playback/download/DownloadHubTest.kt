/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.download

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.exoplayer.offline.DownloadManager
import com.siliconcircuits.tarangini.core.testing.settings.FakeDownloadSettings
import com.siliconcircuits.tarangini.core.testing.stats.FakeDataCounter
import com.siliconcircuits.tarangini.core.testing.storage.storageSourcesOf
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

// The download classes of Media3 are API that may still change.
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class DownloadHubTest {
    private val context = RuntimeEnvironment.getApplication()
    private val scope = MainScope()
    private val disk = Executors.newSingleThreadExecutor { Thread(it, "disk") }.asCoroutineDispatcher()
    private val folder = Files.createTempDirectory("downloads").toFile()
    private val openedOn = CopyOnWriteArrayList<String>()
    private val cache = DownloadCache(
        {
            openedOn += Thread.currentThread().name.substringBefore(" @")
            folder
        },
        { StandaloneDatabaseProvider(context) },
    )
    private val hub =
        DownloadHub(context, cache, storageSourcesOf(), FakeDownloadSettings(), FakeDataCounter(), scope, disk)
    private var manager: DownloadManager? = null

    @After
    fun release() {
        manager?.release()
        cache.cache.release()
        scope.cancel()
        disk.close()
        folder.deleteRecursively()
    }

    @Test
    fun `the cache is opened on the dispatcher for the disk, not on the thread that makes the manager`() {
        manager = runBlocking { hub.openManager() }

        assertEquals(setOf("disk"), openedOn.toSet())
    }
}
