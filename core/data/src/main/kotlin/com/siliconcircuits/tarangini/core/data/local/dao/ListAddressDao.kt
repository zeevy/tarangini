/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.local.dao

import androidx.room3.Dao
import androidx.room3.Query

/**
 * The media addresses of the personal song lists: favourites, playlists and genres. Each query has
 * the same rows, joins and order as the list of [FavouriteDao], [PlaylistDao] or [GenreDao] it stands for.
 */
@Dao
internal interface ListAddressDao {
    /** The favourite songs, as `FavouriteDao.favouriteSongs`. */
    @Query(
        """
            SELECT s.source, s.source_id
            FROM favourite_songs f
            JOIN songs s ON s.id = f.song_id
            JOIN artists ar ON ar.id = s.artist_id
            JOIN albums al ON al.id = s.album_id
            WHERE s.missing_since IS NULL
            ORDER BY CASE WHEN :byTitle THEN s.title_key END, f.added_at DESC, f.song_id DESC
        """,
    )
    suspend fun favourites(byTitle: Boolean): List<SongAddress>

    /** The songs of a playlist, as `PlaylistDao.items`. */
    @Query(
        """
            SELECT s.source, s.source_id
            FROM playlist_items i
            JOIN songs s ON s.id = i.song_id
            JOIN artists ar ON ar.id = s.artist_id
            JOIN albums al ON al.id = s.album_id
            WHERE i.playlist_id = :playlistId AND s.missing_since IS NULL
            ORDER BY i.position, i.id
        """,
    )
    suspend fun ofPlaylist(playlistId: Long): List<SongAddress>

    /** The songs of a genre, as `GenreDao.songsOfGenre`. */
    @Query(
        """
            SELECT s.source, s.source_id
            FROM song_genres sg
            JOIN songs s ON s.id = sg.song_id
            JOIN artists ar ON ar.id = s.artist_id
            JOIN albums al ON al.id = s.album_id
            WHERE sg.genre_id = :genreId AND s.missing_since IS NULL
            ORDER BY s.title_key, s.id
        """,
    )
    suspend fun ofGenre(genreId: Long): List<SongAddress>
}
