/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.siliconcircuits.tarangini.core.domain.model.Look
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.core.ui.component.SettingsRow
import com.siliconcircuits.tarangini.core.ui.component.SettingsSection
import com.siliconcircuits.tarangini.core.ui.component.SettingsSwitchRow
import com.siliconcircuits.tarangini.core.ui.component.SourceStatsRow

/**
 * The Appearance group: the theme as three choices, a line on what Auto does, the Dynamic colour
 * switch and the Full screen switch, which hides the system bars.
 */
@Composable
internal fun ThemeCard(state: SettingsUiState, actions: SettingsActions) {
    SettingsSection(stringResource(R.string.settings_appearance)) {
        Text(
            text = stringResource(R.string.settings_look),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyLarge,
        )
        ChoiceRow(
            options = THEME_ORDER.map { ChoiceOption(it, lookLabel(it)) },
            selected = state.look,
            onSelect = actions.onSetLook,
            groupLabel = stringResource(R.string.settings_look),
            minSegment = THEME_SEGMENT,
        )
        Text(
            text = stringResource(R.string.settings_look_note),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
        SettingsSwitchRow(
            title = stringResource(R.string.settings_dynamic_colour),
            note = stringResource(R.string.settings_dynamic_colour_text),
            on = state.dynamicColour,
            onChange = actions.onSetDynamicColour,
        )
        SettingsSwitchRow(
            title = stringResource(R.string.settings_full_screen),
            note = stringResource(R.string.settings_full_screen_text),
            on = state.fullScreen,
            onChange = actions.onSetFullScreen,
        )
    }
}

/**
 * The Playback group: volume levelling, the fade time, the loudness in the car,
 * when a song counts as played and car mode. Playback
 * is always gapless, so it has no switch.
 */
@Composable
internal fun PlaybackCard(state: SettingsUiState, actions: SettingsActions, onOpen: (SettingsDialog) -> Unit) {
    SettingsSection(stringResource(R.string.settings_sound)) {
        SettingsSwitchRow(
            title = stringResource(R.string.settings_levelling),
            note = stringResource(R.string.settings_levelling_text),
            on = state.levelling,
            onChange = actions.onSetLevelling,
        )
        SettingsRow(
            title = stringResource(R.string.settings_fade),
            note = stringResource(R.string.settings_fade_text),
            onClick = { onOpen(SettingsDialog.FADE) },
            value = fadeLabel(state.fadeMs),
        )
        SettingsRow(
            title = stringResource(R.string.settings_car_loudness),
            note = stringResource(R.string.settings_car_loudness_text),
            onClick = { onOpen(SettingsDialog.CAR_LOUDNESS) },
            value = carLoudnessLabel(state.carLoudness),
        )
        SettingsRow(
            title = stringResource(R.string.settings_play_count),
            note = stringResource(R.string.settings_play_count_text),
            onClick = { onOpen(SettingsDialog.PLAY_COUNT) },
            value = playCountLabel(state.playCountTime),
        )
        SettingsRow(
            title = stringResource(CoreUiR.string.action_car_mode),
            note = stringResource(R.string.settings_car_mode_text),
            onClick = actions.onOpenCarMode,
        )
    }
}

/** The Library group: hidden folders, the shortest track and a rescan. */
@Composable
internal fun LibraryCard(state: SettingsUiState, onOpen: (SettingsDialog) -> Unit, onRescan: () -> Unit) {
    SettingsSection(stringResource(R.string.settings_library)) {
        SourceStatsRow(state.phoneStats)
        val hidden = state.scan.hiddenFolders.size
        SettingsRow(
            title = stringResource(R.string.settings_hidden_folders),
            note = null,
            onClick = { onOpen(SettingsDialog.FOLDERS) },
            value = if (hidden == 0) {
                stringResource(R.string.settings_hidden_folders_none)
            } else {
                pluralStringResource(R.plurals.settings_hidden_folders_count, hidden, hidden)
            },
        )
        SettingsRow(
            title = stringResource(R.string.settings_min_track),
            note = stringResource(R.string.settings_min_track_note),
            onClick = { onOpen(SettingsDialog.MIN_TRACK) },
            // The row has its own note, so "Off" says enough there; the dialog keeps the long text.
            value = if (state.scan.minTrackSeconds <= 0) {
                stringResource(R.string.settings_min_track_off_short)
            } else {
                minTrackLabel(state.scan.minTrackSeconds)
            },
        )
        SettingsRow(stringResource(R.string.settings_rescan), scanText(state.scanState), onRescan)
    }
}

/** The History group: the row that forgets what was played. */
@Composable
internal fun HistoryCard(onClear: () -> Unit) {
    SettingsSection(stringResource(R.string.settings_history)) {
        SettingsRow(
            title = stringResource(R.string.settings_clear_history),
            note = stringResource(R.string.settings_clear_history_text),
            onClick = onClear,
            isDanger = true,
        )
    }
}

/** The About group: the privacy policy, the licences and the version. */
@Composable
internal fun AboutCard(version: String, onOpenPrivacy: () -> Unit, onOpenLicences: () -> Unit) {
    SettingsSection(stringResource(R.string.settings_about)) {
        SettingsRow(
            stringResource(R.string.settings_privacy),
            stringResource(R.string.settings_privacy_text),
            onOpenPrivacy,
        )
        SettingsRow(
            stringResource(R.string.licences_title),
            stringResource(R.string.settings_licences_text),
            onOpenLicences,
        )
        SettingsRow(stringResource(R.string.settings_version), note = null, onClick = null, value = version)
    }
}

// The order of the design: Auto first, then Light and Night.
private val THEME_ORDER = listOf(Look.FOLLOW_PHONE, Look.LIGHT, Look.DARK)

// The width one theme button needs for its tick and its longest label.
private val THEME_SEGMENT = 96.dp
