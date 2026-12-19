/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library

import androidx.lifecycle.SavedStateHandle
import com.siliconcircuits.tarangini.core.domain.library.ScanFailure
import com.siliconcircuits.tarangini.core.domain.library.ScanOutcome
import com.siliconcircuits.tarangini.core.domain.library.ScanReason
import com.siliconcircuits.tarangini.core.domain.library.SongRowSources
import com.siliconcircuits.tarangini.core.domain.model.AlbumSort
import com.siliconcircuits.tarangini.core.domain.model.SongSort
import com.siliconcircuits.tarangini.core.testing.MainDispatcherRule
import com.siliconcircuits.tarangini.core.testing.library.FakeFavouriteRepository
import com.siliconcircuits.tarangini.core.testing.library.FakeLibraryLetters
import com.siliconcircuits.tarangini.core.testing.library.FakeLibraryRepository
import com.siliconcircuits.tarangini.core.testing.library.FakeLibraryScanner
import com.siliconcircuits.tarangini.core.testing.library.FakePlayHistory
import com.siliconcircuits.tarangini.core.testing.library.FakePlaylistRepository
import com.siliconcircuits.tarangini.core.testing.library.FakeSongAddresses
import com.siliconcircuits.tarangini.core.testing.library.FakeSongDownloads
import com.siliconcircuits.tarangini.core.testing.library.testAlbum
import com.siliconcircuits.tarangini.core.testing.library.testArtist
import com.siliconcircuits.tarangini.core.testing.library.testFolder
import com.siliconcircuits.tarangini.core.testing.library.testSong
import com.siliconcircuits.tarangini.core.testing.playback.FakeNetworkState
import com.siliconcircuits.tarangini.core.testing.playback.FakePlaybackController
import com.siliconcircuits.tarangini.core.testing.playback.FakePlaybackQueue
import com.siliconcircuits.tarangini.core.testing.settings.FakeSettingsRepository
import com.siliconcircuits.tarangini.feature.library.list.SongActions
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LibraryViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val library = FakeLibraryRepository().apply {
        songs =
            listOf(
                testSong(1, "Cherry", durationMs = 300),
                testSong(2, "apple", durationMs = 100),
                testSong(3, "Banana", durationMs = 200),
            )
        albums = listOf(testAlbum(1, "Morning"))
        artists = listOf(testArtist(1, "Ravi"))
        folders = listOf(testFolder(1, "Music"), testFolder(2, "Ragas", parentId = 1))
    }
    private val settings = FakeSettingsRepository()
    private val scanner = FakeLibraryScanner()
    private val playback = FakePlaybackController()
    private val queue = FakePlaybackQueue()

    private fun viewModel() = LibraryViewModel(
        library,
        FakeLibraryLetters(library),
        settings,
        scanner,
        SongActions(
            playback,
            queue,
            FakeFavouriteRepository(),
            FakePlaylistRepository(),
            SongRowSources(FakeSongDownloads(), FakePlayHistory(), FakeNetworkState()),
            FakeSongAddresses(library),
        ),
        SavedStateHandle(),
    )

    private fun LibraryViewModel.titles() = songs.state.value.items.map { it.title }

    @Test
    fun `the lists are read when the screen opens`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(listOf("apple", "Banana", "Cherry"), viewModel.titles())
        assertFalse(viewModel.songs.state.value.isLoading)
        assertEquals(listOf("Morning"), viewModel.albums.state.value.items.map { it.title })
        assertEquals(listOf("Ravi"), viewModel.artists.state.value.items.map { it.name })
        assertEquals(listOf("Music"), viewModel.state.value.folders?.map { it.name })
    }

    @Test
    fun `a scan starts when the screen opens, and again on a tap`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(1, scanner.scanCount)

        viewModel.rescan()
        advanceUntilIdle()

        assertEquals(2, scanner.scanCount)
        // Opening the tab lists the cloud only when due; the Rescan button always does.
        assertEquals(listOf(ScanReason.CLOUD_IF_DUE, ScanReason.EVERYTHING), scanner.reasons)
    }

    @Test
    fun `a scan that fails leaves the screen as it is`() = runTest(mainDispatcher.dispatcher) {
        scanner.nextOutcome = ScanOutcome.Failure(ScanFailure.entries.first())

        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(listOf("apple", "Banana", "Cherry"), viewModel.titles())
    }

    @Test
    fun `the lists follow a change of the library`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()

        library.songs = library.songs + testSong(4, "Date")
        library.version.value++
        advanceUntilIdle()

        assertEquals(listOf("apple", "Banana", "Cherry", "Date"), viewModel.titles())
    }

    @Test
    fun `a chosen order is saved and the songs follow it`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.setSort(SongSort.DURATION)
        advanceUntilIdle()

        assertEquals(SongSort.DURATION, settings.songSort().first())
        assertEquals(SongSort.DURATION, viewModel.state.value.sort)
        assertEquals(listOf("apple", "Banana", "Cherry"), viewModel.titles())
    }

    @Test
    fun `the saved order is used when the screen opens`() = runTest(mainDispatcher.dispatcher) {
        settings.setSongSort(SongSort.DATE_ADDED)

        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(listOf("Banana", "apple", "Cherry"), viewModel.titles())
    }

    @Test
    fun `a tap plays the song with the whole list as the queue`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.songActions.onPlay(library.songs.first { it.title == "Banana" })
        advanceUntilIdle()

        assertEquals(listOf("play [test:2, test:3, test:1] from 1"), playback.commands)
    }

    @Test
    fun `a long list is given to the player whole, in the order shown`() = runTest(mainDispatcher.dispatcher) {
        library.songs = List(1_200) { testSong(it.toLong(), title = "Song %04d".format(it)) }
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.songActions.onPlay(library.songs[1_100])
        advanceUntilIdle()

        assertTrue(playback.commands.single().endsWith("from 1100"))
        assertEquals(100, viewModel.songs.state.value.items.size)
    }

    @Test
    fun `the menu puts a song next or at the end of the queue`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.songActions.onPlayNext(library.songs[0])
        viewModel.songActions.onAddToQueue(library.songs[1])

        assertEquals(listOf("playNext [test:1]", "addToEnd [test:2]"), queue.commands)
        assertNull(playback.commands.firstOrNull())
    }

    @Test
    fun `the songs have a letter span for each first letter, in the order of the list`() =
        runTest(mainDispatcher.dispatcher) {
            val viewModel = viewModel()
            advanceUntilIdle()

            val spans = viewModel.state.value.letters.songs.spans
            assertEquals(listOf("A", "B", "C"), spans.map { it.label })
            assertEquals(listOf(0, 1, 2), spans.map { it.offset })
        }

    @Test
    fun `the letters of a list that is not in the order of its names are left out`() =
        runTest(mainDispatcher.dispatcher) {
            val viewModel = viewModel()
            advanceUntilIdle()

            viewModel.setSort(SongSort.DURATION)
            advanceUntilIdle()

            assertTrue(viewModel.state.value.letters.songs.isEmpty)
            // The sizes of the lists do not depend on the order.
            assertEquals(3, viewModel.state.value.counts?.songs)
        }

    @Test
    fun `the albums follow the order that is chosen and keep it`() = runTest(mainDispatcher.dispatcher) {
        // The date added is the id in the sample songs, so the song of Beta is the newer one.
        library.songs = listOf(testSong(10, "One", albumId = 1), testSong(90, "Two", albumId = 2))
        library.albums = listOf(testAlbum(1, "Alpha"), testAlbum(2, "Beta"))
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(listOf("Alpha", "Beta"), viewModel.albums.state.value.items.map { it.title })

        viewModel.setAlbumSort(AlbumSort.RECENTLY_ADDED)
        advanceUntilIdle()

        assertEquals(AlbumSort.RECENTLY_ADDED, viewModel.state.value.albumSort)
        assertEquals(listOf("Beta", "Alpha"), viewModel.albums.state.value.items.map { it.title })
        // Letters head the rows in the order of the titles only.
        assertTrue(viewModel.state.value.letters.albums.isEmpty)
    }
}
