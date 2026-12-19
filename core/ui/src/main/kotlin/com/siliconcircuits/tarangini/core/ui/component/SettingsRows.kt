/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.siliconcircuits.tarangini.core.ui.R
import com.siliconcircuits.tarangini.core.ui.theme.IconSize
import com.siliconcircuits.tarangini.core.ui.theme.Spacing

/**
 * One card of Settings: a [ContentCard] with room inside and the rows a little apart. A group of
 * settings stands in a [SettingsSection], which puts its title above the card.
 */
@Composable
fun SettingsCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    ContentCard(modifier) {
        Column(
            modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.gap),
            verticalArrangement = Arrangement.spacedBy(Spacing.small),
            content = content,
        )
    }
}

/**
 * A group of settings: its [title] in the accent above a [SettingsCard] that holds the rows. A screen
 * reader takes the title as a heading.
 */
@Composable
fun SettingsSection(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier) {
        Text(
            text = title,
            modifier = Modifier
                .padding(start = Spacing.medium, end = Spacing.medium, top = Spacing.small, bottom = Spacing.small)
                .semantics { heading() },
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.titleSmall,
        )
        SettingsCard(Modifier.fillMaxWidth(), content)
    }
}

/**
 * One setting: its name, a short [note] under it and its [value] at the end. A row that opens
 * something has an arrow, and its value is in the accent. A row with no [onClick] only shows
 * something.
 *
 * @param isFirst not used since the rows of a card have no lines between them; kept so callers
 *   that pass it still compile
 * @param isDanger true for a row that removes something, such as Clear play history: its name is
 *   in the danger colour and it has no arrow
 */
@Composable
@Suppress("UnusedParameter") // Kept for callers of the older list look, such as the S3 source module.
fun SettingsRow(
    title: String,
    note: String?,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    value: String? = null,
    isFirst: Boolean = false,
    isDanger: Boolean = false,
) {
    val tap = if (onClick == null) modifier else modifier.clickable(role = Role.Button, onClick = onClick)
    val hasArrow = onClick != null && !isDanger
    RowFrame(title, note, isDanger, tap, value, valueInAccent = onClick != null && !isDanger) {
        if (hasArrow) {
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                modifier = Modifier.size(IconSize.inline),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * A setting that is on or off. The whole row takes the tap and TalkBack hears it as a switch.
 *
 * @param isFirst not used, see [SettingsRow]
 */
@Composable
@Suppress("UnusedParameter") // Kept so it matches SettingsRow.
fun SettingsSwitchRow(
    title: String,
    note: String?,
    on: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    isFirst: Boolean = false,
) {
    val tap = modifier.toggleable(value = on, role = Role.Switch, onValueChange = onChange)
    RowFrame(title, note, isDanger = false, modifier = tap, stackEnd = true) { PillSwitch(on) }
}

/** The title and note of a row, with what the row has at its end: [end], and a [value] before it. */
@Composable
// The end slot is drawn in one place or the other, never both, and it keeps no state of its own.
@Suppress("ContentSlotReused")
private fun RowFrame(
    title: String,
    note: String?,
    isDanger: Boolean,
    modifier: Modifier = Modifier,
    value: String? = null,
    valueInAccent: Boolean = false,
    stackEnd: Boolean = false,
    end: @Composable RowScope.() -> Unit,
) {
    val colours = MaterialTheme.colorScheme
    // With a large font a value at the end leaves the name no room, so it goes under the name.
    val valueBelow = rowTextLines() > 1
    Row(
        modifier = modifier.heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
            Text(
                text = title,
                color = if (isDanger) colours.error else colours.onSurface,
                style = MaterialTheme.typography.bodyLarge,
            )
            note?.let {
                Text(it, color = colours.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
            if (valueBelow) value?.let { ValueText(it, valueInAccent) }
            // With a large font the switch goes under the text, so the text keeps the whole width.
            if (valueBelow && stackEnd) {
                Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) { end() }
            }
        }
        if (!(valueBelow && stackEnd)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!valueBelow) value?.let { ValueText(it, valueInAccent) }
                end()
            }
        }
    }
}

@Composable
private fun ValueText(text: String, inAccent: Boolean) {
    Text(
        text = text,
        color = if (inAccent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelLarge,
    )
}

/**
 * The one switch of the app: the Material switch, with a tick on the knob when it is on. It only
 * shows the state: the row around it takes the tap and tells TalkBack, with `Modifier.toggleable`
 * and `Role.Switch`.
 */
@Composable
fun PillSwitch(on: Boolean, modifier: Modifier = Modifier) {
    Switch(
        checked = on,
        onCheckedChange = null,
        modifier = modifier.clearAndSetSemantics {},
        thumbContent = if (on) {
            {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize),
                )
            }
        } else {
            null
        },
    )
}
