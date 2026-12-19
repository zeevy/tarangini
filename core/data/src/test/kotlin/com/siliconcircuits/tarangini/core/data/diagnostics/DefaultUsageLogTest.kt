/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.diagnostics

import com.siliconcircuits.tarangini.core.domain.diagnostics.UsageLogWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultUsageLogTest {
    private val lines = mutableListOf<String>()
    private val writer = UsageLogWriter { time, event, fields -> lines += "$time $event $fields" }

    @Test
    fun `with no writer the log is off and keeps nothing`() {
        val log = DefaultUsageLog(emptySet()) { 5 }

        log.record("voice.request", "text" to "bhairavi")

        assertFalse(log.isOn)
        assertEquals(emptyList<String>(), lines)
    }

    @Test
    fun `an event goes to the writer with its time and its values as text`() {
        val log = DefaultUsageLog(setOf(writer)) { 5 }

        log.record("voice.answer", "songs" to 3, "first" to null)

        assertTrue(log.isOn)
        assertEquals(listOf("5 voice.answer [(songs, 3), (first, null)]"), lines)
    }

    @Test
    fun `a writer that fails does not stop the others`() {
        val broken = UsageLogWriter { _, _, _ -> error("disk full") }
        val log = DefaultUsageLog(linkedSetOf(broken, writer)) { 5 }

        log.record("player.play")

        assertEquals(listOf("5 player.play []"), lines)
    }
}
