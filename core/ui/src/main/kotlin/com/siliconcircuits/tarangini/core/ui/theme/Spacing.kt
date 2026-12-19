/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.theme

import androidx.compose.ui.unit.dp

/** The gaps and paddings every screen uses, so screens line up with each other. */
object Spacing {
    val none = 0.dp
    val small = 8.dp
    val medium = 16.dp
    val large = 24.dp
    val extraLarge = 48.dp

    /** The margin between a screen edge and its content, as in the design. */
    val screenMargin = 12.dp

    /** The gap between the parts of a screen, such as two cards. */
    val gap = 12.dp
}

/** The sizes of things a finger hits. */
object Touch {
    /** The smallest side of anything that can be tapped. */
    val target = 48.dp
}
