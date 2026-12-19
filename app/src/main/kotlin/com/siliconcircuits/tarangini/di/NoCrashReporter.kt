/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.di

import com.siliconcircuits.tarangini.core.domain.hook.CrashReporter
import com.siliconcircuits.tarangini.core.domain.hook.ReportedProblem
import javax.inject.Inject

/** Sends no reports: the app has no crash report service. */
internal class NoCrashReporter @Inject constructor() : CrashReporter {
    override fun report(problem: ReportedProblem, kind: String) = Unit
}
