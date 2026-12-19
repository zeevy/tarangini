/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.siliconcircuits.tarangini.core.data.local.addSong
import com.siliconcircuits.tarangini.core.data.local.entity.SongSource
import com.siliconcircuits.tarangini.core.data.local.testDatabase
import com.siliconcircuits.tarangini.core.data.storage.CloudScanState
import com.siliconcircuits.tarangini.core.domain.library.LibraryStats
import com.siliconcircuits.tarangini.core.domain.library.SourceStats
import com.siliconcircuits.tarangini.core.domain.storage.StorageProblem
import com.siliconcircuits.tarangini.core.testing.library.FakeLibraryScanner
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DefaultLibraryStatsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val database = testDatabase()

    @After
    fun closeDatabase() = database.close()

    private fun TestScope.stats(): Pair<DefaultLibraryStats, CloudScanState> {
        val scans = CloudScanState(
            PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.newFile("stats.preferences_pb") },
        )
        return DefaultLibraryStats(database.statsDao(), database.libraryDao(), FakeLibraryScanner(), scans) to scans
    }

    private suspend fun cloudSong(title: String, source: String, artist: String, album: String) = database.addSong(
        title,
        artist = artist,
        album = album,
        sourceId = "tarangini-storage://$source/$title",
        source = SongSource.STORAGE,
    )

    @Test
    fun `each source counts its own songs, albums and artists`() = runTest {
        database.addSong("local one", artist = "Amy", album = "First")
        database.addSong("local two", artist = "Amy", album = "Second")
        cloudSong("a", "s3", artist = "Bob", album = "Blue")
        cloudSong("b", "s3", artist = "Cat", album = "Blue")
        cloudSong("c", "other", artist = "Dan", album = "Red")
        val (stats, _) = stats()

        assertEquals(SourceStats(2, 2, 1, null), stats.of(LibraryStats.PHONE).first())
        // An album is the title of one artist, so Blue of Bob and Blue of Cat are two albums.
        assertEquals(SourceStats(2, 2, 2, null), stats.of("s3").first())
        assertEquals(SourceStats(1, 1, 1, null), stats.of("other").first())
        assertEquals(SourceStats(0, 0, 0, null), stats.of("none").first())
    }

    @Test
    fun `a song whose file is gone is not counted`() = runTest {
        val gone = cloudSong("a", "s3", artist = "Bob", album = "Blue")
        cloudSong("b", "s3", artist = "Cat", album = "Green")
        database.libraryDao().markMissing(listOf(gone), at = 5)
        val (stats, _) = stats()

        assertEquals(SourceStats(1, 1, 1, null), stats.of("s3").first())
    }

    @Test
    fun `the time of the last scan is read for the source`() = runTest {
        val (stats, scans) = stats()
        scans.markScanned("s3", 1_000L)

        assertEquals(1_000L, stats.of("s3").first().lastScanMs)
        assertEquals(null, stats.of(LibraryStats.PHONE).first().lastScanMs)
    }

    @Test
    fun `the problem of the last scan of a source is read for it`() = runTest {
        val (stats, scans) = stats()
        scans.saveProblem("s3", StorageProblem.SIGN_IN_NEEDED)

        assertEquals(StorageProblem.SIGN_IN_NEEDED, stats.of("s3").first().problem)
        assertEquals(null, stats.of("other").first().problem)
        assertEquals(null, stats.of(LibraryStats.PHONE).first().problem)
    }
}
