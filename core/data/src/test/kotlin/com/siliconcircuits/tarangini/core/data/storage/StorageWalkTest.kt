/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.storage

import com.siliconcircuits.tarangini.core.domain.storage.ByteRange
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import com.siliconcircuits.tarangini.core.domain.storage.StorageEntry
import com.siliconcircuits.tarangini.core.domain.storage.StorageFile
import com.siliconcircuits.tarangini.core.domain.storage.StorageSource
import com.siliconcircuits.tarangini.core.testing.storage.FakeStorageSource
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StorageWalkTest {
    private val source = FakeStorageSource(id = "s3")

    @Test
    fun `only mp3, aac, m4a and flac files are kept, with their type, size and change time`() = runTest {
        source.put("a.MP3", sizeBytes = 7, modifiedMs = 9)
        source.put("b.aac")
        source.put("c.m4a")
        source.put("d.flac")
        source.put("e.opus")
        source.put("notes")

        val files = StorageWalk(source).files().files

        assertEquals(listOf("audio/mpeg", "audio/aac", "audio/mp4", "audio/flac"), files.map { it.mimeType })
        assertEquals(7L, files.first().sizeBytes)
        assertEquals(9L, files.first().dateModified)
        assertEquals(StorageAddress("s3", "a.MP3").uri, files.first().id)
        assertEquals("storage.s3", files.first().folderPath)
    }

    @Test
    fun `the folders on the way make the folder of a file`() = runTest {
        source.put("x/y/z.mp3")

        assertEquals("storage.s3/x/y", StorageWalk(source).files().files.single().folderPath)
    }

    @Test
    fun `folders deeper than the limit are not walked`() = runTest {
        val deep = (1..StorageWalk.MAX_DEPTH).joinToString("/") { "f$it" }
        source.put("$deep/in.mp3")
        source.put("$deep/g/out.mp3")

        assertEquals(listOf("in.mp3"), StorageWalk(source).files().files.map { it.fileName })
    }

    @Test
    fun `a name with a slash or a control character cannot split a folder, and a long one is cut`() = runTest {
        val odd = OneFolderSource(listOf(StorageEntry("p1", "a/b\u0007c.mp3", isFolder = false)))
        val long = OneFolderSource(listOf(StorageEntry("p2", "n".repeat(400) + ".mp3", isFolder = false)))

        assertEquals("a_b_c.mp3", StorageWalk(odd).files().files.single().fileName)
        assertEquals(StorageWalk.MAX_NAME, StorageWalk(long).files().files.single().fileName.length)
    }

    @Test
    fun `a file whose path cannot be an address is left out`() = runTest {
        val tooLong = OneFolderSource(listOf(StorageEntry("p".repeat(2_000), "a.mp3", isFolder = false)))

        assertEquals(emptyList<String>(), StorageWalk(tooLong).files().files.map { it.fileName })
    }

    @Test
    fun `a folder that comes back under its own path is walked once`() = runTest {
        val loop = object : StorageSource {
            override val id = "loop"
            override val name = "Loop"
            var lists = 0

            override suspend fun list(folder: String): List<StorageEntry> {
                lists++
                return listOf(
                    StorageEntry("", "self", isFolder = true),
                    StorageEntry("a.mp3", "a.mp3", isFolder = false),
                )
            }

            override fun open(path: String, range: ByteRange): StorageFile = error("not used")
        }

        assertEquals(1, StorageWalk(loop).files().files.size)
        assertEquals(1, loop.lists)
    }

    @Test
    fun `a walk is complete only when no count limit stopped it`() = runTest {
        val small = FakeStorageSource(id = "s3").apply { put("a.mp3") }
        val crowded = object : StorageSource by small {
            override suspend fun list(folder: String): List<StorageEntry> =
                List(StorageWalk.MAX_ENTRIES + 1) { StorageEntry("n$it.mp3", "n$it.mp3", isFolder = false) }
        }

        assertTrue(StorageWalk(small).files().complete)
        val walked = StorageWalk(crowded).files()
        assertFalse(walked.complete)
        assertEquals(StorageWalk.MAX_FILES, walked.files.size)
    }

    @Test
    fun `a file listed twice is kept once`() = runTest {
        val twice = object : StorageSource by FakeStorageSource(id = "s3") {
            override suspend fun list(folder: String) = List(2) { StorageEntry("a.mp3", "a.mp3", isFolder = false) }
        }

        assertEquals(1, StorageWalk(twice).files().files.size)
    }

    private fun tree(target: FakeStorageSource) {
        target.put("a.mp3", sizeBytes = 1, modifiedMs = 10)
        target.put("Rock/b.flac", sizeBytes = 2, modifiedMs = 20)
        target.put("Rock/Live/c.m4a", sizeBytes = 3, modifiedMs = 30)
        target.put("Rock/notes.txt")
        target.put("Pop/d.aac", sizeBytes = 4, modifiedMs = 40)
    }

    @Test
    fun `a flat list and a walk of folders give the same files`() = runTest {
        val walking = FakeStorageSource(id = "s3").also(::tree)
        val flat = FakeStorageSource(id = "s3").also(::tree).apply { flat = true }

        val byWalk = StorageWalk(walking).files()
        val byList = StorageWalk(flat).files()

        assertEquals(byWalk.files.sortedBy { it.id }, byList.files.sortedBy { it.id })
        assertEquals(4, byList.files.size)
        assertTrue(byList.complete)
    }

    @Test
    fun `a flat list is one call and no list calls`() = runTest {
        val flat = FakeStorageSource(id = "s3").also(::tree).apply { flat = true }

        StorageWalk(flat).files()

        assertEquals(1, flat.listAllCalls)
        assertEquals(emptyList<String>(), flat.listed)
    }

    @Test
    fun `a source with no flat list is walked folder by folder`() = runTest {
        val walking = FakeStorageSource(id = "s3").also(::tree)

        StorageWalk(walking).files()

        assertEquals(1, walking.listAllCalls)
        assertTrue(walking.listed.isNotEmpty())
    }

    @Test
    fun `a flat list leaves out files deeper than the limit`() = runTest {
        val deep = (1..StorageWalk.MAX_DEPTH).joinToString("/") { "f$it" }
        val flat = FakeStorageSource(id = "s3").apply {
            flat = true
            put("$deep/in.mp3")
            put("$deep/g/out.mp3")
        }

        assertEquals(listOf("in.mp3"), StorageWalk(flat).files().files.map { it.fileName })
    }

    @Test
    fun `a flat list leaves out a name longer than the longest S3 key, before it is cut into folders`() = runTest {
        val long = "/".repeat(StorageWalk.MAX_PATH) + "a.mp3"
        val flat = object : StorageSource by FakeStorageSource(id = "s3") {
            override suspend fun listAll() = listOf(
                StorageEntry(long, long, isFolder = false),
                StorageEntry("b.mp3", "b.mp3", isFolder = false),
            )
        }

        assertEquals(listOf("b.mp3"), StorageWalk(flat).files().files.map { it.fileName })
    }

    @Test
    fun `a flat list over the file limit is not complete`() = runTest {
        val many = object : StorageSource by FakeStorageSource(id = "s3") {
            override suspend fun listAll() =
                List(StorageWalk.MAX_FILES + 1) { StorageEntry("n$it.mp3", "n$it.mp3", isFolder = false) }
        }

        val walked = StorageWalk(many).files()

        assertFalse(walked.complete)
        assertEquals(StorageWalk.MAX_FILES, walked.files.size)
    }

    @Test
    fun `folder names of a flat list cannot carry a control character`() = runTest {
        val odd = object : StorageSource by FakeStorageSource(id = "s3") {
            override suspend fun listAll() = listOf(StorageEntry("p1", "a\u0007b/c.mp3", isFolder = false))
        }

        assertEquals("storage.s3/a_b", StorageWalk(odd).files().files.single().folderPath)
    }

    @Test
    fun `the top folder of a source gives its id back, any other folder does not`() {
        assertEquals("s3", StorageWalk.sourceIdOfTop(StorageWalk.topFolderOf("s3")))
        assertNull(StorageWalk.sourceIdOfTop("external_primary"))
        assertNull(StorageWalk.sourceIdOfTop("storage.Bad Id"))
    }

    /** A source whose top folder holds [entries] and nothing else. */
    private class OneFolderSource(private val entries: List<StorageEntry>) : StorageSource {
        override val id = "one"
        override val name = "One"

        override suspend fun list(folder: String) = if (folder.isEmpty()) entries else emptyList()

        override fun open(path: String, range: ByteRange): StorageFile = error("not used")
    }
}
