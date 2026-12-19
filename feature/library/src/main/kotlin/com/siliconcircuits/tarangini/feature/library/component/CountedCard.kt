/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.core.ui.component.ContentCard
import com.siliconcircuits.tarangini.core.ui.component.rowTextLines
import com.siliconcircuits.tarangini.core.ui.theme.Spacing

/**
 * A list as the Library shows it: a line with the [count] at the start and the [tools] at the end,
 * then the rows on a [ContentCard]. With [top] false the line is left out, as for a list that is empty.
 * The card takes the height that is left, so a list scrolls inside it.
 */
@Composable
internal fun CountedCard(
    count: String,
    modifier: Modifier = Modifier,
    top: Boolean = true,
    tools: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier) {
        if (top) CountLine(count, tools = tools)
        ContentCard(Modifier.weight(1f).fillMaxWidth(), content = content)
    }
}

/**
 * The line above a card of rows: a [count] in bold and the [tools] at its end. With a large font the
 * tools go under the count, so neither is cut.
 */
@Composable
@OptIn(ExperimentalLayoutApi::class) // FlowRow puts the tools under the count when the line is too narrow.
internal fun CountLine(count: String, modifier: Modifier = Modifier, tools: @Composable RowScope.() -> Unit = {}) {
    FlowRow(
        modifier = modifier.fillMaxWidth().heightIn(min = LINE_HEIGHT).padding(horizontal = Spacing.small),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.Center,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        CountText(count, Modifier.padding(vertical = Spacing.small))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) { tools() }
    }
}

@Composable
private fun CountText(count: String, modifier: Modifier = Modifier) {
    Text(
        text = count,
        modifier = modifier,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = rowTextLines(),
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * The chip that shows the order of a list ("A-Z") and opens the choice. A screen reader says
 * [description] and the order.
 */
@Composable
internal fun SortChip(order: String, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    AssistChip(
        onClick = onClick,
        label = { Text(order, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        modifier = modifier.semantics {
            contentDescription = description
            stateDescription = order
        },
        leadingIcon = { Icon(painterResource(CoreUiR.drawable.ic_sort), contentDescription = null) },
    )
}

private val LINE_HEIGHT = 48.dp
