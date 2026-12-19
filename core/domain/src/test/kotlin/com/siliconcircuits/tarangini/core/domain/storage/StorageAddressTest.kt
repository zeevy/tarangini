/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StorageAddressTest {
    @Test
    fun `the whole path is one encoded part of the address`() {
        assertEquals(
            "tarangini-storage://s3/music%2FRock%20and%20Roll%2Fa%2Bb.mp3",
            StorageAddress("s3", "music/Rock and Roll/a+b.mp3").uri,
        )
    }

    @Test
    fun `a path comes back as it went in, also with marks and other scripts`() {
        listOf("a.mp3", "x/y?z#w.mp3", "సంగీతం/పాట.m4a", "100% & more/ok.aac", "../up.mp3").forEach { path ->
            assertEquals(path, StorageAddress.parse(StorageAddress("my-source", path).uri)?.path)
        }
    }

    @Test
    fun `other addresses are no storage address`() {
        listOf(
            "content://media/external/audio/media/42",
            "https://example.org/a.mp3",
            "tarangini-storage://s3/",
            "tarangini-storage://s3",
            "tarangini-storage:///a.mp3",
            "tarangini-storage://S3/a.mp3",
            "tarangini-storage://s3/a b.mp3",
            "tarangini-storage://s3/a.mp3?x=1",
            "tarangini-storage://s3/a%2",
            "tarangini-storage://${"a".repeat(33)}/a.mp3",
            "TARANGINI-STORAGE://s3/a.mp3",
            // Another spelling of a.mp3, and a control character in the path.
            "tarangini-storage://s3/%61.mp3",
            "tarangini-storage://s3/a%00b.mp3",
        ).forEach { assertNull(it, StorageAddress.parse(it)) }
    }

    @Test
    fun `a path longer than the limit is refused`() {
        val long = "a".repeat(StorageAddress.MAX_PATH + 1)
        assertNull(StorageAddress.parse("tarangini-storage://s3/$long"))
        assertEquals(
            StorageAddress.MAX_PATH,
            StorageAddress.parse("tarangini-storage://s3/${long.drop(1)}")?.path?.length,
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `a source id of the wrong form cannot make an address`() {
        StorageAddress("S3 storage", "a.mp3")
    }
}
