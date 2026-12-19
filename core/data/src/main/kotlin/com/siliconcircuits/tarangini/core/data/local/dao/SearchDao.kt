/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.local.dao

import androidx.room3.Dao
import androidx.room3.Query
import com.siliconcircuits.tarangini.core.data.local.FtsQuery
import com.siliconcircuits.tarangini.core.data.local.entity.SongSource

/**
 * The searches of the library through the song search table. A song whose file is gone is never
 * found, and neither are albums and artists that have only such songs.
 */
@Dao
internal abstract class SearchDao {
    /**
     * Songs whose title, artist or album matches [query]. A title that
     * starts with [titleStart] (in the form of a sort key) comes first, then
     * a title that matches [titleQuery], then the rest; inside these by
     * title. Build the queries with [FtsQuery], never from raw text. A
     * [source] keeps only its songs; null keeps every song.
     *
     * The inner query picks the ids and the outer one adds the names, so
     * the names are read for the rows that are returned and not for every
     * match.
     */
    @Query(
        """
            SELECT s.*, ar.name AS artist_name, al.title AS album_title
            FROM (
                SELECT m.id AS id,
                    substr(m.title_key, 1, length(:titleStart)) = :titleStart AS starts,
                    m.id IN (SELECT rowid FROM song_search WHERE song_search MATCH :titleQuery) AS in_title
                FROM song_search
                JOIN songs m ON m.id = song_search.rowid
                WHERE song_search MATCH :query AND m.missing_since IS NULL
                    AND (:source IS NULL OR m.source = :source)
                ORDER BY starts DESC, in_title DESC, m.title_key, m.id
                LIMIT :limit
            ) hit
            JOIN songs s ON s.id = hit.id
            JOIN artists ar ON ar.id = s.artist_id
            JOIN albums al ON al.id = s.album_id
            ORDER BY hit.starts DESC, hit.in_title DESC, s.title_key, s.id
        """,
    )
    abstract suspend fun searchSongs(
        query: String,
        titleQuery: String,
        titleStart: String,
        limit: Int,
        source: SongSource?,
    ): List<SongRow>

    /**
     * The ids and source ids of the songs of [source] that [searchSongs]
     * finds, in the same order, at most [limit]. It reads no names, so a
     * caller can pick from many matches before it reads the rows.
     */
    @Query(
        """
            SELECT m.id AS id, m.source_id AS source_id
            FROM song_search
            JOIN songs m ON m.id = song_search.rowid
            WHERE song_search MATCH :query AND m.missing_since IS NULL AND m.source = :source
            ORDER BY substr(m.title_key, 1, length(:titleStart)) = :titleStart DESC,
                m.id IN (SELECT rowid FROM song_search WHERE song_search MATCH :titleQuery) DESC,
                m.title_key, m.id
            LIMIT :limit
        """,
    )
    abstract suspend fun searchSongHits(
        query: String,
        titleQuery: String,
        titleStart: String,
        limit: Int,
        source: SongSource,
    ): List<SearchHit>

    /**
     * Albums with a song that can be played and matches [albumQuery], which
     * looks only at the album title. A title that starts with [titleStart]
     * comes first; inside that by title. The songs are counted only for the
     * albums that are returned, all of them, whatever their source. A
     * [source] keeps only the albums with a matching song of that source.
     */
    @Query(
        """
            SELECT t.*,
            (SELECT COUNT(*) FROM songs s WHERE s.album_id = t.id AND s.missing_since IS NULL) AS song_count,
            (SELECT s.source FROM songs s WHERE s.album_id = t.id AND s.missing_since IS NULL
                ORDER BY s.disc_number, s.track_number, s.id LIMIT 1) AS cover_source,
            (SELECT s.source_id FROM songs s WHERE s.album_id = t.id AND s.missing_since IS NULL
                ORDER BY s.disc_number, s.track_number, s.id LIMIT 1) AS cover_source_id
            FROM (
                SELECT al.*, ar.name AS artist_name
                FROM albums al
                JOIN artists ar ON ar.id = al.artist_id
                WHERE al.id IN (
                    SELECT s.album_id FROM song_search JOIN songs s ON s.id = song_search.rowid
                    WHERE song_search MATCH :albumQuery AND s.missing_since IS NULL
                        AND (:source IS NULL OR s.source = :source)
                )
                ORDER BY substr(al.title_key, 1, length(:titleStart)) = :titleStart DESC, al.title_key, al.id
                LIMIT :limit
            ) t
            ORDER BY substr(t.title_key, 1, length(:titleStart)) = :titleStart DESC, t.title_key, t.id
        """,
    )
    abstract suspend fun searchAlbums(
        albumQuery: String,
        titleStart: String,
        limit: Int,
        source: SongSource?,
    ): List<AlbumRow>

