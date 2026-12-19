/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

@file:Suppress("MatchingDeclarationName") // The file is named for its composable, ChoiceRow.

package com.siliconcircuits.tarangini.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.siliconcircuits.tarangini.core.ui.R as UiR
import com.siliconcircuits.tarangini.core.ui.component.rowTextLines
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.core.ui.theme.Touch

/**
 * One choice of a [ChoiceRow].
 *
 * @property key what the row hands back when the choice is picked
 * @property label the short text on the button
 * @property description what a screen reader says; the label when empty
 */
@Immutable
internal class ChoiceOption<out T>(val key: T, val label: String, val description: String = label)

/**
 * Choose one of a few short options. They share one row of segmented buttons. When the row is too
 * narrow for the labels, or the font is large, the options wrap to chips so no label is cut.
 *
 * @param selected the picked option, or null when none of them is
 * @param minSegment the width one segment needs before the options wrap to chips
 * @param showCheck true to show a tick on the picked segment; it needs room, so a narrow row leaves it out
 */
@Composable
@OptIn(ExperimentalLayoutApi::class) // FlowRow is the one layout that wraps chips to the next line.
internal fun <T> ChoiceRow(
    options: List<ChoiceOption<T>>,
    selected: T?,
    onSelect: (T) -> Unit,
    groupLabel: String,
    minSegment: Dp,
    modifier: Modifier = Modifier,
    showCheck: Boolean = true,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val fits = rowTextLines() == 1 && maxWidth >= minSegment * options.size
        if (fits) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().semantics { contentDescription = groupLabel }) {
                options.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = option.key == selected,
                        onClick = { onSelect(option.key) },
                        shape = SegmentedButtonDefaults.itemShape(index, options.size),
                        modifier = Modifier
                            .heightIn(min = Touch.target)
                            .semantics { contentDescription = option.description },
                        icon = { if (showCheck) SegmentedButtonDefaults.Icon(option.key == selected) },
                        label = { Text(option.label, maxLines = 1) },
                    )
                }
            }
        } else {
            FlowRow(
                modifier = Modifier.fillMaxWidth().selectableGroup().semantics { contentDescription = groupLabel },
                horizontalArrangement = Arrangement.spacedBy(Spacing.small),
            ) {
                options.forEach { option ->
                    val on = option.key == selected
                    FilterChip(
                        selected = on,
                        onClick = { onSelect(option.key) },
                        label = { Text(option.label, maxLines = 1) },
                        modifier = Modifier.semantics { contentDescription = option.description },
                        leadingIcon = if (on) {
                            {
                                Icon(
                                    painter = painterResource(UiR.drawable.ic_check),
                                    contentDescription = null,
                                    modifier = Modifier.size(FilterChipIcon),
                                )
                            }
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }
}

private val FilterChipIcon = FilterChipDefaults.IconSize
