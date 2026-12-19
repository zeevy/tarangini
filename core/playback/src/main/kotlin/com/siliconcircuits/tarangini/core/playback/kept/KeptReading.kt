/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.kept

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import com.siliconcircuits.tarangini.core.domain.download.DownloadSettings
import com.siliconcircuits.tarangini.core.domain.library.SongLookup
import com.siliconcircuits.tarangini.core.playback.di.PlaybackCoroutineScope
import com.siliconcircuits.tarangini.core.playback.di.StreamIoDispatcher
import com.siliconcircuits.tarangini.core.playback.download.DownloadCache
import java.io.InterruptedIOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The player's side of the kept songs: which cloud file is read from its copy or copied while it
 * streams. A kept copy of this version of the file plays with no network. A new copy is made only
 * while the setting is on and the song is not downloaded.
 */
// The data source classes of Media3 are API that may still change.
@OptIn(UnstableApi::class)
@Singleton
internal class KeptReading @Inject constructor(
    private val cache: KeptCache,
    private val downloads: DownloadCache,
    private val songs: SongLookup,
    settings: DownloadSettings,
    @PlaybackCoroutineScope scope: CoroutineScope,
    @StreamIoDispatcher io: CoroutineDispatcher,
) {
    @Volatile
    private var on = false
    private val answered = CountDownLatch(1)

    init {
        scope.launch(io) {
            settings.keepPlayed().collect {
                on = it
                answered.countDown()
            }
        }
    }

    fun readingThrough(storage: DataSource.Factory): DataSource.Factory = cache.readingThrough(storage, ::keyFor)

    // Called on the thread that loads, where the library and the cache may be read at once.
    private fun keyFor(uri: Uri): String? {
        val address = uri.toString()
        val key = songs.fileVersion(address)?.let { keptKey(address, it) } ?: return null
        return key.takeIf { cache.isKept(it) || (isOn() && !downloads.isDownloaded(address)) }
    }

    // At a cold start the first song loads before the settings store has answered, so the load
    // thread waits for it. The wait has an end, so a store that never answers does not stop the music.
    private fun isOn(): Boolean {
        try {
            answered.await(SETTING_WAIT_MS, TimeUnit.MILLISECONDS)
        } catch (cancelled: InterruptedException) {
            Thread.currentThread().interrupt()
            throw InterruptedIOException("The load was cancelled").apply { initCause(cancelled) }
        }
        return on
    }

    private companion object {
        /** Far longer than a read of the settings takes. */
        const val SETTING_WAIT_MS = 2_000L
    }
}
