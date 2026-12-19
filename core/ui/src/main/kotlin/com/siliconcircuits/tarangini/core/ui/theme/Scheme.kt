/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

// This file is a table of colour values; each number is a colour of the design.
@file:Suppress("MagicNumber")

package com.siliconcircuits.tarangini.core.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * The indigo colours of the app, in the dark scheme when [dark] is true and the light one when not.
 * Screens lie on `surfaceContainer`, cards and sheets on `surfaceContainerLow`. A card is lighter than
 * its screen in both schemes, by enough that its edge shows without a line.
 */
fun taranginiColorScheme(dark: Boolean): ColorScheme = if (dark) NightScheme else LightScheme

private val LightScheme = lightColorScheme(
    primary = Color(0xFF5257A2),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE2DFFE),
    onPrimaryContainer = Color(0xFF0E0F5C),
    inversePrimary = Color(0xFFC3C0FE),
    secondary = Color(0xFF5C5B72),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE2DFFE),
    onSecondaryContainer = Color(0xFF19192F),
    tertiary = Color(0xFF835263),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD8E6),
    onTertiaryContainer = Color(0xFF370A1F),
    error = Color(0xFFB12938),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD8),
    onErrorContainer = Color(0xFF410007),
    background = Color(0xFFF9F9FE),
    onBackground = Color(0xFF1B1B22),
    surface = Color(0xFFF9F9FE),
    onSurface = Color(0xFF1B1B22),
    surfaceVariant = Color(0xFFE2E1EB),
    onSurfaceVariant = Color(0xFF464552),
    surfaceTint = Color(0xFF5257A2),
    inverseSurface = Color(0xFF303037),
    inverseOnSurface = Color(0xFFF1F0F9),
    outline = Color(0xFF777683),
    outlineVariant = Color(0xFFC6C5D4),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFF9F9FE),
    surfaceDim = Color(0xFFDAD9E2),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF9F8FF),
    surfaceContainer = Color(0xFFE9E8F2),
    surfaceContainerHigh = Color(0xFFE2E1EB),
    surfaceContainerHighest = Color(0xFFDBDAE4),
)

private val NightScheme = darkColorScheme(
    primary = Color(0xFFC3C0FE),
    onPrimary = Color(0xFF182A6E),
    primaryContainer = Color(0xFF374088),
    onPrimaryContainer = Color(0xFFE2DFFE),
    inversePrimary = Color(0xFF5257A2),
    secondary = Color(0xFFC5C3DD),
    onSecondary = Color(0xFF2E2D42),
    secondaryContainer = Color(0xFF45445D),
    onSecondaryContainer = Color(0xFFE2DFFE),
    tertiary = Color(0xFFF5B7CB),
    onTertiary = Color(0xFF4D2234),
    tertiaryContainer = Color(0xFF68384B),
    onTertiaryContainer = Color(0xFFFFD8E6),
    error = Color(0xFFFFB3B0),
    onError = Color(0xFF680013),
    errorContainer = Color(0xFF8E1223),
    onErrorContainer = Color(0xFFFFDAD8),
    background = Color(0xFF13131A),
    onBackground = Color(0xFFE2E1EB),
    surface = Color(0xFF13131A),
    onSurface = Color(0xFFE2E1EB),
    surfaceVariant = Color(0xFF464552),
    onSurfaceVariant = Color(0xFFC6C5D4),
    surfaceTint = Color(0xFFC3C0FE),
    inverseSurface = Color(0xFFE2E1EB),
    inverseOnSurface = Color(0xFF303037),
    outline = Color(0xFF918F9D),
    outlineVariant = Color(0xFF464552),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF393840),
    surfaceDim = Color(0xFF13131A),
    surfaceContainerLowest = Color(0xFF0E0D16),
    surfaceContainerLow = Color(0xFF24242B),
    surfaceContainer = Color(0xFF16161D),
    surfaceContainerHigh = Color(0xFF2E2E36),
    surfaceContainerHighest = Color(0xFF3A3941),
)
