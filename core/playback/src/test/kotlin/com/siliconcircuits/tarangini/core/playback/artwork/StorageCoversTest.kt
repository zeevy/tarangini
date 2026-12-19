/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.artwork

import com.siliconcircuits.tarangini.core.domain.storage.ByteRange
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import com.siliconcircuits.tarangini.core.domain.storage.StorageEntry
import com.siliconcircuits.tarangini.core.domain.storage.StorageFile
import com.siliconcircuits.tarangini.core.domain.storage.StorageSource
import com.siliconcircuits.tarangini.core.testing.storage.FakeStorageSource
import com.siliconcircuits.tarangini.core.testing.storage.storageSourcesOf
import java.io.File
import java.io.FileNotFoundException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StorageCoversTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val cloud = FakeStorageSource(id = "s3")
    private var online = true
    private val picture = "COVER-PICTURE".toByteArray()
    private val inside = "INSIDE-PICTURE".toByteArray()

    // The scaler is not under test here: it keeps the bytes as they are.
    private val identity = PictureScaler { it }

    private fun covers(
        cache: CoverCache = CoverCache(File(temp.root, "covers"), maxBytes = 1_000_000, missingMs = 1_000_000),
    ) = StorageCovers(storageSourcesOf(cloud), cache, { online }, identity, Dispatchers.Unconfined)

    private fun song(path: String) = StorageAddress("s3", path)

    private fun File.text() = readBytes().toString(Charsets.UTF_8)

    @Test
    fun `the cover file of the folder of a song is its cover`() = runTest {
        cloud.put("Music/Album/01.mp3", ByteArray(10))
        cloud.put("Music/Album/cover.jpg", picture)

        val cover = covers().coverOf(song("Music/Album/01.mp3"))

        assertArrayEquals(picture, cover?.readBytes())
        assertEquals(listOf("Music/Album"), cloud.listed)
        assertEquals(listOf("Music/Album/cover.jpg"), cloud.opened.map { it.first })
    }

    @Test
    fun `a source whose paths are ids names the folder of a song itself`() = runTest {
        // Paths such as those of a drive that names each file by an id: no slash tells the folder.
        val byIds = object : StorageSource {
            override val id = "drive"
            override val name = "Drive"

            override suspend fun list(folder: String): List<StorageEntry> = if (folder == "id-album") {
                listOf(StorageEntry("id-song", "01.mp3", false), StorageEntry("id-cover", "cover.jpg", false))
            } else {
                emptyList()
            }

            override fun open(path: String, range: ByteRange): StorageFile = if (path ==
                "id-cover"
            ) {
                StorageFile(picture.inputStream(), picture.size.toLong())
            } else {
                throw FileNotFoundException()
            }

            override fun parentOf(path: String): String = if (path == "id-song") "id-album" else ""
        }
        val covers = StorageCovers(
            storageSourcesOf(byIds),
            CoverCache(File(temp.root, "covers"), maxBytes = 1_000_000, missingMs = 1_000_000),
            { online },
            identity,
            Dispatchers.Unconfined,
        )

        assertArrayEquals(picture, covers.coverOf(StorageAddress("drive", "id-song"))?.readBytes())
    }

    @Test
    fun `the names Cover jpg, folder jpg and front jpg are found in any case`() = runTest {
        listOf("Cover.jpg", "FOLDER.JPG", "front.jpg", "cover.jpg").forEachIndexed { index, name ->
            cloud.put("A$index/song.mp3", ByteArray(10))
            cloud.put("A$index/$name", picture)

            val cover = covers().coverOf(song("A$index/song.mp3"))

            assertArrayEquals(name, picture, cover?.readBytes())
        }
    }

    @Test
    fun `a file with another name is not a cover`() = runTest {
        cloud.put("A/song.mp3", ByteArray(10))
        cloud.put("A/photo.jpg", picture)
        cloud.put("A/cover.jpg.bak", picture)

        assertNull(covers().coverOf(song("A/song.mp3")))
        assertTrue(cloud.opened.none { it.first.contains("cover") || it.first.contains("photo") })
    }

    @Test
    fun `all songs of a folder share one read of the cover`() = runTest {
        cloud.put("A/1.mp3", ByteArray(10))
        cloud.put("A/2.mp3", ByteArray(10))
        cloud.put("A/3.mp3", ByteArray(10))
        cloud.put("A/cover.jpg", picture)
        val covers = covers()

        val files = listOf("A/1.mp3", "A/2.mp3", "A/3.mp3").map { covers.coverOf(song(it)) }

        assertTrue(files.all { it != null && it.text() == "COVER-PICTURE" })
        assertEquals(listOf("A"), cloud.listed)
        assertEquals(1, cloud.opened.size)
    }

    @Test
    fun `a saved cover makes no second read, also for a new object`() = runTest {
        cloud.put("A/1.mp3", ByteArray(10))
        cloud.put("A/cover.jpg", picture)
        val cache = CoverCache(File(temp.root, "covers"), 1_000_000, 1_000_000)
        covers(cache).coverOf(song("A/1.mp3"))
        cloud.listed.clear()
        cloud.opened.clear()

        // A new object, as after the app starts again: the files of the cache are all it needs.
        val again = covers(cache).coverOf(song("A/1.mp3"))

        assertNotNull(again)
        assertEquals(emptyList<String>(), cloud.listed)
        assertEquals(emptyList<Pair<String, *>>(), cloud.opened)
    }

    @Test
    fun `a song with no cover file gets the picture inside an MP3 file, from the start of the file only`() = runTest {
        cloud.put("A/song.mp3", PictureFiles.mp3(3 to inside))

        val cover = covers().coverOf(song("A/song.mp3"))

        assertArrayEquals(inside, cover?.readBytes())
        // The readers of other formats try the file first; the picture itself comes with the tag at the start.
        assertTrue("${cloud.opened}", cloud.opened.all { it.first == "A/song.mp3" } && cloud.opened.size <= 4)
    }

    @Test
    fun `the front cover of an MP3 file wins over another picture`() = runTest {
        cloud.put("A/song.mp3", PictureFiles.mp3(4 to "BACK".toByteArray(), 3 to inside))

        assertArrayEquals(inside, covers().coverOf(song("A/song.mp3"))?.readBytes())
    }

    @Test
    fun `the covr picture of an M4A file is read, also when its tags are at the end of the file`() = runTest {
        cloud.put("A/song.m4a", PictureFiles.m4a(inside))

        val cover = covers().coverOf(song("A/song.m4a"))

        assertArrayEquals("${cloud.opened}", inside, cover?.readBytes())
        assertTrue("A jump to the end was expected: ${cloud.opened}", cloud.opened.any { it.second.offset > 0 })
    }

    @Test
    fun `the PICTURE block of a FLAC file is read`() = runTest {
        cloud.put("A/song.flac", PictureFiles.flac(inside))

        val cover = covers().coverOf(song("A/song.flac"))

        assertArrayEquals(inside, cover?.readBytes())
    }

    @Test
    fun `the cover file wins over the picture inside the song`() = runTest {
        cloud.put("A/song.mp3", PictureFiles.mp3(3 to inside))
        cloud.put("A/cover.jpg", picture)

        assertArrayEquals(picture, covers().coverOf(song("A/song.mp3"))?.readBytes())
        assertEquals(listOf("A/cover.jpg"), cloud.opened.map { it.first })
    }

    @Test
    fun `a song with no picture at all has no cover, and the storage is not asked again`() = runTest {
        cloud.put("A/song.mp3", resource("gapless/no-delay-header-1.mp3"))
        val covers = covers()

        assertNull(covers.coverOf(song("A/song.mp3")))
        val reads = cloud.listed.size + cloud.opened.size
        assertNull(covers.coverOf(song("A/song.mp3")))

        assertTrue(reads > 0)
        assertEquals(reads, cloud.listed.size + cloud.opened.size)
    }

    @Test
    fun `a file that is no audio file has no cover`() = runTest {
        cloud.put("A/notes.mp3", "not audio at all".toByteArray())

        assertNull(covers().coverOf(song("A/notes.mp3")))
    }

    @Test
    fun `a picture that the scaler cannot read is no cover`() = runTest {
        cloud.put("A/song.mp3", ByteArray(10))
        cloud.put("A/cover.jpg", picture)
        val broken = StorageCovers(
            storageSourcesOf(cloud),
            CoverCache(File(temp.root, "broken"), 1_000_000, 1_000_000),
            { true },
            { null },
            Dispatchers.Unconfined,
        )

        assertNull(broken.coverOf(song("A/song.mp3")))
    }

    @Test
    fun `a picture file larger than the limit is not read`() = runTest {
        cloud.put("A/song.mp3", ByteArray(10))
        cloud.put("A/cover.jpg", picture, sizeBytes = MAX_PICTURE_BYTES + 1L)

        assertNull(covers().coverOf(song("A/song.mp3")))
        assertTrue(cloud.opened.none { it.first.endsWith("cover.jpg") })
    }

    @Test
    fun `with no network nothing is read and nothing is saved`() = runTest {
        cloud.put("A/song.mp3", ByteArray(10))
        cloud.put("A/cover.jpg", picture)
        online = false
        val covers = covers()

        assertNull(covers.coverOf(song("A/song.mp3")))
        assertEquals(emptyList<String>(), cloud.listed)
        assertEquals(emptyList<Pair<String, *>>(), cloud.opened)

        online = true
        assertNotNull(covers.coverOf(song("A/song.mp3")))
    }

    @Test
    fun `a saved cover is still given with no network`() = runTest {
        cloud.put("A/song.mp3", ByteArray(10))
        cloud.put("A/cover.jpg", picture)
        val covers = covers()
        covers.coverOf(song("A/song.mp3"))
        online = false
        cloud.listed.clear()

        assertNotNull(covers.coverOf(song("A/song.mp3")))
        assertEquals(emptyList<String>(), cloud.listed)
    }

    @Test
    fun `a storage that fails gives no cover and is left alone for a while`() = runTest {
        cloud.put("A/song.mp3", ByteArray(10))
        cloud.put("A/cover.jpg", picture)
        cloud.failing = true
        val covers = covers()

        assertNull(covers.coverOf(song("A/song.mp3")))
        cloud.failing = false
        assertNull(covers.coverOf(song("A/song.mp3")))

        assertEquals(emptyList<String>(), cloud.listed)
    }

    @Test
    fun `a source that is not known has no cover`() = runTest {
        assertNull(covers().coverOf(StorageAddress("other", "A/song.mp3")))
    }

    @Test
    fun `the blocking ask gives the same cover`() {
        cloud.put("A/song.mp3", ByteArray(10))
        cloud.put("A/cover.jpg", picture)

        val cover = covers().coverBlocking(song("A/song.mp3"))

        assertEquals("COVER-PICTURE", cover?.text())
    }

    private fun resource(path: String) = PictureFiles.resource(path)
}
