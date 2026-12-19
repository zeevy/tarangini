/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.kept

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.exoplayer.upstream.Loader
import com.siliconcircuits.tarangini.core.domain.storage.ByteRange
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import com.siliconcircuits.tarangini.core.domain.storage.StorageFile
import com.siliconcircuits.tarangini.core.domain.storage.StorageSource
import com.siliconcircuits.tarangini.core.playback.download.DownloadCache
import com.siliconcircuits.tarangini.core.playback.storage.storageDataSourceFactory
import com.siliconcircuits.tarangini.core.testing.hook.FakeCrashReporter
import com.siliconcircuits.tarangini.core.testing.library.FakePlayHistory
import com.siliconcircuits.tarangini.core.testing.library.FakeSongLookup
import com.siliconcircuits.tarangini.core.testing.settings.FakeDownloadSettings
import com.siliconcircuits.tarangini.core.testing.storage.FakeStorageSource
import com.siliconcircuits.tarangini.core.testing.storage.storageSourcesOf
import java.io.FilterInputStream
import java.io.InterruptedIOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * A skip near the end of a song while it still loads: the play ends first, and then the player
 * cancels the load, which interrupts its thread.
 */
// The loader and the data source classes of Media3 are API that may still change.
@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class KeptSkipTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val context: Context = RuntimeEnvironment.getApplication()
    private val database = StandaloneDatabaseProvider(context)
    private val kept by lazy { KeptCache({ folder.root.resolve("played") }, { database }) }
    private val downloads by lazy { DownloadCache({ folder.root.resolve("downloads") }, { database }) }
    private val bytes = ByteArray(SIZE) { it.toByte() }
    private val cloud = FakeStorageSource(id = "s3").apply { put("a.mp3", bytes) }
    private val address = StorageAddress("s3", "a.mp3").uri
    private val key = keptKey(address, "$SIZE-1")

    /** The cloud as a network client behaves: a read on an interrupted thread fails. */
    private val network = object : StorageSource by cloud {
        override fun open(path: String, range: ByteRange): StorageFile {
            val file = cloud.open(path, range)
            val stream = object : FilterInputStream(file) {
                override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                    if (Thread.currentThread().isInterrupted) throw InterruptedIOException("interrupted")
                    return super.read(buffer, offset, length)
                }
            }
            return StorageFile(stream, file.totalBytes)
        }
    }

    /** Reads all but the last bytes, then waits, as a load does whose buffer is full. */
    private class Load(private val source: DataSource, private val address: String) : Loader.Loadable {
        val read = CountDownLatch(1)

        override fun cancelLoad() = Unit

        override fun load() {
            try {
                source.open(DataSpec(Uri.parse(address)))
                val buffer = ByteArray(BUFFER)
                var left = SIZE - TAIL
                while (left > 0) left -= source.read(buffer, 0, minOf(BUFFER, left))
                read.countDown()
                // Spinning keeps the interrupt of the cancel, so the close runs with it.
                while (!Thread.currentThread().isInterrupted) Thread.yield()
            } finally {
                source.close()
            }
        }
    }

    private object Ignore : Loader.Callback<Load> {
        override fun onLoadCompleted(loadable: Load, elapsedRealtimeMs: Long, loadDurationMs: Long) = Unit

        override fun onLoadCanceled(loadable: Load, elapsedRealtimeMs: Long, loadDurationMs: Long, released: Boolean) =
            Unit

        override fun onLoadError(
            loadable: Load,
            elapsedRealtimeMs: Long,
            loadDurationMs: Long,
            error: java.io.IOException,
            errorCount: Int,
        ): Loader.LoadErrorAction = Loader.DONT_RETRY
    }

    @Test
    fun `a song skipped near its end while it loads is kept once the load has closed`() =
        runTest(UnconfinedTestDispatcher()) {
            val songs = FakeSongLookup().apply { versions[address] = "$SIZE-1" }
            val library = DefaultKeptSongs(
                kept,
                KeptLibrary(songs, FakePlayHistory(), downloads),
                FakeDownloadSettings(),
                UnconfinedTestDispatcher(testScheduler),
                FakeCrashReporter(),
                backgroundScope,
            )
            val storage = kept.readingThrough(storageDataSourceFactory { storageSourcesOf(network) }) { key }
            val load = Load(storage.createDataSource(), address)
            val loader = Loader("test")
            loader.startLoading(load, Ignore, 0)
            assertTrue(load.read.await(WAIT_S, TimeUnit.SECONDS))

            library.playEnded(address, heard = true, upNext = emptySet())
            loader.cancelLoading()
            val until = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_S)
            while (key in kept.open && System.nanoTime() < until) Thread.yield()
            loader.release()

            assertTrue(kept.isKept(key))
        }

    private companion object {
        const val SIZE = 400_000
        const val TAIL = 128
        const val BUFFER = 10_000
        const val WAIT_S = 10L
    }
}
