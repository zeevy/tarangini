/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.siliconcircuits.tarangini.core.domain.model.SongPlays
import com.siliconcircuits.tarangini.core.ui.R
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The calendar day of [atMs] seen from [nowMs]. A time after today counts as earlier and shows its date. */
internal fun playDay(atMs: Long, nowMs: Long, zone: ZoneId): PlayDay {
    val day = dayOf(atMs, zone)
    val today = dayOf(nowMs, zone)
    return when (day) {
        today -> PlayDay.TODAY
        today.minusDays(1) -> PlayDay.YESTERDAY
        else -> PlayDay.EARLIER
    }
}

/** A date such as "3 Dec 2026". The app is in English, so the month is too. */
internal fun songDate(atMs: Long, zone: ZoneId): String = DATE.format(dayOf(atMs, zone))

private fun dayOf(atMs: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(atMs).atZone(zone).toLocalDate()

private val DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

/** The value of the "Played" line: how often and when last, such as "24 times · last today", or "Never". */
@Composable
fun playedText(plays: SongPlays): String {
    val last = plays.lastPlayedAt
    if (plays.count <= 0 || last == null) return stringResource(R.string.song_never_played)
    val times = pluralStringResource(R.plurals.song_play_times, plays.count, plays.count)
    val zone = ZoneId.systemDefault()
    return when (playDay(last, System.currentTimeMillis(), zone)) {
        PlayDay.TODAY -> stringResource(R.string.song_played_today, times)
        PlayDay.YESTERDAY -> stringResource(R.string.song_played_yesterday, times)
        PlayDay.EARLIER -> stringResource(R.string.song_played_on, times, songDate(last, zone))
    }
}

/** The value of the "Added" line: the date the song came, or empty when it is not known. */
fun addedText(dateAddedMs: Long): String = if (dateAddedMs > 0) songDate(dateAddedMs, ZoneId.systemDefault()) else ""
