/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.di

import com.siliconcircuits.tarangini.core.domain.hook.CrashReporter
import com.siliconcircuits.tarangini.core.domain.hook.CrossfadeLength
import com.siliconcircuits.tarangini.core.domain.hook.EqualizerBands
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Binds the hooks of the domain to the versions this app ships. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class HookModule {
    @Binds
    abstract fun bindCrashReporter(reporter: NoCrashReporter): CrashReporter

    @Binds
    abstract fun bindEqualizerBands(bands: FiveEqualizerBands): EqualizerBands

    @Binds
    abstract fun bindCrossfadeLength(length: NoCrossfade): CrossfadeLength
}
