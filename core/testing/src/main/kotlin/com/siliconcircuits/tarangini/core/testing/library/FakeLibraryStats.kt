/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.testing.library

import com.siliconcircuits.tarangini.core.domain.library.LibraryStats
import com.siliconcircuits.tarangini.core.domain.library.SourceStats
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** A [LibraryStats] with the numbers a test sets; a source with none has no songs and was never scanned. */
class FakeLibraryStats : LibraryStats {
    private val all = MutableStateFlow<Map<String, SourceStats>>(emptyMap())

    /** Sets the stats of [source]. */
    fun set(source: String, stats: SourceStats) {
        all.value = all.value + (source to stats)
    }

    override fun of(source: String): Flow<SourceStats> =
        all.map { it[source] ?: SourceStats(songs = 0, albums = 0, artists = 0, lastScanMs = null) }
}
