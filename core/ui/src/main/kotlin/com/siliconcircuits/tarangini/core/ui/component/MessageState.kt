/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.siliconcircuits.tarangini.core.ui.theme.AppText
import com.siliconcircuits.tarangini.core.ui.theme.IconSize
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.core.ui.theme.Touch

/**
 * A screen body that has nothing to list and says why: a picture in a round tile, a [title], a
 * [text], a main button and any number of quiet ones. It is for empty states, errors and a missing
 * permission. It scrolls, so a large font on a small screen still shows the buttons.
 *
 * @param icon a picture above the title. It is decoration and is not read out
 * @param actionLabel the text of the main button, or null for no button
 * @param secondary the quiet buttons under the main one, in this order
 */
@Composable
fun MessageState(
    title: String,
    text: String,
    modifier: Modifier = Modifier,
    icon: Painter? = null,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
    secondary: List<MessageAction> = emptyList(),
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.large),
        verticalArrangement = Arrangement.spacedBy(Spacing.medium, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (icon != null) {
            Box(
                Modifier.size(TILE).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = icon,
                    contentDescription = null,
                    modifier = Modifier.size(IconSize.emptyState),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
        Text(
            text = title,
            color = MaterialTheme.colorScheme.onSurface,
            style = AppText.messageTitle,
            textAlign = TextAlign.Center,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        val button = Modifier.widthIn(max = BUTTON_WIDTH).fillMaxWidth().heightIn(min = Touch.target)
        if (actionLabel != null) {
            Button(onClick = onAction, modifier = button) { Text(actionLabel, textAlign = TextAlign.Center) }
        }
        secondary.forEach { action ->
            OutlinedButton(onClick = action.onClick, modifier = button) {
                Text(action.label, textAlign = TextAlign.Center)
            }
        }
    }
}

/** A quiet button of [MessageState]: its text and what a tap does. */
class MessageAction(val label: String, val onClick: () -> Unit)

private val TILE = 72.dp
private val BUTTON_WIDTH = 320.dp
