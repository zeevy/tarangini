/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.local.dao

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Query
import com.siliconcircuits.tarangini.core.data.local.entity.ListeningDayEntity
import kotlinx.coroutines.flow.Flow

/** The sums of one kind and network of bytes: all days, and the days from a start on. */
internal data class DataSumRow(val kind: String, val network: String, val lifetime: Long, val month: Long)

/** The counters of time heard and of bytes read. A day is the local date as days since 1970. */
@Dao
internal interface UsageDao {
    @Query(
        """
        INSERT INTO listening_days(day, listened_ms, car_ms, songs_played) VALUES(:day, :ms, :carMs, :plays)
        ON CONFLICT(day) DO UPDATE SET listened_ms = listened_ms + :ms, car_ms = car_ms + :carMs,
            songs_played = songs_played + :plays
        """,
    )
    suspend fun addDay(day: Long, ms: Long, carMs: Long, plays: Int)

    /** Adds time to a song that has a play row. A song with none has no play to add it to. */
    @Query("UPDATE song_plays SET listened_ms = listened_ms + :ms WHERE song_id = :songId")
    suspend fun addSongTime(songId: Long, ms: Long)

    @Query(
        """
        INSERT INTO data_days(day, kind, network, bytes) VALUES(:day, :kind, :network, :bytes)
        ON CONFLICT(day, kind, network) DO UPDATE SET bytes = bytes + :bytes
        """,
    )
    suspend fun addBytes(day: Long, kind: String, network: String, bytes: Long)

    @Query("SELECT * FROM listening_days ORDER BY day")
    fun listeningDays(): Flow<List<ListeningDayEntity>>

    @Query(
        """
        SELECT kind, network, COALESCE(SUM(bytes), 0) AS lifetime,
               COALESCE(SUM(CASE WHEN day >= :monthStart THEN bytes ELSE 0 END), 0) AS month
        FROM data_days GROUP BY kind, network
        """,
    )
    fun dataSums(monthStart: Long): Flow<List<DataSumRow>>

    @Query("DELETE FROM listening_days")
    suspend fun clearListening()

    @Query("DELETE FROM data_days")
    suspend fun clearData()
}
