/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.diagnostics

/**
 * A log of what happens in the car, on voice requests and in the player, kept on the phone so a
 * failed request can be looked at later. Only the debug build keeps it; in the release build
 * [isOn] is false and [record] does nothing.
 *
 * An event is a short fixed name, such as `voice.request`, with a few named values. A value is
 * written as text; the writer cuts a long one.
 */
interface UsageLog {
    /** True when the events are kept. A caller can skip work that only feeds the log. */
    val isOn: Boolean

    /** Keeps [event] with its [fields], in the order they are given. */
    fun record(event: String, fields: List<Pair<String, Any?>>)

    /** Keeps [event] with its [fields], in the order they are given. */
    fun record(event: String, vararg fields: Pair<String, Any?>) = record(event, fields.asList())

    companion object {
        /** A log that keeps nothing, for tests and for callers made without one. */
        val NONE: UsageLog = object : UsageLog {
            override val isOn = false

            override fun record(event: String, fields: List<Pair<String, Any?>>) = Unit
        }
    }
}

/** Where the events of [UsageLog] go. The debug build adds one that writes a file. */
fun interface UsageLogWriter {
    /** Writes [event] with its [fields], seen at [timeMs] (milliseconds since 1970). */
    fun write(timeMs: Long, event: String, fields: List<Pair<String, String?>>)
}
