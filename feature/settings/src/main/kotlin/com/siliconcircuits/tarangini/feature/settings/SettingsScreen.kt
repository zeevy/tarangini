/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.siliconcircuits.tarangini.core.ui.component.LocalAppMessages
import com.siliconcircuits.tarangini.core.ui.component.ScreenHeader
import com.siliconcircuits.tarangini.core.ui.extension.SettingsExtension
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.feature.settings.backup.BackupSection
import com.siliconcircuits.tarangini.feature.settings.downloads.DownloadsSection
import com.siliconcircuits.tarangini.feature.settings.sleep.SleepTimerSection
import com.siliconcircuits.tarangini.feature.settings.stats.StatsSection
import kotlinx.coroutines.flow.Flow

/**
 * The frame of Settings: the ground, a header with a back button and the [title], and the groups
 * below. The title is "Settings" on the home and the name of the page on a page.
 * What is in the cards is given by the caller, so the frame can be shown where the settings store is
 * not there, as in a test of the app shell.
 */
@Composable
internal fun SettingsScreen(
    title: String,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .windowInsetsPadding(WindowInsets.statusBars)
            // Settings has no bottom bar and no mini player, so it keeps clear of the gesture bar itself.
            .navigationBarsPadding()
            .padding(horizontal = Spacing.screenMargin),
    ) {
        ScreenHeader(title, onBack = onBackClick)
        Box(Modifier.weight(1f).fillMaxWidth().padding(top = Spacing.small)) { content() }
    }
}

/**
 * What Settings lists. The app puts it into the frame of Settings.
 *
 * @param page the page to show, or null for the home
 * @param onOpenPage opens the page of a row of the home
 * @param onOpenLicences opens the open source licences screen
 * @param extensions the parts other modules add, in the order they are shown
 */
@Composable
fun SettingsSections(
    page: SettingsPage?,
    onOpenPage: (SettingsPage) -> Unit,
    onOpenLicences: () -> Unit,
    onOpenCarMode: () -> Unit,
    modifier: Modifier = Modifier,
    extensions: List<SettingsExtension> = emptyList(),
) {
    LoadedSettings(page, onOpenPage, onOpenLicences, onOpenCarMode, extensions, modifier)
}

/**
 * Shows each of [events] as a message of the shell, so Settings tells its result the way every
 * other screen does.
 */
@Composable
internal fun SettingsMessages(events: Flow<SettingsEvent>) {
    val messages = LocalAppMessages.current
    val historyCleared = stringResource(R.string.message_history_cleared)
    val libraryScanned = stringResource(R.string.message_library_scanned)
    LaunchedEffect(events, messages, historyCleared, libraryScanned) {
        events.collect { event ->
            messages.show(
                when (event) {
                    SettingsEvent.HISTORY_CLEARED -> historyCleared
                    SettingsEvent.LIBRARY_SCANNED -> libraryScanned
                },
            )
        }
    }
}

@Composable
private fun LoadedSettings(
    page: SettingsPage?,
    onOpenPage: (SettingsPage) -> Unit,
    onOpenLicences: () -> Unit,
    onOpenCarMode: () -> Unit,
    extensions: List<SettingsExtension>,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SettingsMessages(viewModel.events)
    val context = LocalContext.current
    val version = remember(context) {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
    }
    val actions = remember(viewModel, onOpenLicences, onOpenCarMode) {
        SettingsActions(
            onSetLook = viewModel::setLook,
            onOpenCarMode = onOpenCarMode,
            onSetDynamicColour = { on -> viewModel.changeTheme { setDynamicColour(on) } },
            onSetFullScreen = { on -> viewModel.changeTheme { setFullScreen(on) } },
            onSetMinTrackSeconds = viewModel::setMinTrackSeconds,
            onSetFolderHidden = viewModel::setFolderHidden,
            onRescan = viewModel::rescan,
            onClearHistory = viewModel::clearHistory,
            onSetLevelling = viewModel::setLevelling,
            onSetFadeMs = viewModel::setFadeMs,
            onSetCarLoudness = { picked -> viewModel.changeSound { carLoudness.setCarLoudness(picked) } },
            onOpenLicences = onOpenLicences,
            onSetPlayCountTime = { time -> viewModel.changeSound { playCount.setPlayCountTime(time) } },
        )
    }
    SettingsContent(
        state,
        version,
        actions,
        modifier,
        page = page,
        hasCloud = extensions.isNotEmpty(),
        onOpenPage = onOpenPage,
        extensions = { extensions.forEach { it.Rows() } },
        sleep = { SleepTimerSection() },
        backup = { BackupSection() },
        downloads = { DownloadsSection() },
        stats = { StatsSection() },
    )
}
