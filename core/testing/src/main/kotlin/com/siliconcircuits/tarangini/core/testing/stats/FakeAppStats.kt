/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.testing.stats

import com.siliconcircuits.tarangini.core.domain.stats.AppStats
import com.siliconcircuits.tarangini.core.domain.stats.StatsReport
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** App stats that a test sets. */
class FakeAppStats(initial: StatsReport? = null) : AppStats {
    /** The report that [stats] gives. Null until the numbers are read. */
    val report = MutableStateFlow(initial)

    /** How many times the data counters were reset. */
    var resets = 0

    override fun stats(): Flow<StatsReport> = kotlinx.coroutines.flow.flow {
        report.collect { value -> if (value != null) emit(value) }
    }

    override suspend fun resetDataCounters() {
        resets++
    }
}
