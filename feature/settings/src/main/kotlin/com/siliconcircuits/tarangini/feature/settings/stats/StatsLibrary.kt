/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.settings.stats

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.siliconcircuits.tarangini.core.domain.stats.StatsReport
import com.siliconcircuits.tarangini.core.domain.stats.TopItem
import com.siliconcircuits.tarangini.core.ui.component.SettingsRow
import com.siliconcircuits.tarangini.core.ui.component.SettingsSection
import com.siliconcircuits.tarangini.feature.settings.R

@Composable
internal fun StorageGroup(report: StatsReport) {
    SettingsSection(stringResource(R.string.stats_group_storage)) {
        SettingsRow(
            stringResource(R.string.stats_downloads_space),
            null,
            null,
            value = size(report.storage.downloadBytes),
        )
        SettingsRow(stringResource(R.string.stats_kept_space), null, null, value = size(report.storage.keptBytes))
    }
}

@Composable
internal fun LibraryGroup(report: StatsReport) {
    val library = report.library
    SettingsSection(stringResource(R.string.stats_group_library)) {
        SettingsRow(
            title = stringResource(R.string.stats_library_songs),
            note = stringResource(
                R.string.stats_library_songs_split,
                number(library.phoneSongs),
                number(library.cloudSongs),
            ),
            onClick = null,
            value = number(library.songs),
        )
        listOf(
            R.string.stats_library_albums to library.albums,
            R.string.stats_library_artists to library.artists,
            R.string.stats_library_genres to library.genres,
            R.string.stats_library_playlists to library.playlists,
            R.string.stats_library_favourites to library.favourites,
        ).forEach { (title, count) -> SettingsRow(stringResource(title), null, null, value = number(count)) }
        SettingsRow(stringResource(R.string.stats_library_length), null, null, value = duration(library.totalMs))
        SettingsRow(stringResource(R.string.stats_library_size), null, null, value = size(library.totalBytes))
        SettingsRow(stringResource(R.string.stats_library_never), null, null, value = number(library.neverPlayed))
    }
}

/** A top list. With no play yet there is nothing to show, so the group is left out. */
@Composable
internal fun TopGroup(title: Int, items: List<TopItem>) {
    if (items.isEmpty()) return
    SettingsSection(stringResource(title)) {
        items.forEach { item ->
            SettingsRow(
                title = item.name,
                note = null,
                onClick = null,
                value = pluralStringResource(R.plurals.stats_plays, item.plays, number(item.plays)),
            )
        }
    }
}