    /**
     * Single artists with a song that can be played and whose artist tag
     * matches [artistQuery]. Of a tag with several artists only the ones
     * whose own name holds [nameStart] are kept, so "Ravi" does not list
     * the other artists of a duet; a song with one artist keeps it, so a
     * search by initials still finds it. A name that starts with
     * [nameStart] comes first; inside that by name. The songs are counted
     * only for the artists that are returned, all of them, whatever their
     * source. A [source] keeps only the artists with a matching song of it.
     */
    @Query(
        """
            SELECT t.*,
            (SELECT COUNT(*) FROM song_artists sa JOIN songs s ON s.id = sa.song_id
                WHERE sa.artist_id = t.id AND s.missing_since IS NULL) AS song_count,
            (SELECT COUNT(*) FROM albums al
                WHERE al.id IN (
                    SELECT own.id FROM albums own WHERE own.artist_id = t.id
                    UNION SELECT s.album_id FROM song_artists sa JOIN songs s ON s.id = sa.song_id
                        WHERE sa.artist_id = t.id
                    UNION SELECT s.album_id FROM songs s WHERE s.artist_id = t.id AND s.missing_since IS NULL
                )
                AND EXISTS (SELECT 1 FROM songs s WHERE s.album_id = al.id AND s.missing_since IS NULL)) AS album_count
            FROM (
                SELECT ar.*
                FROM artists ar
                WHERE ar.id IN (
                    SELECT sa.artist_id FROM song_search
                    JOIN songs s ON s.id = song_search.rowid
                    JOIN song_artists sa ON sa.song_id = s.id
                    WHERE song_search MATCH :artistQuery AND s.missing_since IS NULL
                        AND (:source IS NULL OR s.source = :source)
                        AND (sa.artist_id = s.artist_id OR instr(
                            (SELECT one.name_key FROM artists one WHERE one.id = sa.artist_id), :nameStart
                        ) > 0)
                )
                ORDER BY substr(ar.name_key, 1, length(:nameStart)) = :nameStart DESC, ar.name_key, ar.id
                LIMIT :limit
            ) t
            ORDER BY substr(t.name_key, 1, length(:nameStart)) = :nameStart DESC, t.name_key, t.id
        """,
    )
    abstract suspend fun searchArtists(
        artistQuery: String,
        nameStart: String,
        limit: Int,
        source: SongSource?,
    ): List<ArtistRow>

    /**
     * Songs that hold every one of the three words somewhere in the title, the artist or the album,
     * also in the middle of a word, by title. The words are lower case, and an empty word holds in
     * every text, so fewer words leave the rest empty. It reads every song, which the full text
     * table cannot do for the middle of a word.
     */
    @Query(
        """
            SELECT m.id AS id, m.source_id AS source_id
            FROM (
                SELECT s.id, s.source_id, s.title_key,
                    s.title_key || ' ' || ar.name_key || ' ' || al.title_key AS text
                FROM songs s
                JOIN artists ar ON ar.id = s.artist_id
                JOIN albums al ON al.id = s.album_id
                WHERE s.missing_since IS NULL AND (:source IS NULL OR s.source = :source)
            ) m
            WHERE instr(m.text, :word1) > 0 AND instr(m.text, :word2) > 0
                AND instr(m.text, :word3) > 0
            ORDER BY m.title_key, m.id
            LIMIT :limit
        """,
    )
    abstract suspend fun songHitsInside(
        word1: String,
        word2: String,
        word3: String,
        limit: Int,
        source: SongSource?,
    ): List<SearchHit>

