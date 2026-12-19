/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.debug

import com.siliconcircuits.tarangini.core.domain.storage.ByteRange
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DebugFolderSourceTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val bytes = ByteArray(SIZE) { it.toByte() }

    private fun source(): DebugFolderSource {
        File(folder.root, "Rock").mkdir()
        File(folder.root, "Rock/a.mp3").writeBytes(bytes)
        File(folder.root, "b.mp3").writeBytes(bytes)
        return DebugFolderSource(folder.root)
    }

    @Test
    fun `a folder lists its folders, then its files, with sizes`() = runTest {
        val top = source().list()

        assertEquals(listOf("Rock", "b.mp3"), top.map { it.path })
        assertEquals(listOf(true, false), top.map { it.isFolder })
        assertEquals(SIZE.toLong(), top.last().sizeBytes)
        assertEquals(listOf("Rock/a.mp3"), source().list("Rock").map { it.path })
    }

    @Test
    fun `a range is read from its offset, and the size of the whole file is told`() {
        source().open("Rock/a.mp3", ByteRange(OFFSET.toLong(), LENGTH.toLong())).use { file ->
            assertArrayEquals(bytes.copyOfRange(OFFSET, OFFSET + LENGTH), file.readBytes())
            assertEquals(SIZE.toLong(), file.totalBytes)
        }
    }

    @Test
    fun `a path out of the folder lists nothing and opens nothing`() = runTest {
        File(folder.root.parentFile, "outside.mp3").writeBytes(bytes)

        assertEquals(emptyList<String>(), source().list("..").map { it.path })
        assertThrows(FileNotFoundException::class.java) { source().open("../outside.mp3") }
    }

    @Test
    fun `no folder cannot be read, so the scan keeps its songs`() = runTest {
        assertThrows(IOException::class.java) { runBlocking { DebugFolderSource(null).list() } }
    }

    private companion object {
        const val SIZE = 100
        const val OFFSET = 10
        const val LENGTH = 5
    }
}
