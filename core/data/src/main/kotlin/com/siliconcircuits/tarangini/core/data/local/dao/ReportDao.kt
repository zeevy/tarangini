/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.local.dao

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

/** The counts of the whole library, in one row. Songs whose file is gone are not counted. */
internal data class LibraryCountsRow(
    val songs: Int,
    val albums: Int,
    val artists: Int,
    val genres: Int,
    val playlists: Int,
    val favourites: Int,
    @ColumnInfo(name = "phone_songs") val phoneSongs: Int,
    @ColumnInfo(name = "cloud_songs") val cloudSongs: Int,
    @ColumnInfo(name = "total_ms") val totalMs: Long,
    @ColumnInfo(name = "total_bytes") val totalBytes: Long,
    @ColumnInfo(name = "never_played") val neverPlayed: Int,
)

/** One name of a top list, with the plays added up. */
internal data class TopRow(val name: String, val plays: Int)

/** The numbers of the Your stats screen that come from the library and the play counts. */
@Dao
internal interface ReportDao {
    @Query(
        """
        SELECT
          (SELECT COUNT(*) FROM songs WHERE missing_since IS NULL) AS songs,
          (SELECT COUNT(DISTINCT album_id) FROM songs WHERE missing_since IS NULL) AS albums,
          (SELECT COUNT(DISTINCT sa.artist_id) FROM song_artists sa JOIN songs s ON s.id = sa.song_id
             WHERE s.missing_since IS NULL) AS artists,
          (SELECT COUNT(DISTINCT sg.genre_id) FROM song_genres sg JOIN songs s ON s.id = sg.song_id
             WHERE s.missing_since IS NULL) AS genres,
          (SELECT COUNT(*) FROM playlists) AS playlists,
          (SELECT COUNT(*) FROM favourite_songs f JOIN songs s ON s.id = f.song_id
             WHERE s.missing_since IS NULL) AS favourites,
          (SELECT COUNT(*) FROM songs WHERE missing_since IS NULL AND source = 'LOCAL') AS phone_songs,
          (SELECT COUNT(*) FROM songs WHERE missing_since IS NULL AND source = 'STORAGE') AS cloud_songs,
          (SELECT COALESCE(SUM(duration_ms), 0) FROM songs WHERE missing_since IS NULL) AS total_ms,
          (SELECT COALESCE(SUM(size_bytes), 0) FROM songs WHERE missing_since IS NULL) AS total_bytes,
          (SELECT COUNT(*) FROM songs s WHERE s.missing_since IS NULL
             AND NOT EXISTS (SELECT 1 FROM song_plays p WHERE p.song_id = s.id)) AS never_played
        """,
    )
    fun counts(): Flow<LibraryCountsRow>

    @Query("SELECT COALESCE(SUM(play_count), 0) FROM song_plays")
    fun playsInAll(): Flow<Int>

    @Query(
        """
        SELECT s.title AS name, p.play_count AS plays FROM song_plays p JOIN songs s ON s.id = p.song_id
        WHERE s.missing_since IS NULL
        ORDER BY p.play_count DESC, p.listened_ms DESC, p.last_played_at DESC LIMIT :limit
        """,
    )
    suspend fun topSongs(limit: Int): List<TopRow>

    @Query(
        """
        SELECT a.name AS name, SUM(p.play_count) AS plays FROM song_plays p
        JOIN songs s ON s.id = p.song_id JOIN song_artists sa ON sa.song_id = s.id JOIN artists a ON a.id = sa.artist_id
        WHERE s.missing_since IS NULL GROUP BY a.id ORDER BY plays DESC, a.name_key LIMIT :limit
        """,
    )
    suspend fun topArtists(limit: Int): List<TopRow>

    @Query(
        """
        SELECT al.title AS name, SUM(p.play_count) AS plays FROM song_plays p
        JOIN songs s ON s.id = p.song_id JOIN albums al ON al.id = s.album_id
        WHERE s.missing_since IS NULL GROUP BY al.id ORDER BY plays DESC, al.title_key LIMIT :limit
        """,
    )
    suspend fun topAlbums(limit: Int): List<TopRow>

    @Query(
        """
        SELECT g.name AS name, SUM(p.play_count) AS plays FROM song_plays p
        JOIN songs s ON s.id = p.song_id JOIN song_genres sg ON sg.song_id = s.id JOIN genres g ON g.id = sg.genre_id
        WHERE s.missing_since IS NULL GROUP BY g.id ORDER BY plays DESC, g.name_key LIMIT :limit
        """,
    )
    suspend fun topGenres(limit: Int): List<TopRow>
}
