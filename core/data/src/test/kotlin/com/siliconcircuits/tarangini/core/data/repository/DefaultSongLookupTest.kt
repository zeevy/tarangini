/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.repository

import com.siliconcircuits.tarangini.core.data.local.addSong
import com.siliconcircuits.tarangini.core.data.local.entity.SongSource
import com.siliconcircuits.tarangini.core.data.local.testDatabase
import com.siliconcircuits.tarangini.core.data.scan.localSourceIdOf
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import java.util.concurrent.Executors
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DefaultSongLookupTest {
    private val database = testDatabase()
    private val lookup = DefaultSongLookup(database.libraryDao(), database.songAddressDao())

    @After
    fun closeDatabase() = database.close()

    private suspend fun song(title: String, artist: String, fileId: Int) =
        database.addSong(title, artist, "Album", "$fileId", null, null, null, 180_000, 0)

    private fun uri(fileId: Int) = "content://media/external/audio/media/$fileId"

    @Test
    fun `songs are found by their addresses, and an address that is not known is left out`() = runTest {
        song("a", "Zed", fileId = 1)
        song("b", "Mia", fileId = 2)

        val found = lookup.byMediaUri(
            listOf(uri(2), uri(1), uri(1), uri(99), "content://media/internal/audio/media/1", "file:///a.mp3", ""),
        )

        assertEquals(setOf(uri(1), uri(2)), found.keys)
        assertEquals("a", found[uri(1)]?.title)
        assertEquals("Zed", found[uri(1)]?.artist)
        assertEquals("b", found[uri(2)]?.title)
    }

    @Test
    fun `only the address of a file on the shared storage names a file id`() {
        assertEquals("7", localSourceIdOf(uri(7)))
        assertEquals("007", localSourceIdOf("content://media/external/audio/media/007"))
        listOf(
            "content://media/internal/audio/media/7",
            "content://media/external/audio/media/7?x=1",
            "content://media/external/audio/media/7/albumart",
            "content://media/external/audio/media/",
            "content://media/external/audio/media/abc",
            "content://media/external/video/media/7",
            "file:///music/7",
            "7",
            "",
        ).forEach { assertNull(it, localSourceIdOf(it)) }
    }

    @Test
    fun `a list as long as a queue is read in parts`() = runTest {
        repeat(501) { song("song $it", "Artist", fileId = it + 1) }

        assertEquals(501, lookup.byMediaUri(List(1_200) { uri(it + 1) }).size)
    }

    @Test
    fun `the version of a cloud file is its size and the time it changed, until the file is gone`() = runTest {
        val address = StorageAddress("s3", "a.mp3").uri
        val id = database.addSong("a", sourceId = address, source = SongSource.STORAGE)
        val row = database.libraryDao().songsBySourceIds(SongSource.STORAGE, listOf(address)).single().song

        // The read blocks, so it is not allowed on the main thread.
        fun version(uri: String) = Executors.newSingleThreadExecutor().run {
            submit<String?> { lookup.fileVersion(uri) }.get().also { shutdown() }
        }

        val there = version(address)
        database.libraryDao().markMissing(listOf(id), at = 5)

        assertEquals("${row.sizeBytes}-${row.dateModified}", there)
        assertNull(version(address))
        assertNull(version(StorageAddress("s3", "not-there.mp3").uri))
        assertNull(version(uri(1)))
    }
}
