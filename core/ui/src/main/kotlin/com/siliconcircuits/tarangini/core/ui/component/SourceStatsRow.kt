/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.siliconcircuits.tarangini.core.domain.library.SourceStats
import com.siliconcircuits.tarangini.core.ui.R
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date

/**
 * The row that tells how much of the library one source gives: the songs, albums and artists, and the
 * time of its last scan. With no stats yet it shows only the title.
 */
@Composable
fun SourceStatsRow(stats: SourceStats?) {
    SettingsRow(stringResource(R.string.stats_title), stats?.let { statsNote(it) }, onClick = null)
}

/** The number with the thousands mark of the language of the phone. */
private fun number(count: Int): String = NumberFormat.getIntegerInstance().format(count)

@Composable
private fun statsNote(stats: SourceStats): String {
    val counts = stringResource(
        R.string.stats_counts,
        pluralStringResource(R.plurals.stats_songs, stats.songs, number(stats.songs)),
        pluralStringResource(R.plurals.stats_albums, stats.albums, number(stats.albums)),
        pluralStringResource(R.plurals.stats_artists, stats.artists, number(stats.artists)),
    )
    val last = stats.lastScanMs?.let { time ->
        stringResource(
            R.string.stats_last_scan,
            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(time)),
        )
    } ?: stringResource(R.string.stats_never_scanned)
    return "$counts\n$last"
}
