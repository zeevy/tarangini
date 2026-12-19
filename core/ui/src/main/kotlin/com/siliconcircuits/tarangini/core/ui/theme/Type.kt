/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle

/** The Material 3 type scale in the fonts of the phone, which also cover the Indian scripts. */
internal val AppTypography = Typography()

/** The corners of Material parts, taken from [Radii]. The mapping is written in the KDoc of [Radii]. */
internal val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(Radii.tiny),
    small = RoundedCornerShape(Radii.row),
    medium = RoundedCornerShape(Radii.button),
    large = RoundedCornerShape(Radii.panel),
    extraLarge = RoundedCornerShape(Radii.sheet),
)

// Digits of one width, so a time that counts up does not move.
private const val EVEN_DIGITS = "tnum"

/** The named text styles of the app, each a style of the Material 3 type scale. A screen takes one of these. */
object AppText {
    /** The title of a row. */
    val rowTitle: TextStyle = AppTypography.bodyLarge

    /** The line under a row title. */
    val rowSub: TextStyle = AppTypography.bodyMedium

    /** A note under a setting or a count next to a title. */
    val note: TextStyle = AppTypography.bodySmall

    /** The title of a section or a list. */
    val sectionTitle: TextStyle = AppTypography.titleMedium

    /** The text on a chip, a pill or a setting value. */
    val monoLabel: TextStyle = AppTypography.labelMedium.copy(fontFeatureSettings = EVEN_DIGITS)

    /** The title of a screen. */
    val screenTitle: TextStyle = AppTypography.titleLarge

    /** The title of an empty state or a message. */
    val messageTitle: TextStyle = AppTypography.titleLarge

    /** The title of a dialog. */
    val dialogTitle: TextStyle = AppTypography.headlineSmall
}
