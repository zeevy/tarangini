/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.repository

import com.siliconcircuits.tarangini.core.data.local.addSong
import com.siliconcircuits.tarangini.core.data.local.testDatabase
import com.siliconcircuits.tarangini.core.domain.model.Page
import com.siliconcircuits.tarangini.core.domain.model.SongPlays
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DefaultPlayHistoryTest {
    private val database = testDatabase()
    private var now = 1_000L
    private val history = DefaultPlayHistory(database.historyDao(), database.usageDao()) { now++ }

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `recent songs come newest first, each song once, and the plays are counted`() = runTest {
        val first = database.addSong("First", sourceId = "1")
        val second = database.addSong("Second", sourceId = "2")

        listOf(first, second, first).forEach { history.songPlayed(it) }

        assertEquals(listOf("First", "Second"), history.recentSongs().map { it.title })
        assertEquals(listOf("First"), history.recentSongs(limit = 1).map { it.title })
        assertEquals(listOf("First", "Second"), database.historyDao().mostPlayedSongs(10).map { it.song.title })
    }

    @Test
    fun `most played songs come by their plays, and songs with the same count by the last play`() = runTest {
        val once = database.addSong("Once", sourceId = "1")
        val often = database.addSong("Often", sourceId = "2")
        val late = database.addSong("Late", sourceId = "3")

        listOf(once, often, often, late).forEach { history.songPlayed(it) }

        assertEquals(listOf("Often", "Late", "Once"), history.mostPlayedSongs().map { it.title })
        assertEquals(listOf("Often"), history.mostPlayedSongs(limit = 1).map { it.title })
    }

    @Test
    fun `a song that is not there is not counted, and a clear forgets every play`() = runTest {
        val song = database.addSong("Song", sourceId = "3")
        history.songPlayed(song)
        history.songPlayed(song + 100)
        val before = history.recentSongs().map { it.title }

        history.clear()
        history.changes().first()

        assertEquals(listOf("Song"), before)
        assertEquals(emptyList<String>(), history.recentSongs().map { it.title })
    }

    @Test
    fun `the plays of one song are its count and last time, and none for a song never played`() = runTest {
        val song = database.addSong("Song", sourceId = "7")
        val other = database.addSong("Other", sourceId = "8")
        history.songPlayed(song)
        history.songPlayed(song)

        assertEquals(SongPlays(count = 2, lastPlayedAt = 1_001L), history.playsOf(song))
        assertEquals(SongPlays(), history.playsOf(other))

        history.clear()

        assertEquals(SongPlays(), history.playsOf(song))
    }

    @Test
    fun `a play is told also when the clock stood still`() = runTest {
        val song = database.addSong("Song", sourceId = "4")
        val still = DefaultPlayHistory(database.historyDao(), database.usageDao()) { 5_000L }
        still.songPlayed(song)
        val before = database.historyDao().songPlaysCounted().first()

        still.songPlayed(song)

        assertEquals(1L to 2L, before to database.historyDao().songPlaysCounted().first())
    }

    @Test
    fun `never played lists songs with no play A to Z and leaves out played, missing and hidden songs`() = runTest {
        val zebra = database.addSong("Zebra", sourceId = "1")
        database.addSong("apple", sourceId = "2")
        val played = database.addSong("Mango", sourceId = "3")
        val gone = database.addSong("Banana", sourceId = "4")
        val hidden = database.addSong("Cherry", sourceId = "5")
        database.addSong("Date", sourceId = "6")
        history.songPlayed(played)
        database.libraryDao().markMissing(listOf(gone), at = 10)
        // A song the settings hide has the largest missing time.
        database.libraryDao().setMissingSince(listOf(hidden), at = Long.MAX_VALUE)

        val titles = history.neverPlayedSongs(Page()).map { it.title }
        history.songPlayed(zebra)

        assertEquals(listOf("apple", "Date", "Zebra"), titles)
        assertEquals(listOf("apple", "Date"), history.neverPlayedSongs(Page()).map { it.title })
    }

    @Test
    fun `never played is read page by page and a clear puts every song back`() = runTest {
        val ids = (1..5).map { database.addSong("Song $it", sourceId = "$it") }
        history.songPlayed(ids[0])

        val first = history.neverPlayedSongs(Page(limit = 2, offset = 0)).map { it.title }
        val second = history.neverPlayedSongs(Page(limit = 2, offset = 2)).map { it.title }
        val third = history.neverPlayedSongs(Page(limit = 2, offset = 4)).map { it.title }
        history.clear()

        assertEquals(listOf("Song 2", "Song 3"), first)
        assertEquals(listOf("Song 4", "Song 5"), second)
        assertEquals(emptyList<String>(), third)
        assertEquals(5, history.neverPlayedSongs(Page()).size)
    }
}
