/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.theme

import androidx.compose.ui.unit.dp

/**
 * The corner radii of the design. Every rounded corner of the app comes from here, so no screen
 * writes its own number.
 *
 * `AppShapes` follows these values, so Material parts that take their corners from the theme match:
 * `extraLarge` is [sheet] (bottom sheets, dialogs, the search pill), `large` is [panel] (cards),
 * `medium` is [button] (menus), `small` is [row] (chips, covers in rows) and `extraSmall` is [tiny].
 */
object Radii {
    /** A bottom sheet, a dialog and the search pill. */
    val sheet = 28.dp

    /** The big play button of the player, 80 dp wide: a square with corners of 20 dp, as in the design. */
    val bigPlay = 20.dp

    /** A card, the mini player and the play button. */
    val panel = 16.dp

    /** Main and icon buttons, menus, sheet tiles and the cover of the player. */
    val button = 12.dp

    /** A list row and a small tile. */
    val row = 8.dp

    /** The swipe background of a row. */
    val tiny = 4.dp
}

/** The sizes of icons. A tap target around an icon is always 48 dp, whatever the icon size. */
object IconSize {
    /** An icon inside a line of text or a small chip. */
    val inline = 18.dp

    /** An icon of a button or a row action. */
    val action = 24.dp

    /** The icon of an empty state or a message. */
    val emptyState = 32.dp
}
