/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.stats

import com.siliconcircuits.tarangini.core.data.local.entity.ListeningDayEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class ListeningMathTest {
    private fun day(day: Long, ms: Long, car: Long = 0, plays: Int = 0) = ListeningDayEntity(day, ms, car, plays)

    @Test
    fun `no days give zeros`() {
        val totals = listeningTotals(emptyList(), today = 100, monthStart = 90, songsPlayed = 0)

        assertEquals(0L, totals.lifetimeMs)
        assertEquals(0L, totals.averageDayMs)
        assertEquals(0, totals.longestStreakDays)
    }

    @Test
    fun `the month counts only the days from its first day`() {
        val days = listOf(day(89, 1_000, plays = 1), day(90, 2_000, plays = 2), day(95, 4_000, plays = 3))

        val totals = listeningTotals(days, today = 95, monthStart = 90, songsPlayed = 6)

        assertEquals(7_000L, totals.lifetimeMs)
        assertEquals(6_000L, totals.monthMs)
        assertEquals(5, totals.monthSongsPlayed)
        assertEquals(6, totals.songsPlayed)
    }

    @Test
    fun `the average is over the days from the first sound to today`() {
        val days = listOf(day(10, 4_000), day(13, 6_000))

        // Days 10 to 13 are four days.
        assertEquals(2_500L, listeningTotals(days, today = 13, monthStart = 1, songsPlayed = 0).averageDayMs)
    }

    @Test
    fun `the streak is the longest run of days with sound`() {
        val days = listOf(day(1, 5), day(2, 5), day(4, 5), day(5, 5), day(6, 5), day(8, 0), day(9, 5))

        assertEquals(3, listeningTotals(days, today = 9, monthStart = 1, songsPlayed = 0).longestStreakDays)
    }

    @Test
    fun `car time is part of the time heard and the phone has the rest`() {
        val days = listOf(day(1, 10_000, car = 3_000), day(2, 5_000, car = 0))

        val totals = listeningTotals(days, today = 2, monthStart = 1, songsPlayed = 0)

        assertEquals(3_000L, totals.carMs)
        assertEquals(12_000L, totals.phoneMs)
    }
}
