/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.repository

import com.siliconcircuits.tarangini.core.data.common.TimeSource
import com.siliconcircuits.tarangini.core.data.local.dao.HistoryDao
import com.siliconcircuits.tarangini.core.data.local.dao.UsageDao
import com.siliconcircuits.tarangini.core.data.mapper.toSong
import com.siliconcircuits.tarangini.core.data.stats.dayOf
import com.siliconcircuits.tarangini.core.domain.model.Page
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.domain.model.SongPlays
import com.siliconcircuits.tarangini.core.domain.repository.PlayHistory
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The play history from the database of the app. */
internal class DefaultPlayHistory @Inject constructor(
    private val history: HistoryDao,
    private val usage: UsageDao,
    private val time: TimeSource,
) : PlayHistory {
    override suspend fun songPlayed(songId: Long) {
        val now = time.nowMs()
        history.recordSongPlay(songId, now)
        usage.addDay(dayOf(now), 0, 0, 1)
    }

    override suspend fun addListened(songId: Long?, ms: Long, carMs: Long) {
        if (ms <= 0) return
        usage.addDay(dayOf(time.nowMs()), ms, carMs.coerceIn(0, ms), 0)
        if (songId != null) usage.addSongTime(songId, ms)
    }

    override suspend fun recentSongs(limit: Int): List<Song> =
        history.recentSongs(limit.coerceIn(1, PlayHistory.MAX_RECENT)).map { it.toSong() }

    override suspend fun mostPlayedSongs(limit: Int): List<Song> =
        history.mostPlayedSongs(limit.coerceIn(1, PlayHistory.MAX_RECENT)).map { it.toSong() }

    override suspend fun neverPlayedSongs(page: Page): List<Song> =
        history.neverPlayedSongs(page.limit, page.offset).map { it.toSong() }

    override suspend fun playsOf(songId: Long): SongPlays =
        history.songPlay(songId)?.let { SongPlays(it.playCount, it.lastPlayedAt) } ?: SongPlays()

    override fun changes(): Flow<Unit> = history.songPlaysCounted().map { }

    override suspend fun clear() {
        history.clearSongPlays()
        usage.clearListening()
    }
}
