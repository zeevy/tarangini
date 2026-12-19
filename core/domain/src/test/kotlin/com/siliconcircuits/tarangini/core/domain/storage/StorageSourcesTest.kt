/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class StorageSourcesTest {
    private fun source(id: String) = object : StorageSource {
        override val id = id
        override val name = id

        override suspend fun list(folder: String): List<StorageEntry> = emptyList()

        override fun open(path: String, range: ByteRange): StorageFile = error("not read in this test")
    }

    private fun registry(vararg providers: StorageProvider) = StorageSources(providers.toSet())

    @Test
    fun `two sources of one provider are both found by id`() {
        val first = source("s3")
        val second = source("s3-2")
        val sources = registry(StorageProvider { listOf(second, first) })

        assertSame(first, sources.byId("s3"))
        assertSame(second, sources.byId("s3-2"))
        assertEquals(listOf(first, second), sources.all())
        assertNull(sources.byId("webdav"))
    }

    @Test
    fun `a source added after the registry was made is found`() {
        val accounts = mutableListOf<StorageSource>()
        val sources = registry(StorageProvider { accounts })
        assertEquals(emptyList<StorageSource>(), sources.all())

        val added = source("s3")
        accounts += added

        assertSame(added, sources.byId("s3"))
    }

    @Test
    fun `the phone id and an id of the wrong form are left out`() {
        val good = source("s3")
        val sources = registry(StorageProvider { listOf(source("local"), source("Bad_Id"), good) })

        assertEquals(listOf<StorageSource>(good), sources.all())
        assertNull(sources.byId("local"))
        assertNull(sources.byId("Bad_Id"))
    }

    @Test
    fun `of two sources with one id the first is kept`() {
        val first = source("s3")
        val sources = registry(StorageProvider { listOf(first) }, StorageProvider { listOf(source("s3")) })

        assertEquals(listOf<StorageSource>(first), sources.all())
        assertSame(first, sources.byId("s3"))
    }
}
