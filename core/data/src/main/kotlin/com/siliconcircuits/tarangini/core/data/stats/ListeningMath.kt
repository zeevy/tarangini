/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.stats

import com.siliconcircuits.tarangini.core.data.local.entity.ListeningDayEntity
import com.siliconcircuits.tarangini.core.domain.stats.ListeningTotals

/**
 * Adds up the days. A day with no sound does not start a streak and does not count for the average.
 *
 * @param days the days with a row, any order
 * @param today the local day now
 * @param monthStart the first local day of this month
 * @param songsPlayed the plays counted in all
 */
internal fun listeningTotals(
    days: List<ListeningDayEntity>,
    today: Long,
    monthStart: Long,
    songsPlayed: Int,
): ListeningTotals {
    val heard = days.filter { it.listenedMs > 0 }.sortedBy { it.day }
    val lifetime = heard.sumOf { it.listenedMs }
    val car = heard.sumOf { it.carMs }
    val spanDays = heard.firstOrNull()?.let { (today - it.day + 1).coerceAtLeast(1) } ?: 1
    val thisMonth = heard.filter { it.day >= monthStart }
    return ListeningTotals(
        lifetimeMs = lifetime,
        monthMs = thisMonth.sumOf { it.listenedMs },
        songsPlayed = songsPlayed,
        monthSongsPlayed = thisMonth.sumOf { it.songsPlayed },
        averageDayMs = lifetime / spanDays,
        longestStreakDays = longestRun(heard.map { it.day }),
        carMs = car,
        phoneMs = lifetime - car,
    )
}

/** The most days in a row in [sortedDays], which has each day once. */
private fun longestRun(sortedDays: List<Long>): Int {
    var best = 0
    var run = 0
    var last = Long.MIN_VALUE
    for (day in sortedDays) {
        run = if (day == last + 1) run + 1 else 1
        best = maxOf(best, run)
        last = day
    }
    return best
}