    /** The rows of the songs with these ids, in no order. */
    @Query(
        """
            SELECT s.*, ar.name AS artist_name, al.title AS album_title
            FROM songs s
            JOIN artists ar ON ar.id = s.artist_id
            JOIN albums al ON al.id = s.album_id
            WHERE s.id IN (:ids)
        """,
    )
    abstract suspend fun songs(ids: List<Long>): List<SongRow>

    /** [searchAlbums] for words that may be in the middle of a word of the album title. See [songHitsInside]. */
    @Query(
        """
            SELECT t.*,
            (SELECT COUNT(*) FROM songs s WHERE s.album_id = t.id AND s.missing_since IS NULL) AS song_count,
            (SELECT s.source FROM songs s WHERE s.album_id = t.id AND s.missing_since IS NULL
                ORDER BY s.disc_number, s.track_number, s.id LIMIT 1) AS cover_source,
            (SELECT s.source_id FROM songs s WHERE s.album_id = t.id AND s.missing_since IS NULL
                ORDER BY s.disc_number, s.track_number, s.id LIMIT 1) AS cover_source_id
            FROM (
                SELECT al.*, ar.name AS artist_name
                FROM albums al
                JOIN artists ar ON ar.id = al.artist_id
                WHERE instr(al.title_key, :word1) > 0 AND instr(al.title_key, :word2) > 0
                    AND instr(al.title_key, :word3) > 0
                    AND al.id IN (
                        SELECT s.album_id FROM songs s
                        WHERE s.missing_since IS NULL AND (:source IS NULL OR s.source = :source)
                    )
                ORDER BY al.title_key, al.id
                LIMIT :limit
            ) t
            ORDER BY t.title_key, t.id
        """,
    )
    abstract suspend fun albumsInside(
        word1: String,
        word2: String,
        word3: String,
        limit: Int,
        source: SongSource?,
    ): List<AlbumRow>

    /** [searchArtists] for words that may be in the middle of a word of the name. See [songHitsInside]. */
    @Query(
        """
            SELECT t.*,
            (SELECT COUNT(*) FROM song_artists sa JOIN songs s ON s.id = sa.song_id
                WHERE sa.artist_id = t.id AND s.missing_since IS NULL) AS song_count,
            (SELECT COUNT(*) FROM albums al
                WHERE al.id IN (
                    SELECT own.id FROM albums own WHERE own.artist_id = t.id
                    UNION SELECT s.album_id FROM song_artists sa JOIN songs s ON s.id = sa.song_id
                        WHERE sa.artist_id = t.id
                    UNION SELECT s.album_id FROM songs s WHERE s.artist_id = t.id AND s.missing_since IS NULL
                )
                AND EXISTS (SELECT 1 FROM songs s WHERE s.album_id = al.id AND s.missing_since IS NULL)) AS album_count
            FROM (
                SELECT ar.*
                FROM artists ar
                WHERE instr(ar.name_key, :word1) > 0 AND instr(ar.name_key, :word2) > 0
                    AND instr(ar.name_key, :word3) > 0
                    AND ar.id IN (
                        SELECT sa.artist_id FROM song_artists sa
                        JOIN songs s ON s.id = sa.song_id
                        WHERE s.missing_since IS NULL AND (:source IS NULL OR s.source = :source)
                    )
                ORDER BY ar.name_key, ar.id
                LIMIT :limit
            ) t
            ORDER BY t.name_key, t.id
        """,
    )
    abstract suspend fun artistsInside(
        word1: String,
        word2: String,
        word3: String,
        limit: Int,
        source: SongSource?,
    ): List<ArtistRow>

    /**
     * Every song title, artist name and album title of the songs whose file is there, each once, at
     * most [limit]. Read only after a search found nothing, to look for the nearest name.
     */
    @Query(
        """
            SELECT s.title AS name FROM songs s WHERE s.missing_since IS NULL AND s.title != ''
            UNION
            SELECT ar.name FROM artists ar
            WHERE ar.name != '' AND ar.id IN (
                SELECT sa.artist_id FROM song_artists sa
                JOIN songs s ON s.id = sa.song_id
                WHERE s.missing_since IS NULL
            )
            UNION
            SELECT al.title FROM albums al
            WHERE al.title != '' AND al.id IN (SELECT s.album_id FROM songs s WHERE s.missing_since IS NULL)
            LIMIT :limit
        """,
    )
    abstract suspend fun names(limit: Int): List<String>
}
