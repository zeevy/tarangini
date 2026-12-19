/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.navigation

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** The bottom bar: one item per tab, with [selected] marked by a pill behind its icon. */
@Composable
internal fun TaranginiBottomBar(
    selected: TopLevelDestination?,
    onSelect: (TopLevelDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colours = MaterialTheme.colorScheme
    NavigationBar(modifier = modifier, containerColor = colours.surfaceContainerLowest) {
        TopLevelDestination.entries.forEach { destination ->
            NavigationBarItem(
                selected = destination == selected,
                onClick = { onSelect(destination) },
                icon = { TabIcon(destination) },
                label = { TabLabel(destination) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = colours.onSecondaryContainer,
                    selectedTextColor = colours.onSurface,
                    indicatorColor = colours.secondaryContainer,
                    unselectedIconColor = colours.onSurfaceVariant,
                    unselectedTextColor = colours.onSurfaceVariant,
                ),
            )
        }
    }
}
