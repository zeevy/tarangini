/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.di

import com.siliconcircuits.tarangini.core.data.repository.DefaultThemeSettings
import com.siliconcircuits.tarangini.core.domain.theme.ThemeSettings
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Binds the colour choices of the new look. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class ThemeModule {
    @Binds
    abstract fun themeSettings(settings: DefaultThemeSettings): ThemeSettings
}
