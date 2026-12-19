/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.download

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.scheduler.Requirements
import com.siliconcircuits.tarangini.core.domain.download.DownloadState
import com.siliconcircuits.tarangini.core.domain.download.SongDownload
import com.siliconcircuits.tarangini.core.domain.download.SongDownloads
import com.siliconcircuits.tarangini.core.domain.download.canDownload
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.playback.di.PlaybackCoroutineScope
import com.siliconcircuits.tarangini.core.playback.di.StreamIoDispatcher
import com.siliconcircuits.tarangini.core.playback.kept.DefaultKeptSongs
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Downloads on the Media3 download manager of [DownloadHub]. The list is read from the index of the
 * manager once and then kept up to date from its events; the manager tells no progress, so while a
 * download runs its percent is read once a second.
 *
 * A download is asked for through the download service ([ServiceDownloadCommands]), which keeps the app
 * alive until it is done. The id and the address of a download are the song's media address, which
 * is also the key the player looks for in the cache.
 */
// The download classes of Media3 are API that may still change.
@OptIn(UnstableApi::class)
@Singleton
internal class DefaultSongDownloads @Inject constructor(
    private val hub: DownloadHub,
    private val cache: DownloadCache,
    private val commands: ServiceDownloadCommands,
    @param:PlaybackCoroutineScope private val scope: CoroutineScope,
    @param:StreamIoDispatcher private val io: CoroutineDispatcher,
    private val kept: DefaultKeptSongs,
) : SongDownloads {
    private val all = MutableStateFlow<Map<String, SongDownload>?>(null)
    private val used = MutableStateFlow(0L)
    private var started = false

    // Ids removed while the stored list is read. Only the main thread touches these two.
    private val removedWhileReading = mutableSetOf<String>()
    private var listIsIn = false
    private var progress: Job? = null

    override val isAvailable: Boolean get() = hub.isInUse

    // With no cloud source there is nothing to download, and the manager is never opened.
    // The flows ask the hub when they are collected and wait for its first read of the folder, so a
    // screen that starts with the app does not keep an empty answer.
    override fun states(): Flow<Map<String, SongDownload>> = flow {
        if (hub.inUse()) emitAll(all.filterNotNull().onStart { start() }) else emit(emptyMap())
    }

    override fun usedBytes(): Flow<Long> = flow { if (hub.inUse()) emitAll(used.onStart { start() }) else emit(0L) }

    override suspend fun download(songs: List<Song>) {
        if (!hub.inUse()) return
        start()
        songsToDownload(songs, all.value.orEmpty()).forEach(commands::add)
    }

    override suspend fun remove(songs: List<Song>) {
        songs.filter(::canDownload).map { it.mediaUri }.distinct().forEach(commands::remove)
    }

    override suspend fun removeAll() = commands.removeAll()

    /** Opens the manager, reads its list and follows it. Runs once; the work is on the main thread of the app. */
    private fun start() {
        if (started) return
        started = true
        scope.launch {
            val manager = hub.openManager()
            manager.addListener(Changes())
            val stored = withContext(io) { storedDownloads(manager) }
            // A change the listener saw while the list was read is newer than the list.
            all.update { seen -> mergeStored(stored, seen.orEmpty(), removedWhileReading) }
            listIsIn = true
            removedWhileReading.clear()
            countSpace()
            followProgress(manager)
        }
    }

    private fun storedDownloads(manager: DownloadManager): Map<String, SongDownload> =
        manager.downloadIndex.getDownloads().use { cursor ->
            buildMap {
                while (cursor.moveToNext()) {
                    cursor.download.toSongDownload()?.let {
                        put(cursor.download.request.id, it)
                    }
                }
            }
        }

    private fun countSpace() {
        scope.launch { used.value = withContext(io) { cache.cache.cacheSpace } }
    }

    /** Reads the percent of the running downloads once a second while any runs. */
    private fun followProgress(manager: DownloadManager) {
        if (progress?.isActive == true) return
        progress = scope.launch {
            while (isActive && all.value.orEmpty().values.any { it.state == DownloadState.RUNNING }) {
                val running = manager.currentDownloads.mapNotNull { download ->
                    download.toSongDownload()?.let { download.request.id to it }
                }
                // The listener tells the end of each download; with nothing current there is nothing to read.
                if (running.isEmpty()) break
                all.value = all.value.orEmpty() + running
                delay(PROGRESS_EVERY_MS)
            }
        }
    }

    private inner class Changes : DownloadManager.Listener {
        override fun onDownloadChanged(manager: DownloadManager, download: Download, finalException: Exception?) {
            val changed = download.toSongDownload()
            all.value = if (changed == null) {
                all.value.orEmpty() - download.request.id
            } else {
                all.value.orEmpty() + (download.request.id to changed)
            }
            if (changed?.state == DownloadState.RUNNING) followProgress(manager)
            if (changed?.state == DownloadState.DONE) {
                countSpace()
                // The song is on the phone as a download now, so a copy kept after playing it goes.
                scope.launch { kept.downloaded(download.request.id) }
            }
        }

        override fun onDownloadRemoved(manager: DownloadManager, download: Download) {
            if (!listIsIn) removedWhileReading += download.request.id
            all.value = all.value.orEmpty() - download.request.id
            countSpace()
        }
    }

    private companion object {
        const val PROGRESS_EVERY_MS = 1_000L
    }
}

