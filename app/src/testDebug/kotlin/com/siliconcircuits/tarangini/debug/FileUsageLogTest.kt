/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.debug

import java.io.File
import java.time.ZoneId
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FileUsageLogTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val india = ZoneId.of("Asia/Kolkata")

    // Runs each write at once, so the test reads the file straight after.
    private fun log() = FileUsageLog({ folder.root }, { india }) { it.run() }

    // 10 Dec 2026 07:30:00.000 IST.
    private val time = 1_796_868_000_000L

    private fun lines(day: String) = File(folder.root, "usage-$day.jsonl").readLines().map(::JSONObject)

    @Test
    fun `an event is one JSON line with its time, name and values`() {
        log().write(time, "voice.request", listOf("text" to "bhairavi on tharangini", "focus" to null))

        val line = lines("2026-12-10").single()
        assertEquals("2026-12-10T07:30:00+05:30", line.getString("t"))
        assertEquals("voice.request", line.getString("e"))
        assertEquals("bhairavi on tharangini", line.getString("text"))
        assertTrue(line.isNull("focus"))
    }

    @Test
    fun `a long value is cut`() {
        log().write(time, "voice.request", listOf("text" to "a".repeat(FileUsageLog.MAX_VALUE + 1)))

        assertEquals(FileUsageLog.MAX_VALUE, lines("2026-12-10").single().getString("text").length)
    }

    @Test
    fun `files older than the kept days are removed, newer ones stay`() {
        val old = folder.newFile("usage-2026-11-20.jsonl")
        val recent = folder.newFile("usage-2026-12-01.jsonl")
        val other = folder.newFile("notes.txt")

        log().write(time, "player.play", emptyList())

        assertFalse(old.exists())
        assertTrue(recent.exists())
        assertTrue(other.exists())
    }

    @Test
    fun `a full day keeps no more lines`() {
        File(folder.root, "usage-2026-12-10.jsonl").writeText("x".repeat(FileUsageLog.MAX_DAY_BYTES.toInt()))

        log().write(time, "player.play", emptyList())

        assertEquals(FileUsageLog.MAX_DAY_BYTES, File(folder.root, "usage-2026-12-10.jsonl").length())
    }
}
