/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.source.s3.cloud

import com.siliconcircuits.tarangini.core.domain.library.ScanReason
import com.siliconcircuits.tarangini.core.testing.library.FakeKeptSongs
import com.siliconcircuits.tarangini.core.testing.library.FakeLibraryScanner
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class SourceRefreshTest {
    private val scanner = FakeLibraryScanner()
    private val kept = FakeKeptSongs()

    @Test
    fun `an added source scans everything, so its songs show up`() = runTest {
        SourceRefresh(scanner, kept, backgroundScope).added().join()

        assertEquals(listOf(ScanReason.EVERYTHING), scanner.reasons)
        assertEquals(emptyList<String>(), kept.removedSources)
    }

    @Test
    fun `a removed source loses its kept songs, then the scan takes its songs out`() = runTest {
        SourceRefresh(scanner, kept, backgroundScope).removed("drive-2").join()

        assertEquals(listOf("drive-2"), kept.removedSources)
        assertEquals(listOf(ScanReason.EVERYTHING), scanner.reasons)
    }
}
