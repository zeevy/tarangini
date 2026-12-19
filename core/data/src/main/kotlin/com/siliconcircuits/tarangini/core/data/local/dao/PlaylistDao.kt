/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.local.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import com.siliconcircuits.tarangini.core.data.local.entity.PlaylistEntity

/** Reads and writes playlists and the songs in them. */
@Dao
internal abstract class PlaylistDao {
    @Insert
    abstract suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name, updated_at = :at WHERE id = :playlistId")
    abstract suspend fun renamePlaylist(playlistId: Long, name: String, at: Long)

    /** Removes a playlist and its places. The songs stay in the library. */
    @Query("DELETE FROM playlists WHERE id = :playlistId")
    abstract suspend fun deletePlaylist(playlistId: Long)

    /** Every playlist by name. A user has few playlists, so the list is not paged. */
    @Query(
        """
            SELECT p.*,
            (
            SELECT COUNT(*) FROM playlist_items i
            JOIN songs s ON s.id = i.song_id
            WHERE i.playlist_id = p.id AND s.missing_since IS NULL
            ) AS song_count
            FROM playlists p
            ORDER BY p.name COLLATE NOCASE, p.id
        """,
    )
    abstract suspend fun playlists(): List<PlaylistRow>

    /**
     * Adds a song at the end of a playlist and returns the id of its place.
     * One statement, so two adds at once cannot get the same place. A song
     * or a playlist that is gone adds nothing.
     */
    @Query(
        """
            INSERT INTO playlist_items(playlist_id, song_id, position, added_at)
            SELECT p.id, s.id,
            (SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_items WHERE playlist_id = p.id),
            :at
            FROM playlists p, songs s WHERE p.id = :playlistId AND s.id = :songId
        """,
    )
    abstract suspend fun addItem(playlistId: Long, songId: Long, at: Long): Long

    /** The id of every place of a playlist in its order, also of a song whose file is gone. */
    @Query("SELECT id FROM playlist_items WHERE playlist_id = :playlistId ORDER BY position, id")
    abstract suspend fun itemIds(playlistId: Long): List<Long>

    @Query("DELETE FROM playlist_items WHERE id = :itemId")
    abstract suspend fun removeItem(itemId: Long)

    /**
     * The songs of a playlist in its order. A song whose file is gone keeps
     * its place and is left out until the file is back.
     */
    @Query(
        """
            SELECT i.id AS item_id, s.*, ar.name AS artist_name, al.title AS album_title
            FROM playlist_items i
            JOIN songs s ON s.id = i.song_id
            JOIN artists ar ON ar.id = s.artist_id
            JOIN albums al ON al.id = s.album_id
            WHERE i.playlist_id = :playlistId AND s.missing_since IS NULL
            ORDER BY i.position, i.id
            LIMIT :limit OFFSET :offset
        """,
    )
    abstract suspend fun items(playlistId: Long, limit: Int, offset: Int): List<PlaylistSongRow>

    /** Takes out the places in [removed] and puts those named in [order] in that order, as one change. */
    @Transaction
    open suspend fun editItems(playlistId: Long, order: List<Long>, removed: Set<Long>) {
        val (gone, kept) = itemIds(playlistId).partition { it in removed }
        gone.forEach { removeItem(it) }
        val named = order.toCollection(LinkedHashSet()).apply { retainAll(kept.toHashSet()) }
        // The named places share out the places they had among them; the others do not move.
        val next = named.iterator()
        kept.forEachIndexed { index, itemId ->
            setItemPosition(playlistId, if (itemId in named) next.next() else itemId, index)
        }
    }

    @Query("UPDATE playlist_items SET position = :position WHERE id = :itemId AND playlist_id = :playlistId")
    protected abstract suspend fun setItemPosition(playlistId: Long, itemId: Long, position: Int)
}
