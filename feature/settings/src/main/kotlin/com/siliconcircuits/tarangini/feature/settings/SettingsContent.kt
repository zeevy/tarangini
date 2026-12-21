/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.siliconcircuits.tarangini.core.domain.audio.CarLoudness
import com.siliconcircuits.tarangini.core.domain.library.ScanFailure
import com.siliconcircuits.tarangini.core.domain.library.ScanOutcome
import com.siliconcircuits.tarangini.core.domain.library.ScanState
import com.siliconcircuits.tarangini.core.domain.model.Look
import com.siliconcircuits.tarangini.core.domain.playback.PlayCountTime
import com.siliconcircuits.tarangini.core.ui.component.SettingsSection
import com.siliconcircuits.tarangini.core.ui.theme.Spacing

/**
 * Settings as pages. With no [page] it shows the home, a short list of rows that each open a page.
 * With a [page] it shows the cards of that page, each with its title above: the rows of other
 * modules ([extensions]), the Library group, the downloads ([downloads] slot), Playback with the
 * [sleep] slot, Appearance, Backup (the [backup] slot) with History, and About. The dialogs belong
 * to this function, so they open on every page.
 *
 * @param hasCloud true when another module has added a cloud storage, so the home shows the Cloud
 *   storage and Downloads rows
 * @param onOpenPage opens the page of a row of the home
 */
@Composable
internal fun SettingsContent(
    state: SettingsUiState,
    version: String,
    actions: SettingsActions,
    modifier: Modifier = Modifier,
    page: SettingsPage? = null,
    hasCloud: Boolean = false,
    onOpenPage: (SettingsPage) -> Unit = {},
    firstDialog: SettingsDialog = SettingsDialog.NONE,
    extensions: @Composable () -> Unit = {},
    backup: @Composable () -> Unit = {},
    downloads: @Composable () -> Unit = {},
    sleep: @Composable () -> Unit = {},
    stats: @Composable () -> Unit = {},
) {
    var dialog by rememberSaveable { mutableStateOf(firstDialog) }
    val close = { dialog = SettingsDialog.NONE }
    when (dialog) {
        SettingsDialog.FOLDERS -> FoldersDialog(
            state.folders,
            state.scan.hiddenFolders,
            actions.onSetFolderHidden,
            close,
        )

        SettingsDialog.MIN_TRACK -> MinTrackDialog(state.scan.minTrackSeconds, actions.onSetMinTrackSeconds, close)

        SettingsDialog.FADE -> FadeDialog(state.fadeMs, actions.onSetFadeMs, close)

        SettingsDialog.CAR_LOUDNESS -> CarLoudnessDialog(state.carLoudness, actions.onSetCarLoudness, close)

        SettingsDialog.PLAY_COUNT -> PlayCountDialog(state.playCountTime, actions.onSetPlayCountTime, close)

        SettingsDialog.CLEAR_HISTORY -> ClearHistoryDialog(actions.onClearHistory, close)

        SettingsDialog.PRIVACY -> PrivacyDialog(close)

        SettingsDialog.NONE -> Unit
    }
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 2.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.small),
    ) {
        if (page == null) {
            SettingsHome(state, version, hasCloud, onOpenPage)
        } else {
            PageCards(page, state, version, actions, PageSlots(extensions, backup, downloads, sleep, stats)) {
                dialog =
                    it
            }
        }
    }
}

/** The parts of a page that other modules and sections of this module fill in. */
internal class PageSlots(
    val extensions: @Composable () -> Unit,
    val backup: @Composable () -> Unit,
    val downloads: @Composable () -> Unit,
    val sleep: @Composable () -> Unit,
    val stats: @Composable () -> Unit,
)

