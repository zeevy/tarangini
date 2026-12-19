/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * The app theme: Material 3 in indigo, in the fonts of the phone. [darkTheme] picks Night (true) or
 * Light. With [dynamic] on, the colours come from the wallpaper instead (Android 12 and later, which
 * is the lowest version the app runs on).
 */
@Composable
fun TaranginiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamic: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val scheme = remember(darkTheme, dynamic, context) {
        when {
            !dynamic -> taranginiColorScheme(darkTheme)
            darkTheme -> dynamicDarkColorScheme(context)
            else -> dynamicLightColorScheme(context)
        }
    }
    MaterialTheme(colorScheme = scheme, typography = AppTypography, shapes = AppShapes) {
        // A screen that only paints a background sets no content colour, and the default is black,
        // which cannot be seen in Night.
        CompositionLocalProvider(LocalContentColor provides scheme.onSurface, content = content)
    }
}
