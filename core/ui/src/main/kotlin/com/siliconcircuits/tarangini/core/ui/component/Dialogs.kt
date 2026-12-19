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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.siliconcircuits.tarangini.core.ui.R
import com.siliconcircuits.tarangini.core.ui.theme.AppText

/**
 * The confirm button of a [ThemedAlertDialog].
 *
 * @property label the words on the button
 * @property onClick what the button does; the dialog does not close by itself
 * @property enabled false while the answer is not ready, such as an empty name
 */
@Immutable
class DialogAction(
    val label: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
    val destructive: Boolean = false,
)

/**
 * The one alert dialog of the app. It is the Material dialog on the colour of the cards, with the
 * width of [dialogWidth]. The way out is always at the left, in the dismiss slot of Material; the
 * confirm button is at the right, in the accent, or in the danger colour when [destructive] is true
 * (for an action that removes something).
 *
 * @param onDismiss called for Back, a tap outside and the dismiss button
 * @param confirm the main button, or null for a dialog that only shows something
 * @param dismissLabel the words on the dismiss button: "Cancel" by default. A dialog that only shows
 *   something has [confirm] "Done" and no dismiss button, so it passes null
 * @param destructive true to paint the confirm button in the danger colour
 * @param text the body. A long list in it may scroll; the body takes the room that is left
 */
@Composable
fun ThemedAlertDialog(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    confirm: DialogAction? = null,
    dismissLabel: String? = stringResource(R.string.action_cancel),
    destructive: Boolean = false,
    extra: DialogAction? = null,
    text: @Composable () -> Unit,
) {
    AlertDialog(
        modifier = modifier.dialogWidth(),
        properties = WideDialog,
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = { Text(title, modifier = Modifier.semantics { heading() }, style = AppText.dialogTitle) },
        text = text,
        confirmButton = {
            // [extra] sits before the confirm action, in the same row.
            Row {
                extra?.let { DialogButton(it, it.destructive) }
                if (confirm != null) DialogButton(confirm, destructive || confirm.destructive)
            }
        },
        dismissButton = dismissLabel?.let { label -> { TextButton(onClick = onDismiss) { Text(label) } } },
    )
}

// A text button of a dialog or a sheet, red when it removes something.
@Composable
internal fun DialogButton(action: DialogAction, destructive: Boolean) {
    val colour = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    TextButton(
        onClick = action.onClick,
        enabled = action.enabled,
        colors = ButtonDefaults.textButtonColors(contentColor = colour),
    ) { Text(action.label) }
}

/**
 * One line of a [ChoiceDialog].
 *
 * @property key what [ChoiceDialog] hands back when the line is picked
 * @property label the words of the line
 */
@Immutable
class ChoiceOption<out T>(val key: T, val label: String)

/**
 * A dialog that asks for one of a few choices, such as the speed or the sleep timer. Each line has a
 * radio mark, and the line that is on is marked and read out as selected. The only button is Cancel,
 * in the dismiss slot. A tap on a line calls [onPick] and then closes the dialog through [onDismiss].
 *
 * @param selected the key that is on now, or null when none is
 */
@Composable
fun <T> ChoiceDialog(
    title: String,
    options: List<ChoiceOption<T>>,
    selected: T?,
    onPick: (T) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ThemedAlertDialog(title = title, onDismiss = onDismiss, modifier = modifier) {
        // The body of Material's dialog takes the room that is left (weight 1, no fill), so a long list scrolls.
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
                                onDismiss()
                            },
                        )
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // The row takes the tap, so the radio mark only shows the state.
                    RadioButton(selected = picked, onClick = null)
                    Text(option.label, style = AppText.rowTitle)
                }
            }
        }
    }
}

private val LINE_HEIGHT = 48.dp
