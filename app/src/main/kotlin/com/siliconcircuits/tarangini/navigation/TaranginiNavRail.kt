/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.siliconcircuits.tarangini.R
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.core.ui.theme.Touch

/**
 * The tabs on a wide window: a rail at the left edge in place of the bottom bar, so the
 * screens keep their full height. The mark of the app is at the top and Settings at the bottom.
 */
@Composable
internal fun TaranginiNavRail(
    selected: TopLevelDestination?,
    onSelect: (TopLevelDestination) -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colours = MaterialTheme.colorScheme
    NavigationRail(modifier = modifier, containerColor = colours.surfaceContainerLowest) {
        // The Material rail has only a smallest width, so the content sets the width.
        BoxWithConstraints(Modifier.width(RailWidth).weight(1f)) {
            // A low window, as a phone on its side, has no room for the mark, and with a large font
            // the tabs may not fit: then the rail scrolls.
            val low = maxHeight < LowRail
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (low) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                    .padding(vertical = Spacing.small),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.small),
            ) {
                if (!low) AppMark()
                // The tabs sit in the middle of the rail, where a thumb reaches them on a tablet held in two hands.
                Column(
                    modifier = (if (low) Modifier else Modifier.weight(1f)).fillMaxWidth().selectableGroup(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Spacing.gap, Alignment.CenterVertically),
                ) {
                    TopLevelDestination.entries.forEach { destination ->
                        NavigationRailItem(
                            selected = destination == selected,
                            onClick = { onSelect(destination) },
                            icon = { TabIcon(destination) },
                            label = { TabLabel(destination) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = colours.onSecondaryContainer,
                                selectedTextColor = colours.onSurface,
                                indicatorColor = colours.secondaryContainer,
                                unselectedIconColor = colours.onSurfaceVariant,
                                unselectedTextColor = colours.onSurfaceVariant,
                            ),
                        )
                    }
                }
                IconButton(onClick = onSettings, modifier = Modifier.size(Touch.target)) {
                    Icon(
                        painterResource(CoreUiR.drawable.ic_settings),
                        contentDescription = stringResource(R.string.rail_settings),
                        tint = colours.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** The mark of the app on a tinted square. It is only a picture. */
@Composable
private fun AppMark() {
    Box(
        modifier = Modifier
            .size(40.dp)
            .background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.medium),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(CoreUiR.drawable.ic_app_mark),
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

private val RailWidth = 80.dp

// Under this height the rail drops the mark and may scroll.
private val LowRail = 480.dp