/**
 * The list read from the index, joined with what the listener saw while it was read. A change seen
 * is newer than the list, and a download removed meanwhile ([removed]) must not come back from it.
 */
internal fun mergeStored(
    stored: Map<String, SongDownload>,
    seen: Map<String, SongDownload>,
    removed: Set<String>,
): Map<String, SongDownload> = (stored - removed) + seen

/**
 * The media addresses of the songs on the phone, kept up to date in [scope]. The car reads them for
 * each list it opens, so they are kept at hand and not asked for each time.
 */
internal fun SongDownloads.doneIn(scope: CoroutineScope): () -> Set<String> {
    val done = states()
        .map { all -> all.filterValues { it.state == DownloadState.DONE }.keys }
        .stateIn(scope, SharingStarted.Eagerly, emptySet())
    return done::value
}

/** The media addresses of [songs] to download: cloud songs that are not on the phone yet, each once. */
internal fun songsToDownload(songs: List<Song>, known: Map<String, SongDownload>): List<String> = songs
    .filter { canDownload(it) && known[it.mediaUri]?.state != DownloadState.DONE }
    .map { it.mediaUri }
    .distinct()

/** What the manager waits for before it downloads: a network that costs nothing per byte, or any network. */
// The requirement class of Media3 is API that may still change.
@OptIn(UnstableApi::class)
internal fun requirementsFor(wifiOnly: Boolean) =
    Requirements(if (wifiOnly) Requirements.NETWORK_UNMETERED else Requirements.NETWORK)

/** The download as the app sees it, or null for one that is being removed. */
// The download classes of Media3 are API that may still change.
@OptIn(UnstableApi::class)
internal fun Download.toSongDownload(): SongDownload? {
    val known = percentDownloaded.takeIf { it != C.PERCENTAGE_UNSET.toFloat() } ?: 0f
    val percent = known.toInt().coerceIn(0, FULL)
    return when (state) {
        Download.STATE_QUEUED, Download.STATE_STOPPED, Download.STATE_RESTARTING -> SongDownload(
            DownloadState.WAITING,
            percent,
        )

        Download.STATE_DOWNLOADING -> SongDownload(DownloadState.RUNNING, percent)

        Download.STATE_COMPLETED -> SongDownload(DownloadState.DONE, FULL)

        Download.STATE_FAILED -> SongDownload(DownloadState.FAILED, percent)

        else -> null
    }
}

private const val FULL = 100
