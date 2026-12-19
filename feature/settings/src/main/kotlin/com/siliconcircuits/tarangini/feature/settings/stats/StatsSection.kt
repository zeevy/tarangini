/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.settings.stats

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.siliconcircuits.tarangini.core.domain.stats.StatsReport
import com.siliconcircuits.tarangini.core.ui.component.DialogAction
import com.siliconcircuits.tarangini.core.ui.component.LocalAppMessages
import com.siliconcircuits.tarangini.core.ui.component.SettingsRow
import com.siliconcircuits.tarangini.core.ui.component.SettingsSection
import com.siliconcircuits.tarangini.core.ui.component.ThemedBottomSheet
import com.siliconcircuits.tarangini.feature.settings.R

/** The Your stats page of Settings. */
@Composable
internal fun StatsSection(viewModel: StatsViewModel = hiltViewModel()) {
    val report by viewModel.report.collectAsStateWithLifecycle()
    val messages = LocalAppMessages.current
    val done = stringResource(R.string.stats_reset_data_done)
    LaunchedEffect(viewModel, messages, done) { viewModel.dataReset.collect { messages.show(done) } }
    var asking by rememberSaveable { mutableStateOf(false) }
    StatsPage(report) { asking = true }
    if (asking) {
        ThemedBottomSheet(
            title = stringResource(R.string.stats_reset_data),
            onDismiss = { asking = false },
            confirm = DialogAction(stringResource(R.string.stats_reset_data_confirm), onClick = {
                asking = false
                viewModel.resetDataCounters()
            }),
            destructive = true,
        ) { Text(stringResource(R.string.stats_reset_data_question)) }
    }
}

/**
 * The numbers, or one row of text while they are read. The page is inside the scrolling column of
 * Settings, so the waiting text is a row and not a full screen message, which scrolls on its own.
 */
@Composable
internal fun StatsPage(report: StatsReport?, onResetData: () -> Unit) {
    if (report == null) {
        SettingsSection(stringResource(R.string.settings_page_stats)) {
            SettingsRow(
                title = stringResource(R.string.stats_loading),
                note = stringResource(R.string.stats_loading_text),
                onClick = null,
            )
        }
    } else {
        StatsContent(report, onResetData)
    }
}
