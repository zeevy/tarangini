/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.source.s3

import com.siliconcircuits.tarangini.core.domain.storage.ByteRange
import com.siliconcircuits.tarangini.core.domain.storage.StorageEntry
import com.siliconcircuits.tarangini.source.s3.cloud.Sealer
import java.io.File
import java.io.FileNotFoundException
import java.nio.file.Files
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class S3StorageSourceTest {
    private val server = MockWebServer().apply { start() }
    private val folder: File = Files.createTempDirectory("s3").toFile()
    private val connections = S3Connections(File(folder, "c.properties"), PlainSealer())

    @After
    fun stop() = server.close()

    private fun source(scope: kotlinx.coroutines.test.TestScope) =
        S3StorageSource(connections, { server.client(it) }, StandardTestDispatcher(scope.testScheduler))

    @Test
    fun `with no connection the source lists nothing and asks nothing`() = runTest {
        assertEquals(emptyList<StorageEntry>(), source(this).list(""))
        assertEquals(emptyList<StorageEntry>(), source(this).listAll())
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `the top lists the folder of the connection, and paths are whole keys without the marker`() = runTest {
        connections.save(testConnection.copy(folder = "music"))
        server.enqueue(
            MockResponse.Builder().body(
                listing(listOf("music/Rock/"), mapOf("music/" to 0, "music/a.mp3" to 5)),
            ).build(),
        )

        val entries = source(this).list("")

        assertEquals(
            listOf(
                StorageEntry("music/Rock", "Rock", isFolder = true),
                StorageEntry("music/a.mp3", "a.mp3", isFolder = false, sizeBytes = 5, modifiedMs = 1_793_521_800_000),
            ),
            entries,
        )
        assertEquals("delimiter=%2F&list-type=2&prefix=music%2F", server.takeRequest().url.encodedQuery)
    }

    @Test
    fun `a folder is listed by its own path`() = runTest {
        connections.save(testConnection.copy(folder = "music"))
        server.enqueue(MockResponse.Builder().body(listing(emptyList(), emptyMap())).build())

        source(this).list("music/Rock")

        assertEquals("delimiter=%2F&list-type=2&prefix=music%2FRock%2F", server.takeRequest().url.encodedQuery)
    }

    @Test
    fun `a flat list gives whole keys, names from the top, and no folder marker`() = runTest {
        connections.save(testConnection.copy(folder = "music"))
        server.enqueue(
            MockResponse.Builder().body(
                listing(
                    emptyList(),
                    mapOf(
                        "music/" to 0,
                        "music/Rock/" to 0,
                        "music/a.mp3" to 5,
                        "music/Rock/b.mp3" to 6,
                    ),
                ),
            ).build(),
        )

        val entries = source(this).listAll()

        assertEquals(
            listOf(
                StorageEntry("music/a.mp3", "a.mp3", isFolder = false, sizeBytes = 5, modifiedMs = 1_793_521_800_000),
                StorageEntry(
                    "music/Rock/b.mp3",
                    "Rock/b.mp3",
                    isFolder = false,
                    sizeBytes = 6,
                    modifiedMs = 1_793_521_800_000,
                ),
            ),
            entries,
        )
        assertEquals("list-type=2&prefix=music%2F", server.takeRequest().url.encodedQuery)
    }

    @Test
    fun `a flat list cut by the page cap is not given, so the scan walks the folders`() = runTest {
        connections.save(testConnection)
        repeat(100) {
            server.enqueue(MockResponse.Builder().body(listing(emptyList(), mapOf("n$it.txt" to 1), "t$it")).build())
        }

        assertNull(source(this).listAll())
        assertEquals(100, server.requestCount)
    }

    @Test
    fun `with no connection a flat list is empty and asks nothing`() = runTest {
        assertEquals(emptyList<StorageEntry>(), source(this).listAll())
        assertEquals(0, server.requestCount)
    }

    @Test(expected = FileNotFoundException::class)
    fun `with no connection a file cannot be opened`() = runTest {
        source(this).open("a.mp3", ByteRange())
    }

    @Test
    fun `the name is the bucket, or the service before one is set up`() = runTest {
        assertEquals("Amazon S3", source(this).name)
        connections.save(testConnection)
        assertEquals("songs", source(this).name)
    }
}

/** Seals by turning the bytes around: enough to see that the file never holds the plain secret. */
internal class PlainSealer : Sealer {
    override fun seal(plain: ByteArray) = plain.reversedArray()

    override fun open(sealed: ByteArray): ByteArray? = sealed.reversedArray()
}
