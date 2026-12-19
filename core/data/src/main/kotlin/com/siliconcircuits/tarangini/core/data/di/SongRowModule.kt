/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.di

import com.siliconcircuits.tarangini.core.domain.download.SongDownloads
import com.siliconcircuits.tarangini.core.domain.library.SongRowSources
import com.siliconcircuits.tarangini.core.domain.network.NetworkState
import com.siliconcircuits.tarangini.core.domain.repository.PlayHistory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Puts together what the song rows read. It is made here because the domain has no injection annotations. */
@Module
@InstallIn(SingletonComponent::class)
internal object SongRowModule {
    @Provides
    fun songRowSources(downloads: SongDownloads, history: PlayHistory, network: NetworkState) =
        SongRowSources(downloads, history, network)
}
