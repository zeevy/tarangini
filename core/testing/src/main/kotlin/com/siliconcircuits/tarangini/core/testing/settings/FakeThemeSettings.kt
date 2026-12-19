/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.testing.settings

import com.siliconcircuits.tarangini.core.domain.theme.ThemeSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Theme choices for tests, kept in memory. */
class FakeThemeSettings(dynamic: Boolean = false, fullScreen: Boolean = false) : ThemeSettings {
    /** The saved wallpaper colour switch. */
    val dynamic = MutableStateFlow(dynamic)

    /** The saved full screen switch. */
    val fullScreen = MutableStateFlow(fullScreen)

    override fun dynamicColour(): Flow<Boolean> = dynamic

    override suspend fun setDynamicColour(on: Boolean) {
        dynamic.value = on
    }

    override fun fullScreen(): Flow<Boolean> = fullScreen

    override suspend fun setFullScreen(on: Boolean) {
        fullScreen.value = on
    }
}
