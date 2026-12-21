/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.settings

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.siliconcircuits.tarangini.core.domain.audio.CarLoudness
import com.siliconcircuits.tarangini.core.domain.playback.PlayCountTime
import com.siliconcircuits.tarangini.core.ui.component.ChoiceOption
import com.siliconcircuits.tarangini.core.ui.component.ChoiceSheet
import com.siliconcircuits.tarangini.core.ui.component.DialogAction
import com.siliconcircuits.tarangini.core.ui.component.ThemedBottomSheet
import com.siliconcircuits.tarangini.core.ui.theme.AppText

/** Every folder that holds audio, with a tick on the hidden ones. A tap changes one folder at once. */
@Composable
internal fun FoldersDialog(
    folders: List<String>,
    hidden: Set<String>,
    onHide: (path: String, hide: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    // A folder that was hidden and holds no song row any more can still be shown again from here.
    val all = (folders + hidden).distinct().sortedBy { it.lowercase() }
    ThemedBottomSheet(
        title = stringResource(R.string.settings_hidden_folders),
        onDismiss = onDismiss,
        confirm = DialogAction(stringResource(R.string.settings_done), onDismiss),
        dismissLabel = null,
    ) {
        if (all.isEmpty()) {
            Text(stringResource(R.string.settings_no_folders))
        } else {
            // The dialog gives the list the room that is left, so a long list scrolls.
            LazyColumn {
                items(items = all, key = { it }) { path ->
                    // A folder inside a hidden folder is hidden with it, and only that folder can show it again.
                    val insideHidden = hidden.any { path.startsWith("$it/") }
                    val isHidden = path in hidden || insideHidden
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(folderLabel(path)) },
                        // The whole row is the switch. The box only shows the state.
                        trailingContent = {
                            Checkbox(checked = isHidden, onCheckedChange = null, enabled = !insideHidden)
                        },
                        modifier = Modifier.toggleable(
                            value = isHidden,
                            enabled = !insideHidden,
                            role = Role.Checkbox,
                            onValueChange = { onHide(path, it) },
                        ),
                    )
                }
            }
        }
    }
}

/** The shortest track that is kept. A value saved by an older version that is not a choice is listed too. */
@Composable
internal fun MinTrackDialog(seconds: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) = ChoiceSheet(
    title = stringResource(R.string.settings_min_track),
    options = (MIN_TRACK_CHOICES + seconds).distinct().sorted().map { ChoiceOption(it, minTrackLabel(it)) },
    selected = seconds,
    onPick = onPick,
    onDismiss = onDismiss,
)

/** The fade time before and after a pause or a song change. */
@Composable
internal fun FadeDialog(fadeMs: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) = ChoiceSheet(
    title = stringResource(R.string.settings_fade),
    options = (FADE_CHOICES_MS + fadeMs).distinct().sorted().map { ChoiceOption(it, fadeLabel(it)) },
    selected = fadeMs,
    onPick = onPick,
    onDismiss = onDismiss,
)

/** How loud the app is while the phone is connected to a car. */
@Composable
internal fun CarLoudnessDialog(loudness: CarLoudness, onPick: (CarLoudness) -> Unit, onDismiss: () -> Unit) =
    ChoiceSheet(
        title = stringResource(R.string.settings_car_loudness),
        options = CarLoudness.entries.map { ChoiceOption(it, carLoudnessLabel(it)) },
        selected = loudness,
        onPick = onPick,
        onDismiss = onDismiss,
    )

/** How much of a song must be heard before it counts as played. */
@Composable
internal fun PlayCountDialog(time: PlayCountTime, onPick: (PlayCountTime) -> Unit, onDismiss: () -> Unit) = ChoiceSheet(
    title = stringResource(R.string.settings_play_count),
    options = PlayCountTime.entries.map { ChoiceOption(it, playCountLabel(it)) },
    selected = time,
    onPick = onPick,
    onDismiss = onDismiss,
)

/** The history cannot be brought back, so clearing it asks first. */
@Composable
internal fun ClearHistoryDialog(onClear: () -> Unit, onDismiss: () -> Unit) {
    ThemedBottomSheet(
        title = stringResource(R.string.settings_clear_history),
        onDismiss = onDismiss,
        confirm = DialogAction(stringResource(R.string.settings_clear_history_confirm), onClick = {
            onDismiss()
            onClear()
        }),
        destructive = true,
    ) { Text(stringResource(R.string.settings_clear_history_question)) }
}

/** The privacy policy, kept in the app so it can be read with no network and no account. */
@Composable
internal fun PrivacyDialog(onDismiss: () -> Unit) {
    ThemedBottomSheet(
        title = stringResource(R.string.settings_privacy),
        onDismiss = onDismiss,
        dismissLabel = stringResource(R.string.settings_done),
    ) {
        Text(
            stringResource(R.string.settings_privacy_policy),
            modifier = Modifier.verticalScroll(rememberScrollState()),
            style = AppText.note,
        )
    }
}

/** The path as a person knows it: without the name the system gives the built-in storage. */
internal fun folderLabel(path: String): String = path.removePrefix(BUILT_IN_STORAGE).ifEmpty { path }

private const val BUILT_IN_STORAGE = "external_primary/"
private val MIN_TRACK_CHOICES = listOf(0, 15, 30, 60, 120)
private val FADE_CHOICES_MS = listOf(0, 500, 1_000, 2_000, 3_000, 5_000)
