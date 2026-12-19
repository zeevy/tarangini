/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.di

import com.siliconcircuits.tarangini.core.domain.network.NetworkState
import com.siliconcircuits.tarangini.core.playback.network.ConnectivityNetworkState
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** The network state that the Library strip and the cover reads use. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class NetworkModule {
    @Binds
    abstract fun networkState(state: ConnectivityNetworkState): NetworkState
}
