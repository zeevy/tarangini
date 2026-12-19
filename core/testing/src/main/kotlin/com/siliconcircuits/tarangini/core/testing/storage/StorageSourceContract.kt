/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.testing.storage

import com.siliconcircuits.tarangini.core.domain.storage.ByteRange
import com.siliconcircuits.tarangini.core.domain.storage.StorageEntry
import com.siliconcircuits.tarangini.core.domain.storage.StorageSource
import java.io.FileNotFoundException
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * The rules every [StorageSource] must keep, as tests. A test class of a source extends it and says
 * how to fill a storage. The tests use only the paths the source itself lists, because a path is
 * private to its source. The test names are plain names, as this is main code of the module.
 */
abstract class StorageSourceContract {
    /**
     * A source whose storage holds [files]: each a path from the top, with `/` between the folder
     * names, and the bytes of the file.
     */
    protected abstract fun sourceWith(files: Map<String, ByteArray>): StorageSource

    /** Removes the file [name] (a key of the map given to [sourceWith]) from the storage. */
    protected abstract fun removeFile(name: String)

    /** Makes the storage of the last source unreadable, as with no network or a folder that is gone. */
    protected abstract fun makeUnreadable()

    private val bytes = ByteArray(SIZE) { it.toByte() }

    @Test
    fun folderListsFoldersFirstThenFilesByName() = runTest {
        val source = sourceWith(
            mapOf("b.mp3" to bytes, "a.mp3" to bytes, "zeta/x.mp3" to bytes, "alpha/y.mp3" to bytes),
        )

        val top = source.list()

        assertEquals(listOf("alpha", "zeta", "a.mp3", "b.mp3"), top.map { it.name })
        assertEquals(listOf(true, true, false, false), top.map { it.isFolder })
        assertEquals(SIZE.toLong(), top.last().sizeBytes)
    }

    @Test
    fun rangeIsReadFromItsOffsetWithTheWholeSize() = runTest {
        val source = sourceWith(mapOf("Rock/a.mp3" to bytes))
        val file = fileIn(source, "Rock")

        source.open(file.path, ByteRange(OFFSET, LENGTH)).use { opened ->
            assertArrayEquals(bytes.copyOfRange(OFFSET.toInt(), (OFFSET + LENGTH).toInt()), opened.readBytes())
            assertEquals(SIZE.toLong(), opened.totalBytes)
        }
        source.open(file.path, ByteRange(SIZE - LENGTH)).use { opened ->
            assertArrayEquals(bytes.copyOfRange((SIZE - LENGTH).toInt(), SIZE), opened.readBytes())
        }
    }

    @Test
    fun goneFileIsNotFound() = runTest {
        val source = sourceWith(mapOf("a.mp3" to bytes, "b.mp3" to bytes))
        val file = source.list().first { it.name == "a.mp3" }

        removeFile("a.mp3")

        try {
            source.open(file.path).close()
            fail("A gone file was opened")
        } catch (_: FileNotFoundException) {
            // As the contract says.
        }
    }

    @Test
    fun unreadableStorageFailsAndNeverGivesAnEmptyList() = runTest {
        val source = sourceWith(mapOf("a.mp3" to bytes, "Rock/b.mp3" to bytes))
        val file = source.list().first { it.name == "a.mp3" }

        makeUnreadable()

        assertFails("list") { source.list() }
        assertFails("open") { source.open(file.path).close() }
    }

    @Test
    fun parentOfAListedFileListsIt() = runTest {
        val source = sourceWith(mapOf("Rock/Live/a.mp3" to bytes, "b.mp3" to bytes))
        val deep = fileIn(source, "Rock", "Live")
        val top = source.list().first { it.name == "b.mp3" }

        listOf(deep, top).forEach { file ->
            val parent = source.parentOf(file.path)
            assertTrue("${file.name} is not in its parent", source.list(parent).any { it.path == file.path })
        }
    }

    /** The first file in the folder reached by the folder [names] from the top. */
    private suspend fun fileIn(source: StorageSource, vararg names: String): StorageEntry {
        var folder = ""
        names.forEach { name -> folder = source.list(folder).first { it.isFolder && it.name == name }.path }
        return source.list(folder).first { !it.isFolder }
    }

    private suspend fun assertFails(what: String, call: suspend () -> Unit) {
        try {
            call()
            fail("$what did not fail")
        } catch (_: IOException) {
            // A failure, not an empty answer: the library keeps its songs.
        }
    }

    private companion object {
        const val SIZE = 100
        const val OFFSET = 10L
        const val LENGTH = 5L
    }
}
