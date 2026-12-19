/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.testing.diagnostics

import com.siliconcircuits.tarangini.core.domain.diagnostics.UsageLog

/** A usage log that keeps each event in [events], as "name key=value key=value". */
class FakeUsageLog(override val isOn: Boolean = true) : UsageLog {
    /** The events in the order they came. */
    val events = mutableListOf<String>()

    override fun record(event: String, fields: List<Pair<String, Any?>>) {
        events += (listOf(event) + fields.map { (name, value) -> "$name=$value" }).joinToString(" ")
    }
}
