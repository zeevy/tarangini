/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.storage

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.siliconcircuits.tarangini.core.data.local.entity.SongSource
import com.siliconcircuits.tarangini.core.data.local.testDatabase
import com.siliconcircuits.tarangini.core.data.repository.DefaultSongLookup
import com.siliconcircuits.tarangini.core.data.scan.AudioFile
import com.siliconcircuits.tarangini.core.data.scan.ScanStore
import com.siliconcircuits.tarangini.core.data.scan.SongWriter
import com.siliconcircuits.tarangini.core.domain.library.ScanSummary
import com.siliconcircuits.tarangini.core.domain.storage.ByteRange
import com.siliconcircuits.tarangini.core.domain.storage.FileTags
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import com.siliconcircuits.tarangini.core.domain.storage.StorageEntry
import com.siliconcircuits.tarangini.core.domain.storage.StorageFile
import com.siliconcircuits.tarangini.core.domain.storage.StorageSource
import com.siliconcircuits.tarangini.core.testing.library.FakeStorageTagReader
import com.siliconcircuits.tarangini.core.testing.storage.FakeStorageSource
import com.siliconcircuits.tarangini.core.testing.storage.storageSourcesOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class StorageScanTest {
    private val database = testDatabase()
    private val library = database.libraryDao()
    private val writer = SongWriter(ScanStore(library, database.genreDao(), database.songArtistDao()))
    private val cloud = FakeStorageSource(id = "s3", name = "My bucket")
    private val tags = FakeStorageTagReader()
    private var now = 50_000_000_000L

    @get:Rule
    val folder = TemporaryFolder()
    private var state: CloudScanState? = null
    private var photos: DefaultArtistPhotos? = null

    @After
    fun closeDatabase() = database.close()

    /** One state for the whole test, so a scan sees what the one before it saved. */
    private fun TestScope.state() = state ?: CloudScanState(
        PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.newFile("cloud.preferences_pb") },
    ).also { state = it }

    private fun TestScope.photos() = photos ?: DefaultArtistPhotos(
        RuntimeEnvironment.getApplication(),
        this,
        StandardTestDispatcher(testScheduler),
    ).also { photos = it }

    private suspend fun TestScope.scan(
        vararg sources: StorageSource = arrayOf(cloud),
        expiredBefore: Long = 0L,
        force: Boolean = true,
    ) = StorageScan(storageSourcesOf(*sources), tags, writer, state(), photos(), StandardTestDispatcher(testScheduler))
        .let { scan ->
            val summary = scan.scan(now, expiredBefore, force) { _, _ -> }
            scan.copyArtistPhotos().join()
            summary
        }

    private suspend fun titles() = library.songsByTitle(limit = 100, offset = 0).map { it.song.title }

    private fun address(path: String) = StorageAddress("s3", path)

    @Test
    fun `new audio files join the library with their tags, under a top folder of the source`() = runTest {
        cloud.put("music/Rock/a.mp3", sizeBytes = 10, modifiedMs = 5)
        cloud.put("music/b.m4a")
        cloud.put("music/cover.jpg")
        tags.tags[address("music/Rock/a.mp3")] = FileTags(title = "Song A", artist = "Band", durationMs = 180_000)

        val summary = scan()

        assertEquals(2, summary.added)
        assertEquals(listOf("b", "Song A"), titles())
        val song = library.songsByTitle(limit = 100, offset = 0).first { it.song.title == "Song A" }
        assertEquals(SongSource.STORAGE, song.song.source)
        assertEquals(address("music/Rock/a.mp3").uri, song.song.sourceId)
        assertEquals("Band", song.artistName)
        assertEquals(180_000L, song.song.durationMs)
        assertEquals(listOf("storage.s3"), database.folderDao().childFolders(null).map { it.path })
    }

    @Test
    fun `progress moves after each file is read, not only after each part`() = runTest {
        listOf("a", "b", "c").forEach { cloud.put("music/$it.mp3") }
        val seen = mutableListOf<Pair<Int, Int>>()
        val scan =
            StorageScan(storageSourcesOf(cloud), tags, writer, state(), photos(), StandardTestDispatcher(testScheduler))

        scan.scan(now, expiredBefore = 0L, force = true) { done, total -> seen += done to total }
        scan.copyArtistPhotos().join()

        // One report for each of the three files, all of the same total, then the end of the part.
        assertEquals(listOf(1 to 3, 2 to 3, 3 to 3), seen.distinct().filter { it.first in 1..3 })
        assertEquals(true, seen.size >= 3)
    }

    @Test
    fun `a song of a storage source is found by its address, which is its media address`() = runTest {
        cloud.put("a.mp3")
        scan()

        val found = DefaultSongLookup(library, database.songAddressDao()).byMediaUri(listOf(address("a.mp3").uri))

        assertEquals(address("a.mp3").uri, found.values.single().mediaUri)
    }

    @Test
    fun `a scan with no change reads no tags and writes nothing`() = runTest {
        cloud.put("a.mp3", modifiedMs = 1)
        scan()
        tags.read.clear()

        val summary = scan()

        assertEquals(ScanSummary(added = 0, updated = 0, removed = 0, unchanged = 1), summary)
        assertTrue(tags.read.isEmpty())
    }

    @Test
    fun `a changed file has its tags read again`() = runTest {
        cloud.put("a.mp3", modifiedMs = 1)
        scan()
        cloud.put("a.mp3", modifiedMs = 2)
        tags.tags[address("a.mp3")] = FileTags(title = "New title")

        val summary = scan()

        assertEquals(1, summary.updated)
        assertEquals(listOf("New title"), titles())
    }

    @Test
    fun `a source that cannot be listed keeps all its songs`() = runTest {
        cloud.put("a.mp3")
        cloud.put("b.mp3")
        scan()
        cloud.failing = true

        val summary = scan()

        assertEquals(0, summary.removed)
        assertEquals(listOf("a", "b"), titles())
    }

    @Test
    fun `a file that is gone leaves the lists, and is removed after the keep time`() = runTest {
        cloud.put("a.mp3")
        cloud.put("b.mp3")
        scan()
        cloud.remove("b.mp3")

        assertEquals(1, scan().removed)
        assertEquals(listOf("a"), titles())
        assertNotNull(library.songKeys(SongSource.STORAGE).single { it.fileName == "b.mp3" }.missingSince)

        scan(expiredBefore = now + 1)
        assertNull(library.songKeys(SongSource.STORAGE).firstOrNull { it.fileName == "b.mp3" })
    }

    @Test
    fun `the songs of a source that is no longer there leave the lists, but are never removed for good`() = runTest {
        cloud.put("a.mp3")
        scan()

        val summary = scan(*emptyArray())
        scan(*emptyArray(), expiredBefore = now + 1)

        assertEquals(1, summary.removed)
        assertEquals(emptyList<String>(), titles())
        assertEquals(1, library.songKeys(SongSource.STORAGE).size)
        assertEquals(listOf("a"), scan().let { titles() })
    }

    @Test
    fun `a changed file whose tags could not be read keeps the tags it had`() = runTest {
        cloud.put("a.mp3", modifiedMs = 1)
        tags.tags[address("a.mp3")] = FileTags(title = "Song A")
        scan()
        cloud.put("a.mp3", modifiedMs = 2)
        tags.failing = true

        scan()

        assertEquals(listOf("Song A"), titles())
    }

    @Test
    fun `a walk that stopped at a limit marks no song as gone`() = runTest {
        cloud.put("b.mp3")
        scan()
        val crowded = object : StorageSource by cloud {
            override suspend fun list(folder: String): List<StorageEntry> =
                List(StorageWalk.MAX_ENTRIES) { StorageEntry("n$it.txt", "n$it.txt", isFolder = false) } +
                    StorageEntry("b.mp3", "b.mp3", isFolder = false)
        }

        val summary = scan(crowded, expiredBefore = now + 1)

        assertEquals(0, summary.removed)
        assertEquals(listOf("b"), titles())
    }

    @Test
    fun `a file whose tags could not be read is read again by the next scan`() = runTest {
        cloud.put("a.mp3", modifiedMs = 1)
        tags.failing = true
        scan()
        tags.failing = false
        tags.tags[address("a.mp3")] = FileTags(title = "Song A")

        val summary = scan()

        assertEquals(1, summary.updated)
        assertEquals(listOf("Song A"), titles())
        assertEquals(ScanSummary(added = 0, updated = 0, removed = 0, unchanged = 1), scan())
    }

    @Test
    fun `a file whose tags cannot be read is given up after three tries and is then not counted`() = runTest {
        cloud.put("a.mp3", modifiedMs = 1)
        tags.failing = true

        assertEquals(1, scan().added)
        assertEquals(0, scan().updated)
        assertEquals(0, scan().updated)
        assertEquals(3, tags.read.size)
        tags.read.clear()

        val summary = scan(force = false)

        assertEquals(ScanSummary(added = 0, updated = 0, removed = 0, unchanged = 1), summary)
        assertTrue(tags.read.isEmpty())
        assertEquals(listOf("a"), titles())
    }

    @Test
    fun `a forced scan reads a given up file again from the first try, a normal scan does not`() = runTest {
        cloud.put("a.mp3", modifiedMs = 1)
        tags.failing = true
        repeat(3) { scan() }
        tags.failing = false
        tags.tags[address("a.mp3")] = FileTags(title = "Song A")

        assertEquals(0, scan(force = false).updated)
        assertEquals(listOf("a"), titles())

        assertEquals(1, scan(force = true).updated)
        assertEquals(listOf("Song A"), titles())
    }

    @Test
    fun `a forced scan that fails again gives the file three more tries before it gives up`() = runTest {
        cloud.put("a.mp3", modifiedMs = 1)
        tags.failing = true
        repeat(3) { scan() }
        tags.read.clear()

        repeat(2) { scan(force = true) }
        assertEquals(2, tags.read.size)
        scan(force = true)
        assertEquals(3, tags.read.size)

        scan(force = false)
        assertEquals(3, tags.read.size)
    }

    @Test
    fun `a given up file with a new change time is read again from the first try`() = runTest {
        cloud.put("a.mp3", modifiedMs = 1)
        tags.failing = true
        repeat(3) { scan() }
        cloud.put("a.mp3", modifiedMs = 2)
        tags.tags[address("a.mp3")] = FileTags(title = "Song A")
        tags.failing = false

        val summary = scan()

        assertEquals(1, summary.updated)
        assertEquals(listOf("Song A"), titles())
        assertEquals(ScanSummary(added = 0, updated = 0, removed = 0, unchanged = 1), scan())
    }

    @Test
    fun `a file that fails again after a new change time gets three more tries`() = runTest {
        cloud.put("a.mp3", modifiedMs = 1)
        tags.failing = true
        repeat(3) { scan() }
        cloud.put("a.mp3", modifiedMs = 2)
        tags.read.clear()

        // Three forced scans use the three tries; a scan that is not forced then leaves the file alone.
        repeat(3) { scan() }
        repeat(2) { scan(force = false) }

        assertEquals(3, tags.read.size)
    }

    @Test
    fun `a stored file whose size and time change and whose tags fail is given up too`() = runTest {
        cloud.put("a.mp3", modifiedMs = 1, sizeBytes = 100)
        tags.tags[address("a.mp3")] = FileTags(title = "Song A")
        scan()
        cloud.put("a.mp3", modifiedMs = 2, sizeBytes = 200)
        tags.failing = true
        tags.read.clear()

        repeat(3) { scan() }
        repeat(2) { scan(force = false) }

        assertEquals(3, tags.read.size)
        assertEquals(listOf("Song A"), titles())
    }

    @Test
    fun `a negative change time from a source is read as zero, not as a marker`() = runTest {
        cloud.put("a.mp3", modifiedMs = -2)
        tags.tags[address("a.mp3")] = FileTags(title = "Song A")

        scan()

        assertEquals(listOf("Song A"), titles())
        assertEquals(ScanSummary(added = 0, updated = 0, removed = 0, unchanged = 1), scan())
    }

    @Test
    fun `the one clean-up at the end still removes an album that no song uses, over several parts`() = runTest {
        repeat(450) { cloud.put("f$it.mp3", modifiedMs = 1) }
        repeat(450) { tags.tags[address("f$it.mp3")] = FileTags(title = "T$it", album = "Old") }
        scan()
        repeat(450) { cloud.put("f$it.mp3", modifiedMs = 2) }
        repeat(450) { tags.tags[address("f$it.mp3")] = FileTags(title = "T$it", album = "New") }

        val summary = scan()

        assertEquals(450, summary.updated)
        assertEquals(listOf("New"), library.albums(limit = 10, offset = 0).map { it.album.title })
    }

    @Test
    fun `the phone source and a source with a bad id are not scanned here`() = runTest {
        val phone = FakeStorageSource(id = "local").apply { put("a.mp3") }
        val bad = FakeStorageSource(id = "Bad Id").apply { put("b.mp3") }

        assertEquals(0, scan(phone, bad).added)
        assertTrue(phone.listed.isEmpty())
        assertTrue(bad.listed.isEmpty())
    }

    @Test
    fun `a changed connection folder moves the songs to the new folders with no tag read`() = runTest {
        var top = "Music/"
        val bucket = object : StorageSource by cloud {
            override suspend fun listAll() = listOf("Music/Rock/a.mp3", "Music/b.mp3").map {
                StorageEntry(it, it.removePrefix(top), isFolder = false, sizeBytes = 10, modifiedMs = 1)
            }
        }
        scan(bucket)
        val song = library.songKeys(SongSource.STORAGE).first { it.fileName == "a.mp3" }
        database.favouriteDao().addKnownSong(song.id, addedAt = 1)
        tags.read.clear()

        top = ""
        // Not forced and due: the fingerprint must see the new folders and not skip the source.
        now += CloudScanState.DUE_AFTER_MS
        val summary = scan(bucket, force = false)

        val paths = library.songKeys(SongSource.STORAGE).associate { it.fileName to it.folderPath }
        assertEquals(mapOf("a.mp3" to "storage.s3/Music/Rock", "b.mp3" to "storage.s3/Music"), paths)
        assertEquals(2, summary.updated)
        assertTrue(tags.read.isEmpty())
        assertTrue(song.id in database.favouriteDao().favouriteSongIds().first())
    }

    @Test
    fun `a complete listing that did not change writes nothing and reads no tags`() = runTest {
        cloud.put("a.mp3", modifiedMs = 1, sizeBytes = 10)
        cloud.put("b/c.mp3", modifiedMs = 2, sizeBytes = 20)
        scan()
        tags.read.clear()
        val before = library.songsByTitle(limit = 100, offset = 0).map { it.song }
        now += CloudScanState.DUE_AFTER_MS

        val summary = scan(force = false)

        assertEquals(ScanSummary(added = 0, updated = 0, removed = 0, unchanged = 2), summary)
        assertTrue(tags.read.isEmpty())
        assertEquals(before, library.songsByTitle(limit = 100, offset = 0).map { it.song })
    }

    @Test
    fun `a changed listing is scanned, and its new fingerprint is saved`() = runTest {
        cloud.put("a.mp3", modifiedMs = 1)
        scan()
        cloud.put("a.mp3", modifiedMs = 2)
        tags.read.clear()

        assertEquals(1, scan().updated)
        assertEquals(1, tags.read.size)
        tags.read.clear()
        assertEquals(0, scan().updated)
        assertTrue(tags.read.isEmpty())
    }

    @Test
    fun `a file given up for its tags does not make the listing differ`() = runTest {
        cloud.put("a.mp3", modifiedMs = 1)
        tags.failing = true
        repeat(3) { scan() }
        tags.read.clear()

        scan(force = false)

        assertTrue(tags.read.isEmpty())
        assertEquals(ListingFingerprint.of(listOf(file("a", 1))), state().print("s3"))
    }

    @Test
    fun `a listing that is not complete does not save a fingerprint`() = runTest {
        repeat(StorageWalk.MAX_FILES + 1) { cloud.put("f$it.mp3") }
        tags.failing = true

        scan()

        assertNull(state().print("s3"))
    }

    @Test
    fun `a source scanned less than 6 hours ago is not listed unless the scan is forced`() = runTest {
        cloud.put("a.mp3")
        scan(force = false)
        val first = cloud.listed.size
        assertTrue(first > 0)

        now += CloudScanState.DUE_AFTER_MS - 1
        scan(force = false)
        assertEquals(first, cloud.listed.size)

        scan(force = true)
        assertTrue(cloud.listed.size > first)
    }

    @Test
    fun `an empty listing saves no scan time, so a source that was locked is listed at the next start`() = runTest {
        cloud.put("a.mp3")
        scan()
        cloud.remove("a.mp3")
        now += CloudScanState.DUE_AFTER_MS
        scan(force = false)
        val first = cloud.listed.size
        cloud.put("a.mp3")

        scan(force = false)

        assertTrue(cloud.listed.size > first)
        assertEquals(listOf("a"), titles())
    }

    @Test
    fun `a scan whose tags failed saves no scan time, so the next start tries again`() = runTest {
        cloud.put("a.mp3", modifiedMs = 1)
        tags.failing = true
        scan(force = false)
        tags.failing = false
        tags.tags[address("a.mp3")] = FileTags(title = "Song A")

        scan(force = false)

        assertEquals(listOf("Song A"), titles())
    }

    @Test
    fun `a source scanned 6 hours ago is listed again`() = runTest {
        cloud.put("a.mp3")
        scan(force = false)
        val first = cloud.listed.size

        now += CloudScanState.DUE_AFTER_MS
        scan(force = false)

        assertTrue(cloud.listed.size > first)
    }

    @Test
    fun `a photo that cannot be read does not fail the scan, and the next start tries again while fresh`() = runTest {
        cloud.put("a.mp3")
        cloud.put("Artists/Ravi.jpg", byteArrayOf(1))
        val broken = object : StorageSource by cloud {
            override fun open(path: String, range: ByteRange): StorageFile = error("broken")
        }
        assertEquals(1, scan(broken, force = false).added)
        assertTrue(photos().photos.first().isEmpty())
        val songLists = cloud.listAllCalls

        scan(force = false)

        assertEquals(songLists, cloud.listAllCalls)
        assertEquals(setOf("Ravi"), photos().photos.first().keys)
    }

    @Test
    fun `a fresh source with all its photos is not listed again`() = runTest {
        cloud.put("a.mp3")
        cloud.put("Artists/Ravi.jpg", byteArrayOf(1))
        scan(force = false)
        val first = cloud.listed.size

        scan(force = false)

        assertEquals(first, cloud.listed.size)
    }

    private fun file(name: String, time: Long) = AudioFile(
        id = address("$name.mp3").uri,
        fileName = "$name.mp3",
        folderPath = "storage.s3",
        mimeType = "audio/mpeg",
        title = null,
        artist = null,
        albumArtist = null,
        album = null,
        durationMs = null,
        sizeBytes = 0,
        trackNumber = null,
        discNumber = null,
        year = null,
        dateAdded = time,
        dateModified = time,
    )
}
