/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.di

import com.siliconcircuits.tarangini.core.ui.extension.CloudSetup
import com.siliconcircuits.tarangini.core.ui.extension.SettingsExtension
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds

/** The parts other modules add to the screens of the app. Each set may be empty. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class ExtensionModule {
    @Multibinds
    abstract fun settingsExtensions(): Set<SettingsExtension>

    @Multibinds
    abstract fun cloudSetups(): Set<CloudSetup>
}
