/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback

import android.app.Application
import androidx.media3.database.StandaloneDatabaseProvider
import com.siliconcircuits.tarangini.core.domain.audio.CarLoudnessSettings
import com.siliconcircuits.tarangini.core.domain.audio.FIVE_BANDS_HZ
import com.siliconcircuits.tarangini.core.domain.audio.FadeSettings
import com.siliconcircuits.tarangini.core.domain.diagnostics.UsageLog
import com.siliconcircuits.tarangini.core.domain.download.SongDownloads
import com.siliconcircuits.tarangini.core.domain.hook.CrashReporter
import com.siliconcircuits.tarangini.core.domain.hook.CrossfadeLength
import com.siliconcircuits.tarangini.core.domain.hook.EqualizerBands
import com.siliconcircuits.tarangini.core.domain.library.AudioAccess
import com.siliconcircuits.tarangini.core.domain.library.LibraryLetters
import com.siliconcircuits.tarangini.core.domain.library.SongAddresses
import com.siliconcircuits.tarangini.core.domain.library.SongLookup
import com.siliconcircuits.tarangini.core.domain.playback.NowPlayingCards
import com.siliconcircuits.tarangini.core.domain.playback.PlayCountSettings
import com.siliconcircuits.tarangini.core.domain.playback.ResumeStore
import com.siliconcircuits.tarangini.core.domain.repository.EqualizerRepository
import com.siliconcircuits.tarangini.core.domain.repository.FavouriteRepository
import com.siliconcircuits.tarangini.core.domain.repository.GenreRepository
import com.siliconcircuits.tarangini.core.domain.repository.LibraryRepository
import com.siliconcircuits.tarangini.core.domain.repository.PlayHistory
import com.siliconcircuits.tarangini.core.domain.repository.PlaylistRepository
import com.siliconcircuits.tarangini.core.domain.repository.SearchRepository
import com.siliconcircuits.tarangini.core.domain.station.StationStreams
import com.siliconcircuits.tarangini.core.domain.stats.DataCounter
import com.siliconcircuits.tarangini.core.domain.storage.StorageProvider
import com.siliconcircuits.tarangini.core.domain.storage.StorageSource
import com.siliconcircuits.tarangini.core.domain.storage.StorageSources
import com.siliconcircuits.tarangini.core.playback.download.DownloadCache
import com.siliconcircuits.tarangini.core.playback.kept.DefaultKeptSongs
import com.siliconcircuits.tarangini.core.playback.kept.KeptCache
import com.siliconcircuits.tarangini.core.playback.kept.KeptLibrary
import com.siliconcircuits.tarangini.core.playback.kept.KeptReading
import com.siliconcircuits.tarangini.core.playback.queue.QueueWindowLink
import com.siliconcircuits.tarangini.core.playback.service.PlaybackService
import com.siliconcircuits.tarangini.core.playback.sleep.DefaultSleepTimer
import com.siliconcircuits.tarangini.core.testing.diagnostics.FakeUsageLog
import com.siliconcircuits.tarangini.core.testing.hook.FakeCrashReporter
import com.siliconcircuits.tarangini.core.testing.library.FakeFavouriteRepository
import com.siliconcircuits.tarangini.core.testing.library.FakeGenreRepository
import com.siliconcircuits.tarangini.core.testing.library.FakeLibraryLetters
import com.siliconcircuits.tarangini.core.testing.library.FakeLibraryRepository
import com.siliconcircuits.tarangini.core.testing.library.FakePlayHistory
import com.siliconcircuits.tarangini.core.testing.library.FakePlaylistRepository
import com.siliconcircuits.tarangini.core.testing.library.FakeSearchRepository
import com.siliconcircuits.tarangini.core.testing.library.FakeSongAddresses
import com.siliconcircuits.tarangini.core.testing.library.FakeSongDownloads
import com.siliconcircuits.tarangini.core.testing.library.FakeSongLookup
import com.siliconcircuits.tarangini.core.testing.playback.FakeResumeStore
import com.siliconcircuits.tarangini.core.testing.settings.FakeCarLoudnessSettings
import com.siliconcircuits.tarangini.core.testing.settings.FakeDownloadSettings
import com.siliconcircuits.tarangini.core.testing.settings.FakeEqualizerRepository
import com.siliconcircuits.tarangini.core.testing.settings.FakeFadeSettings
import com.siliconcircuits.tarangini.core.testing.settings.FakePlayCountSettings
import com.siliconcircuits.tarangini.core.testing.station.FakeStationStreams
import com.siliconcircuits.tarangini.core.testing.stats.FakeDataCounter
import dagger.hilt.internal.GeneratedComponent
import dagger.hilt.internal.GeneratedComponentManager
import java.nio.file.Files
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.flowOf
import okhttp3.OkHttpClient

