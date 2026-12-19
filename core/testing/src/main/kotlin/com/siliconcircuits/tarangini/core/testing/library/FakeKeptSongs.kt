/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.testing.library

import com.siliconcircuits.tarangini.core.domain.download.KeptSongs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Kept songs in memory. A test sets [used] and reads [removedSources]. */
class FakeKeptSongs : KeptSongs {
    val used = MutableStateFlow(0L)

    /** The sources whose songs were removed, in order. */
    val removedSources = mutableListOf<String>()

    override fun usedBytes(): Flow<Long> = used

    override suspend fun removeAll() {
        used.value = 0
    }

    override suspend fun removeSource(sourceId: String) {
        removedSources += sourceId
    }
}
