/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.kept

import com.siliconcircuits.tarangini.core.domain.library.SongLookup
import com.siliconcircuits.tarangini.core.domain.model.SongPlays
import com.siliconcircuits.tarangini.core.domain.repository.PlayHistory
import com.siliconcircuits.tarangini.core.playback.download.DownloadCache
import javax.inject.Inject

/** What the library, the play history and the downloads say about the kept songs. */
internal class KeptLibrary @Inject constructor(
    private val songs: SongLookup,
    private val history: PlayHistory,
    private val downloads: DownloadCache,
) {
    /** True when the whole song at [mediaUri] is downloaded. This blocks. */
    fun isDownloaded(mediaUri: String): Boolean = downloads.isDownloaded(mediaUri)

    /** The key of the file at [mediaUri] as it is now, or null when it is gone. This blocks. */
    fun keyOf(mediaUri: String): String? = songs.fileVersion(mediaUri)?.let { keptKey(mediaUri, it) }

    /**
     * [keys] in the order they give up their place: the fewest plays first, and among equals the
     * one played longest ago.
     */
    suspend fun leastWantedFirst(keys: List<String>): List<String> {
        val found = songs.byMediaUri(keys.map(::addressOf))
        return keys
            .map { key -> key to (found[addressOf(key)]?.let { history.playsOf(it.id) } ?: SongPlays()) }
            .sortedWith(compareBy({ it.second.count }, { it.second.lastPlayedAt ?: 0L }))
            .map { it.first }
    }
}
