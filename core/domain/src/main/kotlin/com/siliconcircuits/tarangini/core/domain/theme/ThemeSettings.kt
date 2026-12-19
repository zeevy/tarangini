/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.theme

import com.siliconcircuits.tarangini.core.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow

/** The wallpaper colour choice and the full screen choice. The app theme itself is [SettingsRepository.look]. */
interface ThemeSettings {
    /** True when the colours come from the wallpaper. Off until switched on. */
    fun dynamicColour(): Flow<Boolean>

    /** Switches the wallpaper colours on or off. */
    suspend fun setDynamicColour(on: Boolean)

    /** True when the status bar and the navigation bar are hidden in the whole app. Off until switched on. */
    fun fullScreen(): Flow<Boolean>

    /** Hides or shows the system bars in the whole app. */
    suspend fun setFullScreen(on: Boolean)
}
