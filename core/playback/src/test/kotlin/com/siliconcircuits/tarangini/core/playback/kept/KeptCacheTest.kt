/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.kept

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSink
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSourceUtil
import androidx.media3.datasource.DataSpec
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import com.siliconcircuits.tarangini.core.playback.storage.storageDataSourceFactory
import com.siliconcircuits.tarangini.core.testing.storage.FakeStorageSource
import com.siliconcircuits.tarangini.core.testing.storage.storageSourcesOf
import java.io.ByteArrayOutputStream
import java.io.IOException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

// The data source classes of Media3 are API that may still change.
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class KeptCacheTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val context: Context = RuntimeEnvironment.getApplication()

    // Larger than the rest of a file that is read at close, so a part read stays a part.
    private val bytes = ByteArray(600_000) { (it % 251).toByte() }
    private val cloud = FakeStorageSource(id = "s3").apply { put("a.mp3", bytes) }
    private val address = Uri.parse(StorageAddress("s3", "a.mp3").uri)
    private val key = keptKey(address.toString(), "${bytes.size}-7")

    private val kept by lazy { keptCache() }
    private val factory by lazy { kept.readingThrough(storageDataSourceFactory { storageSourcesOf(cloud) }) { key } }

    private fun keptCache() = KeptCache({ folder.root }, { StandaloneDatabaseProvider(context) })

    private fun DataSource.Factory.read(position: Long = 0): ByteArray {
        val source = createDataSource()
        try {
            source.open(DataSpec.Builder().setUri(address).setPosition(position).build())
            return DataSourceUtil.readToEnd(source)
        } finally {
            source.close()
        }
    }

    /** Reads [count] bytes from [position] and closes, as a player does when the person skips or seeks. */
    private fun DataSource.Factory.readPart(position: Long, count: Int) {
        val source = createDataSource()
        source.open(DataSpec.Builder().setUri(address).setPosition(position).build())
        source.readInto(ByteArrayOutputStream(), count)
        source.close()
    }

    private fun DataSource.readInto(into: ByteArrayOutputStream, count: Int) {
        val buffer = ByteArray(10_000)
        var left = count
        while (left > 0) {
            val read = read(buffer, 0, minOf(left, buffer.size))
            if (read == C.RESULT_END_OF_INPUT) return
            into.write(buffer, 0, read)
            left -= read
        }
    }

    @Test
    fun `a file read to its end can be kept, and then plays with no network`() {
        assertArrayEquals(bytes, factory.read())

        assertTrue(kept.keepIfWhole(key))
        cloud.failing = true

        assertTrue(kept.isKept(key))
        assertArrayEquals(bytes, factory.read())
        assertEquals(bytes.size.toLong(), kept.sizeOf(key))
        assertTrue(kept.hasFiles())
    }

    @Test
    fun `a file read in part is not kept`() {
        factory.readPart(0, 100_000)

        assertFalse(kept.keepIfWhole(key))
        assertFalse(kept.isKept(key))
    }

    @Test
    fun `a jump past the read part leaves a hole, so the file is not whole until the hole is read`() {
        factory.readPart(0, 100_000)
        factory.read(position = 500_000)

        val withHole = kept.keepIfWhole(key)
        assertArrayEquals(bytes, factory.read())

        assertFalse(withHole)
        assertTrue(kept.keepIfWhole(key))
    }

    @Test
    fun `a short rest the player does not read is read at close, such as a tag at the end of an MP3`() {
        factory.readPart(0, bytes.size - 128)

        assertTrue(kept.keepIfWhole(key))
    }

    @Test
    fun `two readers of one file both get its bytes, and it is kept once`() {
        val first = factory.createDataSource()
        val second = factory.createDataSource()
        val fromFirst = ByteArrayOutputStream()
        val fromSecond = ByteArrayOutputStream()
        first.open(DataSpec(address))
        first.readInto(fromFirst, 100_000)
        second.open(DataSpec(address))
        second.readInto(fromSecond, 300_000)
        first.readInto(fromFirst, bytes.size)
        second.readInto(fromSecond, bytes.size)
        val busy = key in kept.open
        first.close()
        second.close()

        assertArrayEquals(bytes, fromFirst.toByteArray())
        assertArrayEquals(bytes, fromSecond.toByteArray())
        assertTrue(busy)
        assertFalse(key in kept.open)
        assertTrue(kept.keepIfWhole(key))
        assertEquals(bytes.size.toLong(), kept.sizeOf(key))
    }

    @Test
    fun `a copy left by a crash in the middle of a song has no mark`() {
        val source = factory.createDataSource()
        source.open(DataSpec(address))
        source.readInto(ByteArrayOutputStream(), 100_000)
        // Nothing is closed, as when the app is killed.
        kept.release()

        val after = keptCache()

        assertEquals(setOf(key), after.keys())
        assertFalse(after.isKept(key))
        assertFalse(after.keepIfWhole(key))
        after.remove(key)
        assertEquals(emptySet<String>(), after.keys())
    }

    @Test
    fun `a file whose size is not the size in the library changed, and is not kept`() {
        val stale = keptKey(address.toString(), "599999-7")
        kept.readingThrough(storageDataSourceFactory { storageSourcesOf(cloud) }) { stale }.read()

        assertFalse(kept.keepIfWhole(stale))
    }

    @Test
    fun `with no key the file is only read, and the folder is not made`() {
        val none = kept.readingThrough(storageDataSourceFactory { storageSourcesOf(cloud) }) { null }

        assertArrayEquals(bytes, none.read())
        assertFalse(kept.hasFiles())
    }

    @Test
    fun `a write that fails stops the copy and not the reading`() {
        var closed = false
        val full = object : DataSink {
            override fun open(dataSpec: DataSpec) = Unit
            override fun write(buffer: ByteArray, offset: Int, length: Int) = throw IOException("No space left")
            override fun close() {
                closed = true
            }
        }
        val sink = SparingDataSink(full)

        sink.open(DataSpec(address))
        sink.write(bytes, 0, 10)
        sink.write(bytes, 10, 10)
        sink.close()

        assertTrue(closed)
    }
}
