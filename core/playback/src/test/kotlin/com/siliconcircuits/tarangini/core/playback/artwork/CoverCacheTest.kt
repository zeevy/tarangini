/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.artwork

import java.io.File
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CoverCacheTest {
    @get:Rule
    val temp = TemporaryFolder()

    private var time = 1_000_000L
    private val folder get() = File(temp.root, "covers")

    private fun cache(maxBytes: Long = 100, missingMs: Long = 1_000) = CoverCache(folder, maxBytes, missingMs) { time }

    private fun bytes(count: Int) = ByteArray(count) { 7 }

    @Test
    fun `a saved picture is given back and a key that was not saved is not`() {
        val cache = cache()

        assertNull(cache.get("a"))
        cache.put("a", bytes(5))

        assertArrayEquals(bytes(5), cache.get("a")?.readBytes())
        assertNull(cache.get("b"))
    }

    @Test
    fun `no file name has a part of the key in it`() {
        val cache = cache()
        cache.put("folder|s3|Music/Secret Album", bytes(5))

        val names = folder.list().orEmpty().toList()

        assertEquals(1, names.size)
        assertFalse(names.single().contains("Secret"))
    }

    @Test
    fun `the oldest unused pictures go first when the limit is passed`() {
        val cache = cache(maxBytes = 25)
        cache.put("a", bytes(10))
        time += 10
        cache.put("b", bytes(10))
        time += 10
        // A hit makes "a" newer than "b".
        cache.get("a")
        time += 10
        cache.put("c", bytes(10))

        assertNotNull(cache.get("a"))
        assertNull(cache.get("b"))
        assertNotNull(cache.get("c"))
        assertTrue(folder.listFiles().orEmpty().sumOf { it.length() } <= 25)
    }

    @Test
    fun `a missing mark is trusted for the set time only`() {
        val cache = cache(missingMs = 1_000)

        assertFalse(cache.isMissing("a"))
        cache.putMissing("a")
        assertTrue(cache.isMissing("a"))
        time += 999
        assertTrue(cache.isMissing("a"))
        time += 2
        assertFalse(cache.isMissing("a"))
    }

    @Test
    fun `a missing mark does not make a picture`() {
        val cache = cache()
        cache.putMissing("a")

        assertNull(cache.get("a"))
    }
}
