/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.storage

import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class StorageExceptionTest {
    private val source = object : StorageSource {
        override val id = "test"
        override val name = "Test"

        override suspend fun list(folder: String): List<StorageEntry> = emptyList()

        override fun open(path: String, range: ByteRange): StorageFile = error("not read in this test")
    }

    @Test
    fun `a storage failure is an IOException, so old code that catches one still works`() {
        val failure: Throwable = StorageException(StorageProblem.SIGN_IN_NEEDED, "Key refused")

        assertTrue(failure is IOException)
        assertEquals(StorageProblem.SIGN_IN_NEEDED, (failure as StorageException).problem)
    }

    @Test
    fun `the problem is found in the causes of a failure`() {
        val inner = StorageException(StorageProblem.NOT_ALLOWED, "Access denied")

        assertSame(StorageProblem.NOT_ALLOWED, IOException("wrapped", IOException(inner)).storageProblem())
        assertNull(IOException("No network").storageProblem())
    }

    @Test
    fun `the parent of a path is the part before the last slash`() {
        assertEquals("Rock/Live", source.parentOf("Rock/Live/a.mp3"))
        assertEquals("", source.parentOf("a.mp3"))
        assertEquals("", source.parentOf(""))
    }
}
