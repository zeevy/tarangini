/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.storage

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSourceException
import androidx.media3.datasource.DataSourceUtil
import androidx.media3.datasource.DataSpec
import com.siliconcircuits.tarangini.core.domain.storage.ByteRange
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import com.siliconcircuits.tarangini.core.domain.storage.StorageEntry
import com.siliconcircuits.tarangini.core.domain.storage.StorageException
import com.siliconcircuits.tarangini.core.domain.storage.StorageFile
import com.siliconcircuits.tarangini.core.domain.storage.StorageProblem
import com.siliconcircuits.tarangini.core.domain.storage.StorageSource
import com.siliconcircuits.tarangini.core.domain.storage.storageProblem
import com.siliconcircuits.tarangini.core.playback.source.RefusedAddressException
import com.siliconcircuits.tarangini.core.playback.source.streamDataSourceFactory
import com.siliconcircuits.tarangini.core.testing.storage.FakeStorageSource
import com.siliconcircuits.tarangini.core.testing.storage.storageSourcesOf
import java.io.IOException
import java.io.InputStream
import okhttp3.OkHttpClient
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

// The data source classes of Media3 are API that may still change.
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class StorageDataSourceTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val bytes = ByteArray(1_000) { it.toByte() }
    private val cloud = FakeStorageSource(id = "s3").apply { put("music/a.mp3", bytes) }

    /** The player's own data source, with the storage sources as the player gets them. */
    private val factory =
        streamDataSourceFactory(context, storageDataSourceFactory { storageSourcesOf(cloud) }) { OkHttpClient() }

    private fun address(path: String): Uri = Uri.parse(StorageAddress("s3", path).uri)

    private fun DataSource.Factory.read(spec: DataSpec): Pair<Long, ByteArray> {
        val source = createDataSource()
        try {
            val length = source.open(spec)
            return length to DataSourceUtil.readToEnd(source)
        } finally {
            source.close()
        }
    }

    private fun failureOf(spec: DataSpec, from: DataSource.Factory = factory): Int =
        assertThrows(DataSourceException::class.java) { from.read(spec) }.reason

    @Test
    fun `a whole file is read, with its size as the length of the load`() {
        val (length, read) = factory.read(DataSpec(address("music/a.mp3")))

        assertEquals(1_000L, length)
        assertArrayEquals(bytes, read)
    }

    @Test
    fun `a range of the player is the range the source opens`() {
        val (length, read) = factory.read(
            DataSpec.Builder().setUri(address("music/a.mp3")).setPosition(100).setLength(50).build(),
        )

        assertEquals(50L, length)
        assertArrayEquals(bytes.copyOfRange(100, 150), read)
        assertEquals("music/a.mp3" to ByteRange(100, 50), cloud.opened.last())
    }

    @Test
    fun `a jump with no length reads to the end of the file`() {
        val (length, read) = factory.read(DataSpec.Builder().setUri(address("music/a.mp3")).setPosition(990).build())

        assertEquals(10L, length)
        assertArrayEquals(bytes.copyOfRange(990, 1_000), read)
    }

    @Test
    fun `a jump past the end is out of range, as the player knows it from a file of the phone`() {
        val spec = DataSpec.Builder().setUri(address("music/a.mp3")).setPosition(5_000).build()

        assertEquals(PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE, failureOf(spec))
    }

    @Test
    fun `a file that is gone and a source that is gone are files not found, so the player goes on`() {
        assertEquals(PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND, failureOf(DataSpec(address("gone.mp3"))))
        val other = Uri.parse(StorageAddress("webdav", "a.mp3").uri)
        assertEquals(PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND, failureOf(DataSpec(other)))
    }

    @Test
    fun `a source that cannot be reached is a network failure`() {
        cloud.failing = true

        assertEquals(
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            failureOf(DataSpec(address("music/a.mp3"))),
        )
    }

    @Test
    fun `a refused key and a refused read get codes of their own, and a limit is a network failure`() {
        val problems = mapOf(
            StorageProblem.SIGN_IN_NEEDED to ERROR_CODE_SIGN_IN_NEEDED,
            StorageProblem.NOT_ALLOWED to ERROR_CODE_NOT_ALLOWED,
            StorageProblem.LIMIT to PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        )
        problems.forEach { (problem, code) ->
            val refusing = object : StorageSource {
                override val id = "s3"
                override val name = "Test"

                override suspend fun list(folder: String): List<StorageEntry> = emptyList()

                override fun open(path: String, range: ByteRange): StorageFile =
                    throw StorageException(problem, "refused with SECRET")
            }
            val failure = assertThrows(DataSourceException::class.java) {
                StorageDataSource({ storageSourcesOf(refusing) }).open(DataSpec(address("a.mp3")))
            }

            assertEquals("$problem", code, failure.reason)
            // The kind stays readable, and no text of the source reaches the log.
            assertEquals(problem, failure.storageProblem())
            generateSequence<Throwable>(failure) { it.cause }.forEach {
                assertFalse(it.message.orEmpty().contains("SECRET"))
            }
        }
    }

    @Test
    fun `without the storage sources, a storage address is refused like any other`() {
        val noStorage = streamDataSourceFactory(context) { OkHttpClient() }

        assertThrows(RefusedAddressException::class.java) { noStorage.read(DataSpec(address("music/a.mp3"))) }
    }

    /** A source whose file has no known size and gives [size] bytes, or never ends when it is null. */
    private fun unknownSizeSource(size: Long?) = object : StorageSource {
        override val id = "s3"
        override val name = "Test"

        override suspend fun list(folder: String): List<StorageEntry> = emptyList()

        override fun open(path: String, range: ByteRange) = StorageFile(
            object : InputStream() {
                private var given = 0L

                override fun read(): Int = if (size != null && given >= size) -1 else (given++ and 0x7f).toInt()

                override fun read(b: ByteArray, off: Int, len: Int): Int {
                    val n = if (size == null) len.toLong() else minOf(len.toLong(), size - given)
                    if (n <= 0) return -1
                    given += n
                    return n.toInt()
                }
            },
            totalBytes = null,
        )
    }

    private fun readAll(source: StorageDataSource, spec: DataSpec): Int {
        source.open(spec)
        try {
            return DataSourceUtil.readToEnd(source).size
        } finally {
            source.close()
        }
    }

    @Test
    fun `a stream with no size that goes past the limit stops with the size error`() {
        val source = StorageDataSource({ storageSourcesOf(unknownSizeSource(null)) }, maxUnknownBytes = 5_000)

        val failure = assertThrows(SizeLimitException::class.java) { readAll(source, DataSpec(address("a.mp3"))) }

        assertEquals("The file is larger than the limit", failure.message)
    }

    @Test
    fun `a stream with no size that ends within the limit reads fine, also at the limit itself`() {
        assertEquals(
            4_000,
            readAll(
                StorageDataSource({
                    storageSourcesOf(unknownSizeSource(4_000))
                }, 5_000),
                DataSpec(address("a.mp3")),
            ),
        )
        assertEquals(
            5_000,
            readAll(
                StorageDataSource({
                    storageSourcesOf(unknownSizeSource(5_000))
                }, 5_000),
                DataSpec(address("a.mp3")),
            ),
        )
    }

    @Test
    fun `a file of known size is read in full, the limit for unknown sizes does not apply`() {
        val source = StorageDataSource({ storageSourcesOf(cloud) }, maxUnknownBytes = 10)

        assertEquals(1_000, readAll(source, DataSpec(address("music/a.mp3"))))
    }

    @Test
    fun `a source failure reaches the player without its text`() {
        val secret = "https://bucket.example/a.mp3?X-Signature=SECRET"
        val leaking = object : StorageSource {
            override val id = "s3"
            override val name = "Test"

            override suspend fun list(folder: String): List<StorageEntry> = emptyList()

            override fun open(path: String, range: ByteRange): StorageFile = throw IOException(secret)
        }
        val failure = assertThrows(DataSourceException::class.java) {
            StorageDataSource({ storageSourcesOf(leaking) }).open(DataSpec(address("a.mp3")))
        }

        assertEquals(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED, failure.reason)
        generateSequence<Throwable>(failure) { it.cause }.forEach {
            assertFalse(it.message.orEmpty().contains("SECRET"))
        }
        assertTrue(failure.cause?.message.orEmpty().contains("java.io.IOException"))
    }

    @Test
    fun `a source failure that is not an IOException also reaches the player without its text`() {
        val leaking = object : StorageSource {
            override val id = "s3"
            override val name = "Test"

            override suspend fun list(folder: String): List<StorageEntry> = emptyList()

            override fun open(path: String, range: ByteRange): StorageFile = error("bad answer SECRET")
        }
        val failure = assertThrows(DataSourceException::class.java) {
            StorageDataSource({ storageSourcesOf(leaking) }).open(DataSpec(address("a.mp3")))
        }

        generateSequence<Throwable>(failure) { it.cause }.forEach {
            assertFalse(it.message.orEmpty().contains("SECRET"))
        }
    }
}
