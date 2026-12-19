/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.storage

import android.net.Uri
import com.siliconcircuits.tarangini.core.domain.model.ArtistPhoto
import com.siliconcircuits.tarangini.core.domain.storage.ByteRange
import com.siliconcircuits.tarangini.core.domain.storage.StorageEntry
import com.siliconcircuits.tarangini.core.domain.storage.StorageFile
import com.siliconcircuits.tarangini.core.domain.storage.StorageSource
import com.siliconcircuits.tarangini.core.testing.storage.FakeStorageSource
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class DefaultArtistPhotosTest {
    private val context = RuntimeEnvironment.getApplication()
    private val cloud = FakeStorageSource(id = "s3")

    private fun TestScope.store() = DefaultArtistPhotos(context, this, StandardTestDispatcher(testScheduler))

    private fun bytesOf(photo: ArtistPhoto) = File(checkNotNull(Uri.parse(photo.uri).path)).readBytes()

    private fun credits(json: String) = cloud.put("Artists/credits.json", json.toByteArray())

    @Test
    fun `a photo of the folder Artists is copied under the name of the artist`() = runTest {
        cloud.put("Artists/Ravi Shankar.jpg", byteArrayOf(1, 2, 3))
        cloud.put("Artists/S. P. Balu.JPG", byteArrayOf(4))
        cloud.put("Artists/notes.txt", byteArrayOf(5))
        cloud.put("Other/Nobody.jpg", byteArrayOf(6))
        val store = store()

        store.copy(cloud)

        val photos = store.photos.first()
        assertEquals(setOf("Ravi Shankar", "S. P. Balu"), photos.keys)
        assertArrayEquals(byteArrayOf(1, 2, 3), bytesOf(photos.getValue("Ravi Shankar")))
        assertEquals("", photos.getValue("Ravi Shankar").author)
    }

    @Test
    fun `the author and the licence come from credits json`() = runTest {
        cloud.put("Artists/Ravi.jpg", byteArrayOf(1))
        cloud.put("Artists/Ali.jpg", byteArrayOf(2))
        credits("﻿" + """{"Ravi": {"author": "A. Person", "licence": "CC BY 4.0", "source": "x"}}""")
        val store = store()

        store.copy(cloud)

        val photos = store.photos.first()
        assertEquals("A. Person" to "CC BY 4.0", photos.getValue("Ravi").author to photos.getValue("Ravi").licence)
        assertEquals("", photos.getValue("Ali").licence)
    }

    @Test
    fun `a long or odd author is cut and cleaned`() = runTest {
        cloud.put("Artists/Ravi.jpg", byteArrayOf(1))
        credits("""{"Ravi": {"author": "a\nb${"c".repeat(500)}", "licence": 7}}""")
        val store = store()

        store.copy(cloud)

        val photo = store.photos.first().getValue("Ravi")
        assertEquals(ArtistPhotoFolder.MAX_CREDIT, photo.author.length)
        assertTrue(photo.author.startsWith("a bc"))
    }

    @Test
    fun `a broken credits file leaves the photos with no credits`() = runTest {
        cloud.put("Artists/Ravi.jpg", byteArrayOf(1))
        val store = store()

        listOf("not json", "[".repeat(200_000), """{"Ravi": 5}""").forEach { json ->
            credits(json)
            store.copy(cloud)
            assertEquals("", store.photos.first().getValue("Ravi").author)
        }
    }

    @Test
    fun `a file is read again only when its size or time changed`() = runTest {
        cloud.put("Artists/Ravi.jpg", byteArrayOf(1), modifiedMs = 1)
        credits("{}")
        val store = store()
        store.copy(cloud)
        val first = store.photos.first().getValue("Ravi").uri
        cloud.opened.clear()

        store.copy(cloud)
        assertTrue(cloud.opened.isEmpty())

        cloud.put("Artists/Ravi.jpg", byteArrayOf(9), modifiedMs = 2)
        store.copy(cloud)

        val changed = store.photos.first().getValue("Ravi")
        assertArrayEquals(byteArrayOf(9), bytesOf(changed))
        assertTrue(first != changed.uri)
        assertEquals(listOf("Artists/Ravi.jpg"), cloud.opened.map { it.first })
    }

    @Test
    fun `a photo that is gone from the storage is dropped, also with the whole folder`() = runTest {
        cloud.put("song.mp3")
        cloud.put("Artists/Ravi.jpg", byteArrayOf(1))
        cloud.put("Artists/Ali.jpg", byteArrayOf(2))
        val store = store()
        store.copy(cloud)

        cloud.remove("Artists/Ali.jpg")
        store.copy(cloud)
        assertEquals(setOf("Ravi"), store.photos.first().keys)

        cloud.remove("Artists/Ravi.jpg")
        store.copy(cloud)
        assertEquals(emptyMap<String, ArtistPhoto>(), store.photos.first())
    }

    @Test
    fun `a storage that cannot be listed keeps the copies`() = runTest {
        cloud.put("Artists/Ravi.jpg", byteArrayOf(1))
        val store = store()
        store.copy(cloud)
        cloud.failing = true

        store.copy(cloud)

        assertEquals(setOf("Ravi"), store.photos.first().keys)
    }

    @Test
    fun `a file that cannot be read keeps its old copy and the others are copied`() = runTest {
        cloud.put("Artists/Ravi.jpg", byteArrayOf(1), modifiedMs = 1)
        credits("""{"Ravi": {"author": "A"}}""")
        val store = store()
        store.copy(cloud)
        cloud.put("Artists/Ravi.jpg", byteArrayOf(2), modifiedMs = 2)
        cloud.put("Artists/Ali.jpg", byteArrayOf(3))
        credits("""{"Ravi": {"author": "Other"}}""")
        val broken = object : StorageSource by cloud {
            override fun open(path: String, range: ByteRange): StorageFile =
                if (path.endsWith("Ali.jpg")) cloud.open(path, range) else throw IOException("Lost")
        }

        store.copy(broken)

        val photos = store.photos.first()
        assertEquals(setOf("Ravi", "Ali"), photos.keys)
        assertArrayEquals(byteArrayOf(1), bytesOf(photos.getValue("Ravi")))
        assertEquals("A", photos.getValue("Ravi").author)
    }

    @Test
    fun `a photo over 1 MB is left out, whatever size the storage states`() = runTest {
        cloud.put("Artists/Stated.jpg", sizeBytes = DefaultArtistPhotos.MAX_PHOTO_BYTES + 1L)
        cloud.put("Artists/Real.jpg", ByteArray(DefaultArtistPhotos.MAX_PHOTO_BYTES + 1), sizeBytes = 1)
        cloud.put("Artists/Largest.jpg", ByteArray(DefaultArtistPhotos.MAX_PHOTO_BYTES))
        val store = store()

        store.copy(cloud)

        assertEquals(setOf("Largest"), store.photos.first().keys)
    }

    @Test
    fun `at most 2,000 photos are copied`() = runTest {
        repeat(DefaultArtistPhotos.MAX_PHOTOS + 5) { cloud.put("Artists/a$it.jpg", byteArrayOf(1)) }
        val store = store()

        store.copy(cloud)

        assertEquals(DefaultArtistPhotos.MAX_PHOTOS, store.photos.first().size)
    }

    @Test
    fun `a name with a path in it is refused`() = runTest {
        val names = listOf("../x.jpg", "a/b.jpg", "a\\b.jpg", "...jpg", "..jpg", ".jpg", "Ravi.jpg")
        val hostile = object : StorageSource by cloud {
            override suspend fun list(folder: String) = if (folder.isEmpty()) {
                listOf(StorageEntry("Artists", "Artists", isFolder = true))
            } else {
                names.map { StorageEntry(it, it, isFolder = false, sizeBytes = 1) }
            }

            override fun open(path: String, range: ByteRange) = StorageFile(ByteArrayInputStream(byteArrayOf(1)), 1)
        }
        val store = store()

        store.copy(hostile)

        assertEquals(setOf("Ravi"), store.photos.first().keys)
    }

    @Test
    fun `a completely empty listing, as of a locked storage, keeps the copies`() = runTest {
        cloud.put("Artists/Ravi.jpg", byteArrayOf(1))
        val store = store()
        store.copy(cloud)
        cloud.remove("Artists/Ravi.jpg")

        store.copy(cloud)

        assertEquals(setOf("Ravi"), store.photos.first().keys)
    }

    @Test
    fun `the index is saved in parts, and old copies stay until a pass is complete`() = runTest {
        cloud.put("Artists/Old.jpg", byteArrayOf(1))
        val store = store()
        store.copy(cloud)
        cloud.remove("Artists/Old.jpg")
        repeat(25) { cloud.put("Artists/p${it + 10}.jpg", byteArrayOf(1)) }
        val stopping = object : StorageSource by cloud {
            override fun open(path: String, range: ByteRange): StorageFile =
                if (path.endsWith("p34.jpg")) throw CancellationException("The app is ending") else cloud.open(path)
        }

        runCatching { store.copy(stopping) }

        val kept = store().photos.first().keys
        assertEquals(DefaultArtistPhotos.SAVE_EVERY + 1, kept.size)
        assertTrue("Old" in kept)

        store.copy(cloud)
        assertEquals(25, store.photos.first().size)
    }

    @Test
    fun `a change of the index alone gives a new value`() = runTest {
        cloud.put("Artists/Ravi.jpg", byteArrayOf(1))
        val store = store()
        store.copy(cloud)
        // The same files, with an index that names none of them.
        File(context.filesDir, "artist-photos/s3/index.json").writeText("""{"photos": {}}""")
        val values = mutableListOf<Set<String>>()
        val watching = launch { store.photos.collect { values += it.keys } }
        advanceUntilIdle()

        store.copy(cloud)
        advanceUntilIdle()
        watching.cancel()

        assertEquals(listOf(emptySet(), setOf("Ravi")), values)
    }

    @Test
    fun `the photos of one storage take at most 50 MB`() = runTest {
        val large = ByteArray(DefaultArtistPhotos.MAX_PHOTO_BYTES)
        repeat(60) { cloud.put("Artists/a${it + 10}.jpg", large, sizeBytes = 1) }
        val store = store()

        store.copy(cloud)

        val photos = store.photos.first()
        assertEquals(50, photos.size)
        assertEquals(50L * 1024 * 1024, photos.values.sumOf { bytesOf(it).size.toLong() })
    }

    @Test
    fun `two files for one artist give one photo, and only that one is read`() = runTest {
        cloud.put("Artists/Ravi.JPG", byteArrayOf(1))
        cloud.put("Artists/Ravi.jpg", byteArrayOf(2, 2))
        val store = store()

        store.copy(cloud)

        assertArrayEquals(byteArrayOf(2, 2), bytesOf(store.photos.first().getValue("Ravi")))
        assertEquals(listOf("Artists/Ravi.jpg"), cloud.opened.map { it.first })
    }

    @Test
    fun `a new start reads the copies from the phone, of every storage`() = runTest {
        cloud.put("Artists/Ravi.jpg", byteArrayOf(1))
        val other = FakeStorageSource(id = "other").apply { put("Artists/Ali.jpg", byteArrayOf(2)) }
        store().apply {
            copy(cloud)
            copy(other)
        }

        assertEquals(setOf("Ravi", "Ali"), store().photos.first().keys)
    }
}
