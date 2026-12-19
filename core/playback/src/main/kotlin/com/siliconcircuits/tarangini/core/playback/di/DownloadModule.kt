/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.di

import com.siliconcircuits.tarangini.core.domain.download.KeptSongs
import com.siliconcircuits.tarangini.core.domain.download.SongDownloads
import com.siliconcircuits.tarangini.core.playback.download.DefaultSongDownloads
import com.siliconcircuits.tarangini.core.playback.kept.DefaultKeptSongs
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** The cloud songs kept on the phone: the downloads and the songs heard to their end. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class DownloadModule {
    @Binds
    abstract fun songDownloads(downloads: DefaultSongDownloads): SongDownloads

    @Binds
    abstract fun keptSongs(songs: DefaultKeptSongs): KeptSongs
}
