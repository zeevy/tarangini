/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.testing.stats

import com.siliconcircuits.tarangini.core.domain.stats.DataCounter
import com.siliconcircuits.tarangini.core.domain.stats.DataKind

/** A data counter that keeps the bytes in memory. */
class FakeDataCounter : DataCounter {
    /** The bytes added, by kind. */
    val bytes = mutableMapOf<DataKind, Long>()

    /** How many times [flush] was called. */
    var flushes = 0

    override fun add(kind: DataKind, bytes: Long) {
        this.bytes[kind] = (this.bytes[kind] ?: 0) + bytes
    }

    override suspend fun flush() {
        flushes++
    }
}
