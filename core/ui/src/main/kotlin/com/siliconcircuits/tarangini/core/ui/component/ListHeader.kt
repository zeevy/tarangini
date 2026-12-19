/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.siliconcircuits.tarangini.core.ui.theme.AppText
import com.siliconcircuits.tarangini.core.ui.theme.Spacing

/**
 * The header of a list: the [title] (left out when it is empty) with a quieter [sub] (such as
 * "7 songs · 47 min") and plain icon buttons at the right. With a title the [sub] stands at the
 * right; with none it starts the line. The last button lines up with the menu column of the rows below.
 */
@Composable
fun ListHeader(
    title: String,
    sub: String,
    modifier: Modifier = Modifier,
    subMaxLines: Int = 1,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colours = MaterialTheme.colorScheme
    Row(
        modifier = modifier.heightIn(min = 48.dp).padding(start = Spacing.medium, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.gap),
    ) {
        if (title.isNotEmpty()) {
            Text(
                text = title,
                style = AppText.sectionTitle,
                color = colours.onSurface,
                maxLines = 1,
            )
        }
        Text(
            text = sub,
            modifier = Modifier.weight(1f),
            style = if (title.isEmpty()) MaterialTheme.typography.labelLarge else AppText.note,
            color = colours.onSurfaceVariant,
            textAlign = if (title.isEmpty()) TextAlign.Start else TextAlign.End,
            maxLines = subMaxLines,
            overflow = TextOverflow.Ellipsis,
        )
        actions()
    }
}
