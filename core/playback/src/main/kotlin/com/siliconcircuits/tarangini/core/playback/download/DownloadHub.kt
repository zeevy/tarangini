/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.download

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.DownloadManager
import com.siliconcircuits.tarangini.core.domain.download.DownloadSettings
import com.siliconcircuits.tarangini.core.domain.stats.DataCounter
import com.siliconcircuits.tarangini.core.domain.stats.DataKind
import com.siliconcircuits.tarangini.core.domain.storage.StorageSources
import com.siliconcircuits.tarangini.core.playback.di.PlaybackCoroutineScope
import com.siliconcircuits.tarangini.core.playback.di.StreamIoDispatcher
import com.siliconcircuits.tarangini.core.playback.storage.storageDataSourceFactory
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.Executor
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Holds the one download manager of the app. The app and the download service use the same one,
 * so a download added on a screen is the one the service keeps running. Files come through the
 * storage sources, the same way the player reads them.
 */
// The download classes of Media3 are API that may still change.
@OptIn(UnstableApi::class)
@Singleton
@Suppress("LongParameterList") // Hilt injects each one.
class DownloadHub @Inject internal constructor(
    @param:ApplicationContext private val context: Context,
    private val cache: DownloadCache,
    private val sources: StorageSources,
    private val settings: DownloadSettings,
    private val counter: DataCounter,
    @param:PlaybackCoroutineScope private val scope: CoroutineScope,
    @param:StreamIoDispatcher private val io: CoroutineDispatcher,
) {
    // The folder is walked once on the IO dispatcher, so no caller reads the disk on its own thread.
    private val hasDownloads: Deferred<Boolean> = scope.async { withContext(io) { cache.hasFiles() } }

    private val hasCloudSource: Boolean get() = sources.all().isNotEmpty()

    /**
     * The manager. It is made when first asked for, on the main thread of the app. The app opens it
     * through [openManager]; only the download service, whose Media3 call cannot wait, reads it here.
     */
    internal val manager: DownloadManager by lazy {
        // The manager loads on a thread of its own, so the work it is handed can run where it is.
        DownloadManager(
            context,
            cache.database,
            cache.cache,
            storageDataSourceFactory(counter, DataKind.DOWNLOAD) { sources },
            Executor(Runnable::run),
        )
            .apply { maxParallelDownloads = PARALLEL_DOWNLOADS }
            .also(::followSettings)
    }

    /**
     * The manager, with the cache opened on the IO dispatcher first. The manager must be made on the
     * main thread, and opening the cache there reads the disk, which can take hundreds of
     * milliseconds at a service start.
     */
    internal suspend fun openManager(): DownloadManager {
        withContext(io) { cache.cache }
        return manager
    }

    /**
     * Keeps the manager to the Wi-Fi setting. It is held paused until the setting is read, so a
     * download service that starts alone after a restart never begins on mobile data.
     */
    private fun followSettings(manager: DownloadManager) {
        manager.pauseDownloads()
        scope.launch {
            settings.wifiOnly().collect {
                manager.requirements = requirementsFor(it)
                manager.resumeDownloads()
            }
        }
    }

    /**
     * True when a storage source exists, so there can be something to download, or
     * when songs are downloaded, so they can still be removed after their source is gone. It never
     * waits: until the folder has been read at start, only the sources count.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    internal val isInUse: Boolean
        get() = hasCloudSource || (hasDownloads.isCompleted && hasDownloads.getCompleted())

    /** The same as [isInUse], but waits for the read of the folder at start, so its answer is final. */
    internal suspend fun inUse(): Boolean = hasCloudSource || hasDownloads.await()

    private companion object {
        /** Two at a time: a song is small, and more would only share the same network. */
        const val PARALLEL_DOWNLOADS = 2
    }
}