/**
 * The application of a test that starts the playback service. It hands the
 * service what the real app hands it through Hilt, with a store a test can
 * fill and read.
 */
internal class TestPlaybackApp :
    Application(),
    GeneratedComponentManager<Any> {
    val resumeStore = FakeResumeStore()
    val songs = FakeSongLookup()
    val library = FakeLibraryRepository()
    val search = FakeSearchRepository()
    val favourites = FakeFavouriteRepository()
    val history = FakePlayHistory()
    val playlists = FakePlaylistRepository()
    var audioAllowed = true
    private val scope = MainScope()
    private val sleepTimer = DefaultSleepTimer(scope)

    /** The storage sources the service plays from. A test adds a fake source here before it starts the service. */
    val storageSources = mutableSetOf<StorageSource>()

    /** How the queue of the service is reached, as the phone UI reaches it. */
    val queueWindowLink = QueueWindowLink()

    /** The downloads the car marks. */
    val songDownloads = FakeSongDownloads()

    /** A cache of its own for each app, because Media3 allows one cache per folder in a process. */
    private val downloads by lazy {
        val folder = Files.createTempDirectory("downloads").toFile()
        DownloadCache({ folder }, { StandaloneDatabaseProvider(this) })
    }

    val keptCache by lazy {
        val folder = Files.createTempDirectory("played").toFile()
        KeptCache({ folder }, { StandaloneDatabaseProvider(this) })
    }

    val downloadSettings = FakeDownloadSettings()

    /** The songs kept after they were heard. */
    val keptSongs by lazy {
        DefaultKeptSongs(
            keptCache,
            KeptLibrary(songs, history, downloads),
            downloadSettings,
            Dispatchers.IO,
            FakeCrashReporter(),
            scope,
        )
    }

    /** What the service put in the usage log. */
    val usage = FakeUsageLog()

    override fun generatedComponent(): Any = object : PlaybackService.Dependencies, GeneratedComponent {
        override fun usageLog(): UsageLog = usage

        override fun resumeStore(): ResumeStore = resumeStore

        override fun songLookup(): SongLookup = songs

        override fun libraryRepository(): LibraryRepository = library

        override fun libraryLetters(): LibraryLetters = FakeLibraryLetters(library)

        override fun songAddresses(): SongAddresses = FakeSongAddresses(library, favourites, playlists)

        override fun searchRepository(): SearchRepository = search

        override fun favouriteRepository(): FavouriteRepository = favourites

        override fun playHistory(): PlayHistory = history

        override fun playlistRepository(): PlaylistRepository = playlists

        override fun genreRepository(): GenreRepository = FakeGenreRepository()

        override fun audioAccess(): AudioAccess = AudioAccess { audioAllowed }

        override fun nowPlayingCards(): Set<NowPlayingCards> = emptySet()

        override fun storageSources(): StorageSources =
            StorageSources(setOf(StorageProvider { storageSources.toList() }))

        override fun downloadCache(): DownloadCache = downloads

        override fun songDownloads(): SongDownloads = songDownloads

        override fun keptReading(): KeptReading =
            KeptReading(keptCache, downloads, songs, downloadSettings, scope, Dispatchers.IO)

        override fun keptSongs(): DefaultKeptSongs = this@TestPlaybackApp.keptSongs

        override fun dataCounter(): DataCounter = FakeDataCounter()

        override fun httpClient(): OkHttpClient = OkHttpClient()

        override fun stationStreams(): StationStreams = FakeStationStreams()

        override fun crashReporter(): CrashReporter = FakeCrashReporter()

        override fun equalizerRepository(): EqualizerRepository = FakeEqualizerRepository()

        override fun equalizerBands(): EqualizerBands = EqualizerBands { FIVE_BANDS_HZ }

        override fun crossfadeLength(): CrossfadeLength = CrossfadeLength { flowOf(0) }

        // No fade, so the service tests see each command at once.
        override fun fadeSettings(): FadeSettings = FakeFadeSettings(fadeMs = 0)

        override fun playCountSettings(): PlayCountSettings = FakePlayCountSettings()

        override fun carLoudnessSettings(): CarLoudnessSettings = FakeCarLoudnessSettings()

        override fun playbackScope(): CoroutineScope = scope

        override fun ioDispatcher(): CoroutineDispatcher = Dispatchers.IO

        override fun sleepTimer(): DefaultSleepTimer = sleepTimer

        override fun queueWindowLink(): QueueWindowLink = this@TestPlaybackApp.queueWindowLink
    }
}
