/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.repository

import com.siliconcircuits.tarangini.core.data.local.dao.LibraryDao
import com.siliconcircuits.tarangini.core.data.local.dao.StatsDao
import com.siliconcircuits.tarangini.core.data.local.entity.SongSource
import com.siliconcircuits.tarangini.core.data.storage.CloudScanState
import com.siliconcircuits.tarangini.core.domain.library.LibraryScanner
import com.siliconcircuits.tarangini.core.domain.library.LibraryStats
import com.siliconcircuits.tarangini.core.domain.library.ScanState
import com.siliconcircuits.tarangini.core.domain.library.SourceStats
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/** Counts the songs, albums and artists of one source, and reads the time and the problem of its last scan. */
internal class DefaultLibraryStats @Inject constructor(
    private val stats: StatsDao,
    private val library: LibraryDao,
    private val scanner: LibraryScanner,
    private val scans: CloudScanState,
) : LibraryStats {
    // Read again when a song changes and when a scan ends: the time of a scan that changed nothing is new too.
    override fun of(source: String): Flow<SourceStats> =
        combine(library.hasSongs(), scanner.state.map { it is ScanState.Running }) { _, running -> running }
            .map { read(source) }

    private suspend fun read(source: String): SourceStats {
        val phone = source == LibraryStats.PHONE
        val kind = (if (phone) SongSource.LOCAL else SongSource.STORAGE).name
        // The phone has no start, so every address matches. A storage source starts its addresses with its id.
        val start = if (phone) "" else "${StorageAddress.SCHEME}://$source/"
        return SourceStats(
            songs = stats.songs(kind, start),
            albums = stats.albums(kind, start),
            artists = stats.artists(kind, start),
            lastScanMs = scans.lastScan(source),
            problem = if (phone) null else scans.problem(source),
        )
    }
}
