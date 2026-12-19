/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class SongHistoryTextTest {
    private val zone = ZoneId.of("Asia/Kolkata")

    private fun at(day: Int, hour: Int) =
        LocalDateTime.of(2026, 12, day, hour, 0).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `a play of the same calendar day is today, also just after midnight`() {
        assertEquals(PlayDay.TODAY, playDay(at(12, 0), at(12, 23), zone))
    }

    @Test
    fun `a play late on the day before is yesterday`() {
        assertEquals(PlayDay.YESTERDAY, playDay(at(11, 23), at(12, 0), zone))
    }

    @Test
    fun `an older play, and one after now, has its date`() {
        assertEquals(PlayDay.EARLIER, playDay(at(10, 23), at(12, 1), zone))
        assertEquals(PlayDay.EARLIER, playDay(at(14, 1), at(12, 1), zone))
    }

    @Test
    fun `a date is written with the day, the short month and the year`() {
        assertEquals("3 Dec 2026", songDate(at(3, 9), zone))
    }
}
