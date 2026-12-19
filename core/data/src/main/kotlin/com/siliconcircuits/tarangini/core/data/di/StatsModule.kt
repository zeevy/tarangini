/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.di

import com.siliconcircuits.tarangini.core.data.stats.ConnectivityMobileCheck
import com.siliconcircuits.tarangini.core.data.stats.DefaultAppStats
import com.siliconcircuits.tarangini.core.data.stats.DefaultDataCounter
import com.siliconcircuits.tarangini.core.data.stats.MobileCheck
import com.siliconcircuits.tarangini.core.domain.stats.AppStats
import com.siliconcircuits.tarangini.core.domain.stats.DataCounter
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal abstract class StatsModule {
    @Binds
    abstract fun appStats(stats: DefaultAppStats): AppStats

    @Binds
    abstract fun dataCounter(counter: DefaultDataCounter): DataCounter

    @Binds
    abstract fun mobileCheck(check: ConnectivityMobileCheck): MobileCheck
}
