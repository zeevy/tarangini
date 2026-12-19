/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.local.migration

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import com.siliconcircuits.tarangini.core.data.local.SearchText

/**
 * Version 4 to 5: the search table also holds the joined initials and the short form of a name.
 *
 * The table has the same columns. Its rows are made again from the songs with [SearchText], so
 * "S.P. Balasubrahmanyam" is found by "sp" and by "spb". The table holds only a copy of the title, the artist
 * and the album of each song; nothing a person made is in it, and no other table is touched.
 */
internal object SearchInitials : Migration(FROM_VERSION, TO_VERSION) {
    private class Row(val id: Long, val title: String, val artist: String, val album: String)

    override suspend fun migrate(connection: SQLiteConnection) {
        val rows = connection.prepare(
            """
            SELECT s.id, s.title, ar.name, al.title
            FROM songs s
            JOIN artists ar ON ar.id = s.artist_id
            JOIN albums al ON al.id = s.album_id
            """.trimIndent(),
        ).use { found ->
            buildList {
                while (found.step()) {
                    add(Row(found.getLong(ID), found.getText(TITLE), found.getText(ARTIST), found.getText(ALBUM)))
                }
            }
        }
        connection.execSQL("DELETE FROM `song_search`")
        connection.prepare("INSERT INTO song_search(rowid, title, artist, album) VALUES (?, ?, ?, ?)").use { insert ->
            rows.forEach { row ->
                insert.reset()
                insert.bindLong(1, row.id)
                // The three texts are the columns after the row id.
                listOf(row.title, row.artist, row.album).forEachIndexed { index, text ->
                    insert.bindText(index + 2, SearchText.indexed(text))
                }
                insert.step()
            }
        }
    }
}

private const val FROM_VERSION = 4
private const val TO_VERSION = 5

// The columns of the query that reads the songs.
private const val ID = 0
private const val TITLE = 1
private const val ARTIST = 2
private const val ALBUM = 3
