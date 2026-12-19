/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.di

import android.content.Context
import com.siliconcircuits.tarangini.core.domain.network.NetworkState
import com.siliconcircuits.tarangini.core.playback.artwork.CoverCache
import com.siliconcircuits.tarangini.core.playback.artwork.JpegScaler
import com.siliconcircuits.tarangini.core.playback.artwork.Online
import com.siliconcircuits.tarangini.core.playback.artwork.PictureScaler
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton

/** The parts of the covers of cloud songs. */
@Module
@InstallIn(SingletonComponent::class)
internal object CoverModule {
    private const val CACHE_BYTES = 100L * 1024 * 1024
    private const val DAY_MS = 24L * 60 * 60 * 1000

    /** The cover files are in the cache folder, so Android may clear them. They are made again when needed. */
    @Provides
    @Singleton
    fun coverCache(@ApplicationContext context: Context): CoverCache =
        CoverCache(File(context.cacheDir, "storage-covers"), CACHE_BYTES, DAY_MS)

    @Provides
    fun online(network: NetworkState): Online = Online(network::isOnline)

    @Provides
    fun pictureScaler(): PictureScaler = JpegScaler()
}
