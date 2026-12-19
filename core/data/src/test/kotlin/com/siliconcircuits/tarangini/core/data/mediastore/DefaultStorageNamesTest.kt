/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.mediastore

import com.siliconcircuits.tarangini.core.testing.storage.FakeStorageSource
import com.siliconcircuits.tarangini.core.testing.storage.storageSourcesOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class DefaultStorageNamesTest {
    private val names = DefaultStorageNames(RuntimeEnvironment.getApplication(), Dispatchers.Unconfined)

    @Test
    fun `the built-in storage is the phone storage`() = runTest {
        assertEquals("Phone storage", names.nameOf("external_primary"))
        assertEquals("Phone storage", names.nameOf("EXTERNAL_PRIMARY"))
    }

    @Test
    fun `the top folder of a storage source has the name of the source, or its id when it is gone`() = runTest {
        val named = DefaultStorageNames(
            RuntimeEnvironment.getApplication(),
            Dispatchers.Unconfined,
            storageSourcesOf(FakeStorageSource(id = "s3", name = "My bucket")),
        )

        assertEquals("My bucket", named.nameOf("storage.s3"))
        assertEquals("webdav", named.nameOf("storage.webdav"))
    }

    @Test
    fun `a storage Android does not know is a memory card`() = runTest {
        assertEquals("Memory card", names.nameOf("1a2b-3c4d"))
    }
}
