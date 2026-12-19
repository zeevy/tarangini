/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.navigation

import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density

/** The icon of a tab in the bottom bar or the rail. The label names the tab, so it says nothing. */
@Composable
internal fun TabIcon(destination: TopLevelDestination) {
    Icon(painterResource(destination.icon), contentDescription = null)
}

/**
 * The name of a tab, on one line. It follows the font size the user picked up to 1.5 times, as
 * Material does for labels, so the three labels never differ in size and the bar keeps its height.
 */
@Composable
internal fun TabLabel(destination: TopLevelDestination) {
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, fontScale = minOf(density.fontScale, MAX_LABEL_FONT_SCALE)),
    ) {
        Text(text = stringResource(destination.label), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private const val MAX_LABEL_FONT_SCALE = 1.5f
