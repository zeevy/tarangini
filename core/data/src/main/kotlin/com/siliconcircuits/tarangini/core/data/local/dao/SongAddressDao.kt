/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.local.dao

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Query
import com.siliconcircuits.tarangini.core.data.local.entity.SongSource

/**
 * Reads by and of media addresses. The addresses of the song lists of [LibraryDao]: each query has
 * the same rows, joins and order as the list it stands for, and reads only the two columns an
 * address is made of. And the version of the file behind one address.
 */
@Dao
internal interface SongAddressDao {
    /** The songs by title, as `LibraryDao.songsByTitle`. */
    @Query(
        """
            SELECT s.source, s.source_id
            FROM songs s
            JOIN artists ar ON ar.id = s.artist_id
            JOIN albums al ON al.id = s.album_id
            WHERE s.missing_since IS NULL
            ORDER BY s.title_key, s.id
        """,
    )
    suspend fun byTitle(): List<SongAddress>

    /** The songs by artist, as `LibraryDao.songsByArtist`. */
    @Query(
        """
            SELECT s.source, s.source_id
            FROM songs s
            JOIN artists ar ON ar.id = s.artist_id
            JOIN albums al ON al.id = s.album_id
            WHERE s.missing_since IS NULL
            ORDER BY ar.name_key, ar.id, s.title_key, s.id
        """,
    )
    suspend fun byArtist(): List<SongAddress>

    /** The songs by album, as `LibraryDao.songsByAlbum`. */
    @Query(
        """
            SELECT s.source, s.source_id
            FROM songs s
            JOIN artists ar ON ar.id = s.artist_id
            JOIN albums al ON al.id = s.album_id
            WHERE s.missing_since IS NULL
            ORDER BY al.title_key, al.id, s.disc_number, s.track_number, s.id
        """,
    )
    suspend fun byAlbum(): List<SongAddress>

    /** The songs newest first, as `LibraryDao.songsByDateAdded`. */
    @Query(
        """
            SELECT s.source, s.source_id
            FROM songs s
            JOIN artists ar ON ar.id = s.artist_id
            JOIN albums al ON al.id = s.album_id
            WHERE s.missing_since IS NULL
            ORDER BY s.date_added DESC, s.id DESC
        """,
    )
    suspend fun byDateAdded(): List<SongAddress>

    /** The songs by length, as `LibraryDao.songsByDuration`. */
    @Query(
        """
            SELECT s.source, s.source_id
            FROM songs s
            JOIN artists ar ON ar.id = s.artist_id
            JOIN albums al ON al.id = s.album_id
            WHERE s.missing_since IS NULL
            ORDER BY s.duration_ms, s.id
        """,
    )
    suspend fun byDuration(): List<SongAddress>

    /** The songs of an album, as `LibraryDao.songsOfAlbum`. */
    @Query(
        """
            SELECT s.source, s.source_id
            FROM songs s
            JOIN artists ar ON ar.id = s.artist_id
            JOIN albums al ON al.id = s.album_id
            WHERE s.album_id = :albumId AND s.missing_since IS NULL
            ORDER BY s.disc_number, s.track_number, s.title_key, s.id
        """,
    )
    suspend fun ofAlbum(albumId: Long): List<SongAddress>

    /** The songs of an artist, as `LibraryDao.songsOfArtist`. */
    @Query(
        """
            SELECT s.source, s.source_id
            FROM songs s
            JOIN artists ar ON ar.id = s.artist_id
            JOIN albums al ON al.id = s.album_id
            WHERE s.missing_since IS NULL AND s.id IN (
                SELECT sa.song_id FROM song_artists sa WHERE sa.artist_id = :artistId
                UNION SELECT whole.id FROM songs whole WHERE whole.artist_id = :artistId
            )
            ORDER BY s.title_key, s.id
        """,
    )
    suspend fun ofArtist(artistId: Long): List<SongAddress>

    /** The songs of a folder, as `LibraryDao.songsInFolder`. */
    @Query(
        """
            SELECT s.source, s.source_id
            FROM songs s
            JOIN artists ar ON ar.id = s.artist_id
            JOIN albums al ON al.id = s.album_id
            WHERE s.folder_id = :folderId AND s.missing_since IS NULL
            ORDER BY s.file_name, s.id
        """,
    )
    suspend fun inFolder(folderId: Long): List<SongAddress>

    /** The songs of a folder and of every folder below it, as `LibraryDao.songsUnderFolder`. */
    @Query(
        """
            WITH RECURSIVE tree(id) AS (
                SELECT :folderId
                UNION ALL
                SELECT f.id FROM folders f JOIN tree t ON f.parent_id = t.id
            )
            SELECT s.source, s.source_id
            FROM songs s
            JOIN artists ar ON ar.id = s.artist_id
            JOIN albums al ON al.id = s.album_id
            JOIN folders fo ON fo.id = s.folder_id
            WHERE s.folder_id IN (SELECT id FROM tree) AND s.missing_since IS NULL
            ORDER BY fo.path, s.file_name, s.id
        """,
    )
    suspend fun underFolder(folderId: Long): List<SongAddress>

    /** The size and change time of a file that is there, as `size-time`. It blocks, for the load thread. */
    @Query(
        """
            SELECT size_bytes || '-' || date_modified FROM songs
            WHERE source = :source AND source_id = :sourceId AND missing_since IS NULL
        """,
    )
    fun fileVersion(source: SongSource, sourceId: String): String?
}

/** The two columns a media address is made of: where the song comes from and its id there. */
internal data class SongAddress(val source: SongSource, @ColumnInfo(name = "source_id") val sourceId: String)
