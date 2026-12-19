/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.local

import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Builds a database version from its committed schema file and brings it to
 * the newest version. A new version adds its migration to [migrations] and
 * one test here.
 */
@RunWith(RobolectricTestRunner::class)
class SchemaTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val migrations = TaranginiDatabase.MIGRATIONS

    @get:Rule
    val helper = MigrationTestHelper(
        instrumentation = instrumentation,
        file = instrumentation.targetContext.getDatabasePath("schema-test.db"),
        driver = AndroidSQLiteDriver(),
        databaseClass = TaranginiDatabase::class,
    )

    @Test
    fun `version 1 is built from its committed schema and matches the entities`() = runTest {
        helper.createDatabase(version = 1).close()

        helper.runMigrationsAndValidate(version = 7, migrations = migrations).close()
    }

    @Test
    fun `version 2 makes the search table again and keeps every song, favourite and playlist`() = runTest {
        helper.createDatabase(version = 1).use { old ->
            old.execSQL("INSERT INTO artists(id, name, name_key) VALUES (1, 'అన్నమయ్య', 'a')")
            old.execSQL("INSERT INTO albums(id, title, title_key, artist_id) VALUES (1, 'కీర్తనలు', 'k', 1)")
            listOf(1 to "గోవిందా", 2 to "గానం").forEach { (id, title) ->
                old.execSQL(
                    "INSERT INTO songs(id, source, source_id, title, title_key, artist_id, album_id, file_name, " +
                        "mime_type, duration_ms, size_bytes, date_added, date_modified) " +
                        "VALUES ($id, 'LOCAL', '$id', '$title', 't$id', 1, 1, '$id.mp3', 'audio/mpeg', 1000, 10, 1, 1)",
                )
                old.execSQL("INSERT INTO song_search(rowid, title, artist, album) VALUES ($id, '$title', 'a', 'b')")
            }
            old.execSQL("INSERT INTO favourite_songs(song_id, added_at) VALUES (1, 5)")
            old.execSQL("INSERT INTO playlists(id, name, created_at, updated_at) VALUES (1, 'Morning', 5, 5)")
            old.execSQL(
                "INSERT INTO playlist_items(id, playlist_id, song_id, position, added_at) VALUES (1, 1, 2, 0, 5)",
            )
        }

        helper.runMigrationsAndValidate(version = 3, migrations = migrations).use { now ->
            assertEquals(listOf(1L, 2L), now.longs("SELECT id FROM songs ORDER BY id"))
            assertEquals(listOf(1L), now.longs("SELECT song_id FROM favourite_songs"))
            assertEquals(listOf(2L), now.longs("SELECT song_id FROM playlist_items WHERE playlist_id = 1"))
            // The table is filled from the songs: the artist of the old row was "a".
            assertEquals(
                listOf(1L, 2L),
                now.longs("SELECT rowid FROM song_search WHERE song_search MATCH 'artist:అన్న*'"),
            )
            // A word is whole now: the start "గా" is not the start of "గోవిందా".
            assertEquals(listOf(2L), now.longs("SELECT rowid FROM song_search WHERE song_search MATCH '\"గా*\"'"))
        }
    }

    @Test
    fun `version 3 adds empty genre tables and leaves the songs as they are`() = runTest {
        helper.createDatabase(version = 2).use { old ->
            old.execSQL("INSERT INTO artists(id, name, name_key) VALUES (1, 'Ravi', 'ravi')")
            old.execSQL("INSERT INTO albums(id, title, title_key, artist_id) VALUES (1, 'Morning', 'morning', 1)")
            old.execSQL(
                "INSERT INTO songs(id, source, source_id, title, title_key, artist_id, album_id, file_name, " +
                    "mime_type, duration_ms, size_bytes, date_added, date_modified) " +
                    "VALUES (1, 'LOCAL', '1', 'Raga', 'raga', 1, 1, '1.mp3', 'audio/mpeg', 1000, 10, 1, 1)",
            )
        }

        helper.runMigrationsAndValidate(version = 3, migrations = migrations).use { now ->
            assertEquals(listOf(1L), now.longs("SELECT id FROM songs"))
            assertEquals(listOf(0L), now.longs("SELECT COUNT(*) FROM genres"))
            assertEquals(listOf(0L), now.longs("SELECT COUNT(*) FROM song_genres"))
        }
    }

    @Test
    fun `version 4 keeps the saved queue and gives it no source`() = runTest {
        helper.createDatabase(version = 3).use { old ->
            old.execSQL(
                "INSERT INTO resume_state(id, queue_position, position_ms, station_id, shuffle, repeat_mode) " +
                    "VALUES (0, 2, 1500, NULL, 1, 'ALL')",
            )
        }

        helper.runMigrationsAndValidate(version = 5, migrations = migrations).use { now ->
            assertEquals(listOf(2L), now.longs("SELECT queue_position FROM resume_state"))
            assertEquals(listOf(1L), now.longs("SELECT COUNT(*) FROM resume_state WHERE source_kind IS NULL"))
            assertEquals(listOf(1L), now.longs("SELECT COUNT(*) FROM resume_state WHERE source_name IS NULL"))
        }
    }

    @Test
    fun `version 5 fills the search table again with the joined initials and keeps the songs`() = runTest {
        helper.createDatabase(version = 4).use { old ->
            old.execSQL("INSERT INTO artists(id, name, name_key) VALUES (1, 'S.P. Balasubrahmanyam', 's.p.')")
            old.execSQL("INSERT INTO albums(id, title, title_key, artist_id) VALUES (1, 'Hits', 'hits', 1)")
            old.execSQL(
                "INSERT INTO songs(id, source, source_id, title, title_key, artist_id, album_id, file_name, " +
                    "mime_type, duration_ms, size_bytes, date_added, date_modified) " +
                    "VALUES (1, 'LOCAL', '1', 'Ee Reyi', 'ee reyi', 1, 1, '1.mp3', 'audio/mpeg', 1000, 10, 1, 1)",
            )
            old.execSQL("INSERT INTO song_search(rowid, title, artist, album) VALUES (1, 'Ee Reyi', 'S.P. B', 'Hits')")
            old.execSQL("INSERT INTO favourite_songs(song_id, added_at) VALUES (1, 5)")
        }

        helper.runMigrationsAndValidate(version = 5, migrations = migrations).use { now ->
            assertEquals(listOf(1L), now.longs("SELECT id FROM songs"))
            assertEquals(listOf(1L), now.longs("SELECT song_id FROM favourite_songs"))
            assertEquals(listOf(1L), now.longs("SELECT COUNT(*) FROM song_search"))
            assertEquals(listOf(1L), now.longs("SELECT rowid FROM song_search WHERE song_search MATCH 'artist:sp*'"))
            assertEquals(listOf(1L), now.longs("SELECT rowid FROM song_search WHERE song_search MATCH 'artist:balas*'"))
        }
    }

    @Test
    fun `version 6 links each song to the single artists of its tag and keeps the songs`() = runTest {
        helper.createDatabase(version = 5).use { old ->
            old.execSQL(
                "INSERT INTO artists(id, name, name_key) VALUES (1, 'Hari, Ravi Shankar', 'hari, ravi shankar')",
            )
            old.execSQL("INSERT INTO artists(id, name, name_key) VALUES (2, 'Ravi Shankar', 'ravi shankar')")
            old.execSQL("INSERT INTO albums(id, title, title_key, artist_id) VALUES (1, 'Duets', 'duets', 1)")
            listOf(1 to 1, 2 to 2).forEach { (song, artist) ->
                old.execSQL(
                    "INSERT INTO songs(id, source, source_id, title, title_key, artist_id, album_id, file_name, " +
                        "mime_type, duration_ms, size_bytes, date_added, date_modified) " +
                        "VALUES ($song, 'LOCAL', '$song', 'S$song', 's$song', $artist, 1, '$song.mp3', 'audio/mpeg', " +
                        "1000, 10, 1, 1)",
                )
            }
            old.execSQL("INSERT INTO favourite_songs(song_id, added_at) VALUES (1, 5)")
        }

        helper.runMigrationsAndValidate(version = 6, migrations = migrations).use { now ->
            assertEquals(listOf(1L, 2L), now.longs("SELECT id FROM songs ORDER BY id"))
            assertEquals(listOf(1L), now.longs("SELECT song_id FROM favourite_songs"))
            assertEquals(listOf(1L, 2L), now.longs("SELECT artist_id FROM songs ORDER BY id"))
            // The duet is under Hari and under the Ravi Shankar that already existed; the solo song only under him.
            val hari = now.longs("SELECT id FROM artists WHERE name_key = 'hari'").single()
            assertEquals(listOf(1L), now.longs("SELECT song_id FROM song_artists WHERE artist_id = $hari"))
            assertEquals(
                listOf(1L, 2L),
                now.longs("SELECT song_id FROM song_artists WHERE artist_id = 2 ORDER BY song_id"),
            )
            assertEquals(listOf(3L), now.longs("SELECT COUNT(*) FROM song_artists"))
        }
    }

    @Test
    fun `version 7 adds the empty counters and gives each play no time heard`() = runTest {
        helper.createDatabase(version = 6).use { old ->
            old.execSQL("INSERT INTO artists(id, name, name_key) VALUES (1, 'A', 'a')")
            old.execSQL("INSERT INTO albums(id, title, title_key, artist_id) VALUES (1, 'Al', 'al', 1)")
            old.execSQL(
                "INSERT INTO songs(id, source, source_id, title, title_key, artist_id, album_id, file_name, " +
                    "mime_type, duration_ms, size_bytes, date_added, date_modified) " +
                    "VALUES (1, 'LOCAL', '1', 'S', 's', 1, 1, '1.mp3', 'audio/mpeg', 1000, 10, 1, 1)",
            )
            old.execSQL("INSERT INTO song_plays(song_id, play_count, last_played_at) VALUES (1, 4, 9)")
        }

        helper.runMigrationsAndValidate(version = 7, migrations = migrations).use { now ->
            assertEquals(listOf(4L), now.longs("SELECT play_count FROM song_plays WHERE song_id = 1"))
            assertEquals(listOf(0L), now.longs("SELECT listened_ms FROM song_plays WHERE song_id = 1"))
            assertEquals(listOf(0L), now.longs("SELECT COUNT(*) FROM listening_days"))
            assertEquals(listOf(0L), now.longs("SELECT COUNT(*) FROM data_days"))
        }
    }

    private fun SQLiteConnection.longs(sql: String): List<Long> = prepare(sql).use { rows ->
        buildList { while (rows.step()) add(rows.getLong(0)) }
    }
}
