/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.local

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.siliconcircuits.tarangini.core.data.local.entity.PlaylistEntity
import com.siliconcircuits.tarangini.core.data.local.entity.SongEntity
import com.siliconcircuits.tarangini.core.data.local.entity.SongSource
import com.siliconcircuits.tarangini.core.data.local.entity.StationEntity
import com.siliconcircuits.tarangini.core.data.local.entity.StationSource
import com.siliconcircuits.tarangini.core.data.local.entity.StationStreamEntity
import com.siliconcircuits.tarangini.core.data.scan.artistNames
import org.robolectric.RuntimeEnvironment

/** A new, empty database in memory. */
internal fun testDatabase(): TaranginiDatabase =
    Room.inMemoryDatabaseBuilder<TaranginiDatabase>(RuntimeEnvironment.getApplication())
        .setDriver(AndroidSQLiteDriver())
        .build()

/** A song row for the artist and album with these ids. */
internal fun songEntity(title: String, sourceId: String, artistId: Long, albumId: Long) = SongEntity(
    source = SongSource.LOCAL,
    sourceId = sourceId,
    title = title,
    titleKey = sortKey(title),
    artistId = artistId,
    albumId = albumId,
    folderId = null,
    fileName = "$title.mp3",
    mimeType = "audio/mpeg",
    durationMs = 180_000,
    sizeBytes = 1,
    trackNumber = null,
    discNumber = null,
    year = null,
    dateAdded = 0,
    dateModified = 0,
)

/** Saves a song with its artist, its single artists and its album, the way a scan does, and returns the song id. */
@Suppress("LongParameterList") // Each test sets only the columns it is about.
internal suspend fun TaranginiDatabase.addSong(
    title: String,
    artist: String = "Artist",
    album: String = "Album",
    sourceId: String = title,
    folderId: Long? = null,
    disc: Int? = null,
    track: Int? = null,
    durationMs: Long = 180_000,
    dateAdded: Long = 0,
    source: SongSource = SongSource.LOCAL,
): Long {
    val library = libraryDao()
    val artistId = library.saveArtist(artist, sortKey(artist))
    val albumId = library.saveAlbum(album, sortKey(album), artistId, year = null)
    val songId = library.saveSong(
        songEntity(title, sourceId, artistId, albumId).copy(
            folderId = folderId,
            discNumber = disc,
            trackNumber = track,
            durationMs = durationMs,
            dateAdded = dateAdded,
            source = source,
        ),
    )
    songArtistDao().setArtists(songId, artistNames(artist).map { library.saveArtist(it, sortKey(it)) })
    return songId
}

/** Saves a station with one stream per entry of [urls] and returns the station id. */
internal suspend fun TaranginiDatabase.addStation(
    name: String,
    uuid: String? = null,
    urls: List<String> = listOf("https://example.org/$name"),
): Long = stationDao().saveStation(
    StationEntity(
        source = if (uuid == null) StationSource.USER else StationSource.RADIO_BROWSER,
        radioBrowserUuid = uuid,
        name = name,
        homepage = null,
        countryCode = null,
        language = null,
        tags = null,
        createdAt = 0,
        updatedAt = 0,
    ),
    urls.map { StationStreamEntity(stationId = 0, position = 0, url = it, codec = null, bitrateKbps = null) },
)

/** Makes an empty playlist and returns its id. */
internal suspend fun TaranginiDatabase.addPlaylist(name: String): Long =
    playlistDao().insertPlaylist(PlaylistEntity(name = name, createdAt = 0, updatedAt = 0))
