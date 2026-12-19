/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.settings

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.core.ui.component.SettingsSection
import com.siliconcircuits.tarangini.core.ui.theme.IconSize
import com.siliconcircuits.tarangini.core.ui.theme.Radii

/**
 * The Settings home: three groups of rows, "Your music", "The app" and "Your data". Each row opens
 * a page of its own. The Cloud storage and Downloads rows show only when [hasCloud] is true, which
 * is when another module has added a cloud storage.
 */
@Composable
internal fun SettingsHome(
    state: SettingsUiState,
    version: String,
    hasCloud: Boolean,
    onOpenPage: (SettingsPage) -> Unit,
) {
    SettingsSection(stringResource(R.string.settings_group_music)) {
        if (hasCloud) {
            HomeRow(
                R.drawable.ic_settings_cloud_storage,
                SettingsPage.CLOUD,
                stringResource(R.string.settings_home_cloud),
                onOpenPage,
            )
        }
        HomeRow(
            CoreUiR.drawable.ic_library,
            SettingsPage.LIBRARY,
            stringResource(R.string.settings_home_library),
            onOpenPage,
        )
        if (hasCloud) {
            HomeRow(
                CoreUiR.drawable.ic_download,
                SettingsPage.DOWNLOADS,
                stringResource(R.string.settings_home_downloads),
                onOpenPage,
            )
        }
    }
    SettingsSection(stringResource(R.string.settings_group_app)) {
        HomeRow(
            CoreUiR.drawable.ic_play,
            SettingsPage.PLAYBACK,
            stringResource(R.string.settings_home_playback),
            onOpenPage,
        )
        HomeRow(
            R.drawable.ic_settings_palette,
            SettingsPage.APPEARANCE,
            stringResource(R.string.settings_home_appearance, lookLabel(state.look)),
            onOpenPage,
        )
    }
    SettingsSection(stringResource(R.string.settings_group_data)) {
        HomeRow(
            R.drawable.ic_settings_history,
            SettingsPage.DATA,
            stringResource(R.string.settings_home_data),
            onOpenPage,
        )
        HomeRow(
            R.drawable.ic_settings_stats,
            SettingsPage.STATS,
            stringResource(R.string.settings_home_stats),
            onOpenPage,
        )
        HomeRow(
            CoreUiR.drawable.ic_info,
            SettingsPage.ABOUT,
            stringResource(R.string.settings_home_about, version),
            onOpenPage,
        )
    }
}

/**
 * One row of the home: an icon in a rounded square, the name of the [page], one line of [stateText]
 * and an arrow. A screen reader reads the row as one button with the name and the line.
 */
@Composable
private fun HomeRow(
    @DrawableRes icon: Int,
    page: SettingsPage,
    stateText: String,
    onOpenPage: (SettingsPage) -> Unit,
) {
    val colours = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .clickable(role = Role.Button) { onOpenPage(page) }
            .heightIn(min = 56.dp)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(40.dp).background(colours.primaryContainer, RoundedCornerShape(Radii.button)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(IconSize.inline),
                tint = colours.onPrimaryContainer,
            )
        }
        Column(Modifier.weight(1f)) {
            Text(stringResource(page.title), color = colours.onSurface, style = MaterialTheme.typography.bodyLarge)
            Text(stateText, color = colours.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
        Icon(
            painter = painterResource(CoreUiR.drawable.ic_chevron_right),
            contentDescription = null,
            modifier = Modifier.size(IconSize.inline),
            tint = colours.onSurfaceVariant,
        )
    }
}
