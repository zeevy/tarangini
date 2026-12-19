/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.stats

import com.siliconcircuits.tarangini.core.data.common.TimeSource
import com.siliconcircuits.tarangini.core.data.local.dao.DataSumRow
import com.siliconcircuits.tarangini.core.data.local.dao.LibraryCountsRow
import com.siliconcircuits.tarangini.core.data.local.dao.ReportDao
import com.siliconcircuits.tarangini.core.data.local.dao.TopRow
import com.siliconcircuits.tarangini.core.data.local.dao.UsageDao
import com.siliconcircuits.tarangini.core.domain.download.KeptSongs
import com.siliconcircuits.tarangini.core.domain.download.SongDownloads
import com.siliconcircuits.tarangini.core.domain.stats.AppStats
import com.siliconcircuits.tarangini.core.domain.stats.DataKind
import com.siliconcircuits.tarangini.core.domain.stats.DataTotals
import com.siliconcircuits.tarangini.core.domain.stats.DataUse
import com.siliconcircuits.tarangini.core.domain.stats.LibraryTotals
import com.siliconcircuits.tarangini.core.domain.stats.ListeningTotals
import com.siliconcircuits.tarangini.core.domain.stats.StatsReport
import com.siliconcircuits.tarangini.core.domain.stats.StorageTotals
import com.siliconcircuits.tarangini.core.domain.stats.TopItem
import com.siliconcircuits.tarangini.core.domain.stats.Tops
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/** The Your stats numbers, added up from the counters, the library and the play counts. */
internal class DefaultAppStats @Inject constructor(
    private val usage: UsageDao,
    private val report: ReportDao,
    private val downloads: SongDownloads,
    private val kept: KeptSongs,
    private val time: TimeSource,
) : AppStats {
    override fun stats(): Flow<StatsReport> = flow {
        val now = time.nowMs()
        val monthStart = monthStartOf(now)
        val listening = combine(usage.listeningDays(), report.playsInAll()) { days, plays ->
            listeningTotals(days, dayOf(now), monthStart, plays)
        }
        val storage = combine(downloads.usedBytes(), kept.usedBytes(), ::StorageTotals)
        val sizes = combine(usage.dataSums(monthStart).map(::dataTotals), storage) { data, space -> data to space }
        val library = combine(report.counts(), report.playsInAll()) { counts, _ -> counts }
        emitAll(
            combine(listening, sizes, library) { heard, (data, space), counts ->
                StatsReport(heard, data, space, counts.toTotals(), Tops())
            }.map { it.copy(tops = tops()) },
        )
    }

    override suspend fun resetDataCounters() = usage.clearData()

    private suspend fun tops() = Tops(
        songs = report.topSongs(TOP).map(TopRow::toItem),
        artists = report.topArtists(TOP).map(TopRow::toItem),
        albums = report.topAlbums(TOP).map(TopRow::toItem),
        genres = report.topGenres(TOP).map(TopRow::toItem),
    )

    private companion object {
        const val TOP = 5
    }
}

private fun TopRow.toItem() = TopItem(name, plays)

private fun LibraryCountsRow.toTotals() = LibraryTotals(
    songs, albums, artists, genres, playlists, favourites, phoneSongs, cloudSongs, totalMs, totalBytes, neverPlayed,
)

/** Splits the sums by kind and network. */
internal fun dataTotals(rows: List<DataSumRow>): DataTotals {
    fun use(kind: DataKind, pick: (DataSumRow) -> Long): DataUse {
        val mine = rows.filter { it.kind == kind.name.lowercase() }
        return DataUse(
            wifiBytes = mine.filter { it.network == "wifi" }.sumOf(pick),
            mobileBytes = mine.filter { it.network == "mobile" }.sumOf(pick),
        )
    }
    return DataTotals(
        streamedLifetime = use(DataKind.STREAM) { it.lifetime },
        streamedMonth = use(DataKind.STREAM) { it.month },
        downloadedLifetime = use(DataKind.DOWNLOAD) { it.lifetime },
        downloadedMonth = use(DataKind.DOWNLOAD) { it.month },
    )
}
