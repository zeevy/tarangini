/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.settings.stats

import android.text.format.Formatter
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.siliconcircuits.tarangini.core.domain.stats.DataUse
import com.siliconcircuits.tarangini.core.domain.stats.StatsReport
import com.siliconcircuits.tarangini.core.domain.stats.TopItem
import com.siliconcircuits.tarangini.core.ui.component.SettingsRow
import com.siliconcircuits.tarangini.core.ui.component.SettingsSection
import com.siliconcircuits.tarangini.feature.settings.R
import java.text.NumberFormat

/**
 * The Your stats page: listening, data from a cloud storage, space on the phone, the library and the
 * most played. Each number with a month beside it shows the lifetime number as the value and the month in
 * the line under the name. The last row sets the data counters back to zero.
 *
 * @param onResetData asks to set the data counters back to zero
 */
@Composable
internal fun StatsContent(report: StatsReport, onResetData: () -> Unit) {
    ListeningGroup(report)
    if (report.library.cloudSongs > 0 || report.data.hasBytes()) DataGroup(report)
    StorageGroup(report)
    LibraryGroup(report)
    TopGroup(R.string.stats_group_top_songs, report.tops.songs)
    TopGroup(R.string.stats_group_top_artists, report.tops.artists)
    TopGroup(R.string.stats_group_top_albums, report.tops.albums)
    TopGroup(R.string.stats_group_top_genres, report.tops.genres)
    if (report.data.hasBytes()) {
        SettingsSection(stringResource(R.string.stats_reset_data)) {
            SettingsRow(
                title = stringResource(R.string.stats_reset_data),
                note = stringResource(R.string.stats_reset_data_text),
                onClick = onResetData,
                isDanger = true,
            )
        }
    }
}

@Composable
private fun ListeningGroup(report: StatsReport) {
    val heard = report.listening
    SettingsSection(stringResource(R.string.stats_group_listening)) {
        SettingsRow(
            title = stringResource(R.string.stats_hours),
            note = stringResource(R.string.stats_note_month, duration(heard.monthMs)),
            onClick = null,
            value = duration(heard.lifetimeMs),
        )
        SettingsRow(
            title = stringResource(R.string.stats_songs_played),
            note = stringResource(R.string.stats_note_month, number(heard.monthSongsPlayed)),
            onClick = null,
            value = number(heard.songsPlayed),
        )
        SettingsRow(stringResource(R.string.stats_average_day), null, null, value = duration(heard.averageDayMs))
        SettingsRow(
            title = stringResource(R.string.stats_streak),
            note = null,
            onClick = null,
            value = pluralStringResource(
                R.plurals.stats_days,
                heard.longestStreakDays,
                number(heard.longestStreakDays),
            ),
        )
        SettingsRow(
            title = stringResource(R.string.stats_in_car),
            note = stringResource(R.string.stats_on_phone, duration(heard.phoneMs)),
            onClick = null,
            value = duration(heard.carMs),
        )
    }
}

@Composable
private fun DataGroup(report: StatsReport) {
    val data = report.data
    SettingsSection(stringResource(R.string.stats_group_data)) {
        DataRow(R.string.stats_streamed, data.streamedLifetime)
        DataRow(R.string.stats_streamed_month, data.streamedMonth)
        DataRow(R.string.stats_downloaded, data.downloadedLifetime)
        DataRow(R.string.stats_downloaded_month, data.downloadedMonth)
    }
}

/** One row of bytes: the total as the value and the split into Wi-Fi and mobile data under the name. */
@Composable
private fun DataRow(title: Int, use: DataUse) {
    SettingsRow(
        title = stringResource(title),
        note = stringResource(R.string.stats_data_split, size(use.wifiBytes), size(use.mobileBytes)),
        onClick = null,
        value = size(use.totalBytes),
    )
}
