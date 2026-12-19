/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.download

import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import kotlinx.coroutines.flow.Flow

/**
 * Songs from a cloud storage kept on the phone, so they play with no network and cost no data
 * again. A song of the phone is already on it and is never downloaded.
 */
interface SongDownloads {
    /** True when there is a storage source other than the phone, so there can be songs to download. */
    val isAvailable: Boolean

    /** Every download that is waiting, running, done or failed, by the media address of its song. */
    fun states(): Flow<Map<String, SongDownload>>

    /** How many bytes the downloaded songs take on the phone. */
    fun usedBytes(): Flow<Long>

    /** Downloads [songs]. Songs of the phone and songs already downloaded are passed over. */
    suspend fun download(songs: List<Song>)

    /** Removes the downloads of [songs] from the phone; the songs stay in the library. */
    suspend fun remove(songs: List<Song>)

    /** Removes every download from the phone. */
    suspend fun removeAll()
}

/** True when [song] comes from a cloud storage and so can be downloaded. */
fun canDownload(song: Song): Boolean = StorageAddress.parse(song.mediaUri) != null

/**
 * One download.
 *
 * @property percent how much is on the phone, 0 to 100
 */
data class SongDownload(val state: DownloadState, val percent: Int = 0)

/** Where a download stands. */
enum class DownloadState {
    /** Waiting for its turn, or for Wi-Fi when downloads wait for it. */
    WAITING,

    /** Coming in now. */
    RUNNING,

    /** On the phone; the song plays with no network. */
    DONE,

    /** Stopped by a failure; downloading it again tries once more. */
    FAILED,
}
