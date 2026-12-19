/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.diagnostics

import com.siliconcircuits.tarangini.core.domain.diagnostics.UsageLog
import com.siliconcircuits.tarangini.core.domain.diagnostics.UsageLogWriter

/**
 * Sends each event to every writer. With no writer, as in the release build, it is off and keeps
 * nothing. A writer that fails does not stop the others or the caller: the log only helps to
 * look at a problem and must never make one.
 */
internal class DefaultUsageLog(
    private val writers: Set<UsageLogWriter>,
    private val clock: () -> Long = System::currentTimeMillis,
) : UsageLog {
    override val isOn: Boolean = writers.isNotEmpty()

    override fun record(event: String, fields: List<Pair<String, Any?>>) {
        if (!isOn) return
        val time = clock()
        val texts = fields.map { (name, value) -> name to value?.toString() }
        writers.forEach { writer -> runCatching { writer.write(time, event, texts) } }
    }
}
