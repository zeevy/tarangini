/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.settings.downloads

import android.text.format.Formatter
import androidx.annotation.StringRes
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.siliconcircuits.tarangini.core.ui.component.DialogAction
import com.siliconcircuits.tarangini.core.ui.component.LocalAppMessages
import com.siliconcircuits.tarangini.core.ui.component.SettingsRow
import com.siliconcircuits.tarangini.core.ui.component.SettingsSection
import com.siliconcircuits.tarangini.core.ui.component.SettingsSwitchRow
import com.siliconcircuits.tarangini.core.ui.component.ThemedBottomSheet
import com.siliconcircuits.tarangini.feature.settings.R
import kotlinx.coroutines.flow.Flow

/** The Downloads group of Settings. A phone with no cloud storage has nothing to download and sees no group. */
@Composable
internal fun DownloadsSection(viewModel: DownloadsViewModel = hiltViewModel()) {
    if (!viewModel.isAvailable) return
    val state by viewModel.state.collectAsStateWithLifecycle()
    DownloadsMessages(viewModel.removed, R.string.message_downloads_removed)
    DownloadsMessages(viewModel.playedRemoved, R.string.message_played_removed)
    val actions = remember(viewModel) {
        DownloadsActions(
            onSetWifiOnly = viewModel::setWifiOnly,
            onRemoveAll = viewModel::removeAll,
            onSetKeepPlayed = viewModel::setKeepPlayed,
            onRemovePlayed = viewModel::removePlayed,
        )
    }
    DownloadsContent(state, actions)
}

/** What the person can do in the Downloads group. */
internal class DownloadsActions(
    val onSetWifiOnly: (Boolean) -> Unit,
    val onRemoveAll: () -> Unit,
    val onSetKeepPlayed: (Boolean) -> Unit,
    val onRemovePlayed: () -> Unit,
)

/** Shows [message] as a message of the shell each time [removed] fires. */
@Composable
internal fun DownloadsMessages(removed: Flow<Unit>, @StringRes message: Int) {
    val messages = LocalAppMessages.current
    val text = stringResource(message)
    LaunchedEffect(removed, messages, text) { removed.collect { messages.show(text) } }
}

/**
 * The Wi-Fi switch and the row that removes every download, then the switch that keeps played songs
 * and the row that removes them. Each remove row says the space its songs take.
 */
@Composable
internal fun DownloadsContent(state: DownloadsUiState, actions: DownloadsActions) {
    var asking by rememberSaveable { mutableStateOf(Asking.NOTHING) }
    SettingsSection(stringResource(R.string.settings_downloads)) {
        SettingsSwitchRow(
            title = stringResource(R.string.settings_downloads_wifi),
            note = stringResource(R.string.settings_downloads_wifi_text),
            on = state.wifiOnly,
            onChange = actions.onSetWifiOnly,
        )
        RemoveRow(
            R.string.settings_downloads_remove,
            R.string.settings_downloads_remove_text,
            state.usedBytes,
        ) { asking = Asking.DOWNLOADS }
        SettingsSwitchRow(
            title = stringResource(R.string.settings_played_keep),
            note = stringResource(R.string.settings_played_keep_text),
            on = state.keepPlayed,
            onChange = actions.onSetKeepPlayed,
        )
        RemoveRow(
            R.string.settings_played_remove,
            R.string.settings_downloads_remove_text,
            state.playedBytes,
        ) { asking = Asking.PLAYED }
    }
    val close = { asking = Asking.NOTHING }
    when (asking) {
        Asking.DOWNLOADS -> RemoveQuestion(
            R.string.settings_downloads_remove,
            R.string.settings_downloads_remove_question,
            actions.onRemoveAll,
            close,
        )

        Asking.PLAYED -> RemoveQuestion(
            R.string.settings_played_remove,
            R.string.settings_played_remove_question,
            actions.onRemovePlayed,
            close,
        )

        Asking.NOTHING -> Unit
    }
}

/** Which removal is being asked about. */
private enum class Asking { NOTHING, DOWNLOADS, PLAYED }

/** A row that removes songs, with the space they take. */
@Composable
private fun RemoveRow(@StringRes title: Int, @StringRes note: Int, usedBytes: Long, onAsk: () -> Unit) {
    SettingsRow(
        title = stringResource(title),
        note = stringResource(note),
        // With no song there is nothing to remove, so the row cannot be tapped.
        onClick = onAsk.takeIf { usedBytes > 0 },
        value = Formatter.formatShortFileSize(LocalContext.current, usedBytes),
        isDanger = true,
    )
}

/** Removing songs from the phone cannot be undone without the network, so it asks first. */
@Composable
private fun RemoveQuestion(
    @StringRes title: Int,
    @StringRes question: Int,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    ThemedBottomSheet(
        title = stringResource(title),
        onDismiss = onDismiss,
        confirm = DialogAction(stringResource(R.string.settings_downloads_remove_confirm), onClick = {
            onDismiss()
            onRemove()
        }),
        destructive = true,
    ) { Text(stringResource(question)) }
}