/** The cards of one [page]. */
@Composable
private fun PageCards(
    page: SettingsPage,
    state: SettingsUiState,
    version: String,
    actions: SettingsActions,
    slots: PageSlots,
    onOpen: (SettingsDialog) -> Unit,
) {
    when (page) {
        // The parts of other modules, such as a cloud storage, add their rows here.
        SettingsPage.CLOUD -> SettingsSection(stringResource(R.string.settings_page_cloud)) { slots.extensions() }

        SettingsPage.LIBRARY -> LibraryCard(state, onOpen = onOpen, onRescan = actions.onRescan)

        // The download rows have their own state, and show only when there is a cloud storage.
        SettingsPage.DOWNLOADS -> slots.downloads()

        SettingsPage.PLAYBACK -> {
            PlaybackCard(state, actions, onOpen = onOpen)
            slots.sleep()
        }

        SettingsPage.APPEARANCE -> ThemeCard(state, actions)

        SettingsPage.DATA -> {
            // The backup rows have their own state, so a test of the other rows needs none of it.
            slots.backup()
            HistoryCard { onOpen(SettingsDialog.CLEAR_HISTORY) }
        }

        SettingsPage.STATS -> slots.stats()

        SettingsPage.ABOUT -> AboutCard(version, { onOpen(SettingsDialog.PRIVACY) }, actions.onOpenLicences)
    }
}

/** The app theme as a person reads it: "Auto", "Light" or "Night". */
@Composable
internal fun lookLabel(look: Look): String = when (look) {
    Look.FOLLOW_PHONE -> stringResource(R.string.settings_look_follow_phone)
    Look.LIGHT -> stringResource(R.string.settings_look_light)
    Look.DARK -> stringResource(R.string.settings_look_dark)
}

/** The loudness in the car as a person reads it. */
@Composable
internal fun carLoudnessLabel(loudness: CarLoudness): String = when (loudness) {
    CarLoudness.NORMAL -> stringResource(R.string.settings_car_loudness_normal)
    CarLoudness.LOUDER -> stringResource(R.string.settings_car_loudness_louder)
    CarLoudness.LOUDEST -> stringResource(R.string.settings_car_loudness_loudest)
}

/** The play count time as a person reads it: "5 seconds" or "Full song". */
@Composable
internal fun playCountLabel(time: PlayCountTime): String {
    val seconds = time.seconds ?: return stringResource(R.string.settings_play_count_full)
    return pluralStringResource(R.plurals.settings_seconds, seconds, seconds)
}

/** The fade time as a person reads it: "Off", "0.5 seconds" or "2 seconds". */
@Composable
internal fun fadeLabel(fadeMs: Int): String = when {
    fadeMs <= 0 -> stringResource(R.string.settings_fade_off)

    fadeMs % MS_PER_SECOND == 0 -> {
        val seconds = fadeMs / MS_PER_SECOND
        pluralStringResource(R.plurals.settings_seconds, seconds, seconds)
    }

    else -> stringResource(R.string.settings_fade_part_seconds, fadeMs / MS_PER_SECOND.toFloat())
}

/** The length as a person reads it: "Off", "30 seconds" or "2 minutes". */
@Composable
internal fun minTrackLabel(seconds: Int): String = when {
    seconds <= 0 -> stringResource(R.string.settings_min_track_off)

    seconds % SECONDS_PER_MINUTE == 0 -> {
        val minutes = seconds / SECONDS_PER_MINUTE
        pluralStringResource(R.plurals.settings_minutes, minutes, minutes)
    }

    else -> pluralStringResource(R.plurals.settings_seconds, seconds, seconds)
}

@Composable
internal fun scanText(state: ScanState): String = when (state) {
    ScanState.Idle -> stringResource(R.string.settings_rescan_text)

    // The total is 0 while the scan still reads the file list, so there is no count to show yet.
    is ScanState.Running -> if (state.total > 0) {
        stringResource(R.string.settings_rescan_progress, state.done, state.total)
    } else {
        stringResource(R.string.settings_rescan_running)
    }

    is ScanState.Finished -> when (val outcome = state.outcome) {
        is ScanOutcome.Success ->
            stringResource(R.string.settings_rescan_done, outcome.summary.added, outcome.summary.removed)

        is ScanOutcome.Failure -> when (outcome.reason) {
            ScanFailure.NO_PERMISSION -> stringResource(R.string.settings_rescan_no_permission)
            ScanFailure.STORAGE_UNAVAILABLE -> stringResource(R.string.settings_rescan_no_storage)
        }
    }
}

private const val SECONDS_PER_MINUTE = 60

private const val MS_PER_SECOND = 1_000
