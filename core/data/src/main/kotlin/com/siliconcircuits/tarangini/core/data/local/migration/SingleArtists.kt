/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.local.migration

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import com.siliconcircuits.tarangini.core.data.local.sortKey
import com.siliconcircuits.tarangini.core.data.mediastore.artistNames

/**
 * Version 5 to 6: the table `song_artists`, which links each song to the single artists of its tag.
 *
 * It is filled here from the artist name each song already has, divided by [artistNames], so no file
 * is read again. New single artists are added to `artists`; nothing that exists is changed or removed.
 * It uses the split rule of the day it was written; a later change of that rule needs a migration of
 * its own, so an old database and a new one end up the same.
 */
internal object SingleArtists : Migration(FROM_VERSION, TO_VERSION) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `song_artists` (" +
                "`song_id` INTEGER NOT NULL, `artist_id` INTEGER NOT NULL, PRIMARY KEY(`song_id`, `artist_id`), " +
                "FOREIGN KEY(`song_id`) REFERENCES `songs`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
                "FOREIGN KEY(`artist_id`) REFERENCES `artists`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_song_artists_artist_id_song_id` " +
                "ON `song_artists` (`artist_id`, `song_id`)",
        )
        val songs = connection.prepare("SELECT s.id, ar.name FROM songs s JOIN artists ar ON ar.id = s.artist_id")
            .use { found -> buildList { while (found.step()) add(found.getLong(0) to found.getText(1)) } }
        val ids = HashMap<String, Long>()
        val addArtist = connection.prepare(
            "INSERT INTO artists(name, name_key) VALUES (?, ?) ON CONFLICT(name_key) DO NOTHING",
        )
        val findArtist = connection.prepare("SELECT id FROM artists WHERE name_key = ?")
        val link = connection.prepare("INSERT OR IGNORE INTO song_artists(song_id, artist_id) VALUES (?, ?)")
        try {
            songs.forEach { (songId, tag) ->
                artistNames(tag).forEach { name ->
                    val key = sortKey(name)
                    val artistId = ids.getOrPut(key) {
                        addArtist.reset()
                        addArtist.bindText(1, name)
                        addArtist.bindText(2, key)
                        addArtist.step()
                        findArtist.reset()
                        findArtist.bindText(1, key)
                        findArtist.step()
                        findArtist.getLong(0)
                    }
                    link.reset()
                    link.bindLong(1, songId)
                    link.bindLong(2, artistId)
                    link.step()
                }
            }
        } finally {
            addArtist.close()
            findArtist.close()
            link.close()
        }
    }
}

private const val FROM_VERSION = 5
private const val TO_VERSION = 6
