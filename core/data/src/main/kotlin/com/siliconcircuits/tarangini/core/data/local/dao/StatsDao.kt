/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.local.dao

import androidx.room3.Dao
import androidx.room3.Query

/**
 * The counts of one source. A source is a kind (`LOCAL` or `STORAGE`) and, for a storage source,
 * the start of the address of its songs; the phone has an empty start, which every address has.
 */
@Dao
internal interface StatsDao {
    @Query(
        """
        SELECT COUNT(*) FROM songs
        WHERE source = :kind AND missing_since IS NULL AND substr(source_id, 1, length(:start)) = :start
        """,
    )
    suspend fun songs(kind: String, start: String): Int

    @Query(
        """
        SELECT COUNT(DISTINCT album_id) FROM songs
        WHERE source = :kind AND missing_since IS NULL AND substr(source_id, 1, length(:start)) = :start
        """,
    )
    suspend fun albums(kind: String, start: String): Int

    @Query(
        """
        SELECT COUNT(DISTINCT sa.artist_id) FROM song_artists sa JOIN songs s ON s.id = sa.song_id
        WHERE s.source = :kind AND s.missing_since IS NULL AND substr(s.source_id, 1, length(:start)) = :start
        """,
    )
    suspend fun artists(kind: String, start: String): Int
}
