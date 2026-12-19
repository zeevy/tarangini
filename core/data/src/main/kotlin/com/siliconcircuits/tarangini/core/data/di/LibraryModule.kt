/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.di

import com.siliconcircuits.tarangini.core.data.common.TimeSource
import com.siliconcircuits.tarangini.core.data.mediastore.MediaStoreAudioSource
import com.siliconcircuits.tarangini.core.data.repository.DefaultFadeSettings
import com.siliconcircuits.tarangini.core.data.repository.DefaultLibraryRepository
import com.siliconcircuits.tarangini.core.data.repository.DefaultLibraryStats
import com.siliconcircuits.tarangini.core.data.repository.DefaultSettingsRepository
import com.siliconcircuits.tarangini.core.data.repository.DefaultSongLookup
import com.siliconcircuits.tarangini.core.data.repository.DefaultStationRepository
import com.siliconcircuits.tarangini.core.data.repository.DefaultStationStreams
import com.siliconcircuits.tarangini.core.data.scan.AudioFileSource
import com.siliconcircuits.tarangini.core.data.scan.DefaultLibraryScanner
import com.siliconcircuits.tarangini.core.data.scan.DefaultLibraryWatcher
import com.siliconcircuits.tarangini.core.data.work.RescanSchedule
import com.siliconcircuits.tarangini.core.data.work.WorkManagerRescanSchedule
import com.siliconcircuits.tarangini.core.domain.audio.FadeSettings
import com.siliconcircuits.tarangini.core.domain.library.LibraryScanner
import com.siliconcircuits.tarangini.core.domain.library.LibraryStats
import com.siliconcircuits.tarangini.core.domain.library.LibraryWatcher
import com.siliconcircuits.tarangini.core.domain.library.SongLookup
import com.siliconcircuits.tarangini.core.domain.repository.LibraryRepository
import com.siliconcircuits.tarangini.core.domain.repository.SettingsRepository
import com.siliconcircuits.tarangini.core.domain.repository.StationRepository
import com.siliconcircuits.tarangini.core.domain.station.StationStreams
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
@Suppress("TooManyFunctions") // One binding for each part of the library.
internal abstract class LibraryModule {
    @Binds
    abstract fun libraryScanner(scanner: DefaultLibraryScanner): LibraryScanner

    @Binds
    abstract fun audioFileSource(source: MediaStoreAudioSource): AudioFileSource

    @Binds
    abstract fun libraryWatcher(watcher: DefaultLibraryWatcher): LibraryWatcher

    @Binds
    abstract fun libraryStats(stats: DefaultLibraryStats): LibraryStats

    @Binds
    abstract fun libraryRepository(repository: DefaultLibraryRepository): LibraryRepository

    @Binds
    abstract fun songLookup(lookup: DefaultSongLookup): SongLookup

    @Binds
    abstract fun stationStreams(streams: DefaultStationStreams): StationStreams

    @Binds
    abstract fun stationRepository(repository: DefaultStationRepository): StationRepository

    @Binds
    abstract fun settingsRepository(repository: DefaultSettingsRepository): SettingsRepository

    @Binds
    abstract fun fadeSettings(settings: DefaultFadeSettings): FadeSettings

    @Binds
    abstract fun rescanSchedule(schedule: WorkManagerRescanSchedule): RescanSchedule

    companion object {
        @Provides
        fun timeSource(): TimeSource = TimeSource { System.currentTimeMillis() }
    }
}
