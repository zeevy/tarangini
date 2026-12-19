/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.siliconcircuits.tarangini.core.ui.R
import com.siliconcircuits.tarangini.core.ui.theme.AppText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * A question or a short form that comes up from the bottom of the screen. It takes the place of
 * [ThemedAlertDialog] where the answer is easy to reach with a thumb. It has the same parts: a title,
 * a body, a dismiss button at the left and the confirm button (and [extra]) at the right. The body
 * scrolls when it is taller than the sheet.
 *
 * @param onDismiss called after the sheet has slid away: for Back, a tap outside, a swipe down and
 *   the dismiss button
 * @param confirm the main button, or null for a sheet that only shows something. It does not close
 *   the sheet by itself
 * @param dismissLabel the words on the dismiss button, or null for none
 * @param destructive true to paint the confirm button in the danger colour
 * @param subtitle one short line under the title, or null for none
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemedBottomSheet(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    confirm: DialogAction? = null,
    dismissLabel: String? = stringResource(R.string.action_cancel),
    destructive: Boolean = false,
    extra: DialogAction? = null,
    subtitle: String? = null,
    body: @Composable (close: (() -> Unit) -> Unit) -> Unit,
) {
    // The sheet opens fully, so the buttons are in view on a small screen and at a large font.
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close = slideAway(state, scope, onDismiss)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp),
        ) {
            Text(title, modifier = Modifier.semantics { heading() }, style = AppText.dialogTitle)
            subtitle?.let { Text(it, modifier = Modifier.padding(top = 4.dp), style = AppText.note) }
            Column(Modifier.weight(1f, fill = false).padding(top = 16.dp)) { body { then -> close(then) } }
            Row(
                Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (dismissLabel != null) {
                    TextButton(onClick = { close {} }) { Text(dismissLabel) }
                }
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) {
                    extra?.let { DialogButton(it, it.destructive) }
                    if (confirm != null) DialogButton(confirm, destructive || confirm.destructive)
                }
            }
        }
    }
}

/**
 * A sheet that asks for one of a few choices, such as the shortest track. It takes the place of
 * [ChoiceDialog]: each line has a radio mark, the line that is on is read out as selected, and a tap
 * on a line calls [onPick] and slides the sheet away.
 *
 * @param selected the key that is on now, or null when none is
 * @param subtitle one short line under the title, or null for none
 */
@Composable
fun <T> ChoiceSheet(
    title: String,
    options: List<ChoiceOption<T>>,
    selected: T?,
    onPick: (T) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    ThemedBottomSheet(title = title, onDismiss = onDismiss, modifier = modifier, subtitle = subtitle) { close ->
        Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
            options.forEach { option ->
                val picked = option.key == selected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = LINE_HEIGHT)
                        .selectable(
                            selected = picked,
                            role = Role.RadioButton,
                            onClick = {
                                onPick(option.key)
                                close {}
                            },
                        )
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // The row takes the tap, so the radio mark only shows the state.
                    RadioButton(selected = picked, onClick = null)
                    Text(option.label, style = AppText.rowTitle.copy(fontWeight = FontWeight.SemiBold))
                }
            }
        }
    }
}

private val LINE_HEIGHT = 48.dp

/** Slides the sheet away, then calls [onDismiss] and `then`. */
@OptIn(ExperimentalMaterial3Api::class)
private fun slideAway(state: SheetState, scope: CoroutineScope, onDismiss: () -> Unit): (() -> Unit) -> Unit = { then ->
    scope.launch { state.hide() }.invokeOnCompletion {
        onDismiss()
        then()
    }
}
