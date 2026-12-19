/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.local.dao

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Transaction

/** Writes the single artists of each song (table `song_artists`). The scan calls it with each song it saves. */
@Dao
internal abstract class SongArtistDao {
    /** Makes [artistIds] the single artists of the song [songId], in place of the ones it had. */
    @Transaction
    open suspend fun setArtists(songId: Long, artistIds: List<Long>) {
        clearArtists(songId)
        artistIds.forEach { addArtist(songId, it) }
    }

    @Query("DELETE FROM song_artists WHERE song_id = :songId")
    protected abstract suspend fun clearArtists(songId: Long)

    @Query("INSERT OR IGNORE INTO song_artists(song_id, artist_id) VALUES (:songId, :artistId)")
    protected abstract suspend fun addArtist(songId: Long, artistId: Long)
}
