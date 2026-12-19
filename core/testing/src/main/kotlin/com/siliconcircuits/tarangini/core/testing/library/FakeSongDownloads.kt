/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.testing.library

import com.siliconcircuits.tarangini.core.domain.download.DownloadState
import com.siliconcircuits.tarangini.core.domain.download.SongDownload
import com.siliconcircuits.tarangini.core.domain.download.SongDownloads
import com.siliconcircuits.tarangini.core.domain.download.canDownload
import com.siliconcircuits.tarangini.core.domain.model.Song
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** Downloads in memory: a downloaded song is done at once. A test reads and sets [states]. */
class FakeSongDownloads(override val isAvailable: Boolean = true) : SongDownloads {
    /** The downloads by media address. */
    val states = MutableStateFlow<Map<String, SongDownload>>(emptyMap())

    /** The bytes each done download takes. */
    var bytesPerSong = 1_000L

    override fun states(): Flow<Map<String, SongDownload>> = states

    override fun usedBytes(): Flow<Long> =
        states.map { all -> all.values.count { it.state == DownloadState.DONE } * bytesPerSong }

    override suspend fun download(songs: List<Song>) {
        val added = songs.filter(::canDownload).associate { it.mediaUri to SongDownload(DownloadState.DONE, FULL) }
        states.value = states.value + added
    }

    override suspend fun remove(songs: List<Song>) {
        states.value = states.value - songs.map { it.mediaUri }.toSet()
    }

    override suspend fun removeAll() {
        states.value = emptyMap()
    }
}

private const val FULL = 100
