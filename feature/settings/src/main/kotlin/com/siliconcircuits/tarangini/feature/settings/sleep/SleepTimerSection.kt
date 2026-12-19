/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.settings.sleep

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.siliconcircuits.tarangini.core.domain.model.SleepState
import com.siliconcircuits.tarangini.core.ui.component.ChoiceOption
import com.siliconcircuits.tarangini.core.ui.component.ChoiceSheet
import com.siliconcircuits.tarangini.core.ui.component.SettingsCard
import com.siliconcircuits.tarangini.core.ui.component.SettingsRow
import com.siliconcircuits.tarangini.feature.settings.R
import kotlin.math.ceil

/** The Sleep timer card of Settings, joined to the timer of the player. */
@Composable
internal fun SleepTimerSection(viewModel: SleepTimerViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SleepTimerCard(state, viewModel::choose)
}

/** The card with the sleep timer row, for a [state] of the timer. */
@Composable
internal fun SleepTimerCard(state: SleepState, onChoose: (SleepChoice) -> Unit) {
    SettingsCard { SleepTimerContent(state, onChoose) }
}

/**
 * One row that says what the timer does. A tap opens a sheet from the bottom with the choices. The
 * row says the time left when a timer runs for a time that is no choice, such as one set from the player.
 */
@Composable
@Suppress("UnusedReceiverParameter") // Kept in the column of the card, as every settings row is.
internal fun ColumnScope.SleepTimerContent(state: SleepState, onChoose: (SleepChoice) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val picked = choiceOf(state)
    SettingsRow(
        title = stringResource(R.string.settings_sleep),
        note = picked?.let { sleepLabel(it) } ?: sleepLeft(state),
        onClick = { open = true },
    )
    if (open) {
        ChoiceSheet(
            title = stringResource(R.string.settings_sleep),
            subtitle = stringResource(R.string.settings_sleep_text),
            options = SLEEP_CHOICES.map { ChoiceOption(it, sleepLabel(it)) },
            selected = picked,
            onPick = onChoose,
            onDismiss = { open = false },
        )
    }
}

@Composable
private fun sleepLabel(choice: SleepChoice): String = when (choice) {
    SleepChoice.Off -> stringResource(R.string.settings_sleep_off)
    is SleepChoice.After -> pluralStringResource(R.plurals.settings_sleep_minutes, choice.minutes, choice.minutes)
    SleepChoice.EndOfSong -> stringResource(R.string.settings_sleep_end)
}

@Composable
private fun sleepLeft(state: SleepState): String {
    val leftMs = (state as? SleepState.Timed)?.leftMs ?: 0L
    return stringResource(R.string.settings_sleep_left, ceil(leftMs / MS_PER_MINUTE).toInt())
}

private const val MS_PER_MINUTE = 60_000.0
