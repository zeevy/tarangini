/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.search

import com.siliconcircuits.tarangini.core.domain.download.DownloadState
import com.siliconcircuits.tarangini.core.domain.download.SongDownload
import com.siliconcircuits.tarangini.core.domain.download.SongDownloads
import com.siliconcircuits.tarangini.core.domain.library.SongRowSources
import com.siliconcircuits.tarangini.core.domain.model.SearchPlace
import com.siliconcircuits.tarangini.core.domain.model.SearchResults
import com.siliconcircuits.tarangini.core.domain.repository.SearchRepository
import com.siliconcircuits.tarangini.core.testing.MainDispatcherRule
import com.siliconcircuits.tarangini.core.testing.library.FakeFavouriteRepository
import com.siliconcircuits.tarangini.core.testing.library.FakePlayHistory
import com.siliconcircuits.tarangini.core.testing.library.FakePlaylistRepository
import com.siliconcircuits.tarangini.core.testing.library.FakeRecentSearches
import com.siliconcircuits.tarangini.core.testing.library.FakeSearchRepository
import com.siliconcircuits.tarangini.core.testing.library.FakeSongDownloads
import com.siliconcircuits.tarangini.core.testing.library.testAlbum
import com.siliconcircuits.tarangini.core.testing.library.testSong
import com.siliconcircuits.tarangini.core.testing.playback.FakeNetworkState
import com.siliconcircuits.tarangini.core.testing.playback.FakePlaybackController
import com.siliconcircuits.tarangini.core.testing.playback.FakePlaybackQueue
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SearchViewModelTest {
    // A standard dispatcher, so the test moves the time of the typing pause itself.
    @get:Rule
    val mainDispatcher = MainDispatcherRule(StandardTestDispatcher())

    private val search = FakeSearchRepository().apply {
        results = SearchResults(
            songs = listOf(testSong(1, "Morning raga"), testSong(2, "Morning song")),
            albums = listOf(testAlbum(1, "Morning")),
        )
    }
    private val playback = FakePlaybackController()
    private val queue = FakePlaybackQueue()

    private val downloads = FakeSongDownloads()
    private val recent = FakeRecentSearches()

    private fun viewModel(repository: SearchRepository = search, downloads: SongDownloads = this.downloads) =
        SearchViewModel(
            repository,
            recent,
            playback,
            downloads,
            SearchSongActions(
                playback,
                queue,
                FakeFavouriteRepository(),
                FakePlaylistRepository(),
                SongRowSources(downloads, FakePlayHistory(), FakeNetworkState()),
            ),
        )

    @Test
    fun `nothing is searched before the person types`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(SearchUiState(), viewModel.state.value)
        assertTrue(search.searched.isEmpty())
    }

    @Test
    fun `the results are there within 300 ms of the last key`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()

        viewModel.onTextChange("m")
        advanceTimeBy(100)
        viewModel.onTextChange("mo")
        advanceTimeBy(100)
        viewModel.onTextChange("mor")
        advanceTimeBy(199)
        assertTrue(search.searched.isEmpty())

        advanceTimeBy(101)

        assertEquals(listOf("mor"), search.searched)
        assertEquals("mor", viewModel.text)
        assertEquals(search.results, viewModel.state.value.results)
    }

    @Test
    fun `spaces around the text do not search again`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        viewModel.onTextChange("mor")
        advanceUntilIdle()

        viewModel.onTextChange("mor ")
        advanceUntilIdle()

        assertEquals(listOf("mor"), search.searched)
        assertEquals("mor ", viewModel.text)
        assertEquals("mor", viewModel.state.value.searched)
    }

    @Test
    fun `an emptied field clears the results at once`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        viewModel.onTextChange("mor")
        advanceUntilIdle()

        viewModel.onTextChange("")
        runCurrent()

        assertNull(viewModel.state.value.results)
        assertEquals(listOf("mor"), search.searched)
    }

    @Test
    fun `a text with no letter and no digit searches nothing`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()

        viewModel.onTextChange(" - ")
        advanceUntilIdle()

        assertNull(viewModel.state.value.results)
        assertTrue(search.searched.isEmpty())
    }

    @Test
    fun `a search that fails says so, and the next text searches again`() = runTest(mainDispatcher.dispatcher) {
        var broken = true
        val failing = object : SearchRepository {
            override suspend fun search(text: String, limit: Int, place: SearchPlace, inside: Boolean): SearchResults =
                if (broken) error("disk full") else search.search(text, limit, place, inside)

            override suspend fun closestName(text: String): String? = null
        }
        val viewModel = viewModel(failing)

        viewModel.onTextChange("mor")
        advanceUntilIdle()
        assertTrue(viewModel.state.value.failed)

        broken = false
        viewModel.onTextChange("morn")
        advanceUntilIdle()
        assertFalse(viewModel.state.value.failed)
        assertEquals(search.results, viewModel.state.value.results)
    }

    @Test
    fun `a very long text is cut`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()

        viewModel.onTextChange("a".repeat(1_000))
        advanceUntilIdle()

        assertEquals(256, viewModel.text.length)
    }

    @Test
    fun `a tap plays the song with the found songs as the queue`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        viewModel.onTextChange("mor")
        advanceUntilIdle()

        viewModel.songActions.onPlay(search.results.songs[1])
        advanceUntilIdle()

        assertEquals(listOf("play [test:1, test:2] from 1"), playback.commands)
    }

    @Test
    fun `the menu puts a song next or at the end of the queue`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()

        viewModel.songActions.onPlayNext(testSong(1))
        viewModel.songActions.onAddToQueue(testSong(2))

        assertEquals(listOf("playNext [test:1]", "addToEnd [test:2]"), queue.commands)
        assertTrue(playback.commands.isEmpty())
    }

    @Test
    fun `a search looks everywhere until a place is picked`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        viewModel.onTextChange("mor")
        advanceUntilIdle()

        assertEquals(listOf(SearchPlace.ALL), search.places)
        assertEquals(SearchPlace.ALL, viewModel.place.value)
        assertEquals(SearchPlace.ALL, viewModel.state.value.place)
    }

    @Test
    fun `a picked place searches the same text again at once`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        viewModel.onTextChange("mor")
        advanceUntilIdle()

        viewModel.onPlaceChange(SearchPlace.CLOUD)
        runCurrent()

        assertEquals(SearchPlace.CLOUD, viewModel.place.value)
        assertEquals(listOf("mor", "mor"), search.searched)
        assertEquals(listOf(SearchPlace.ALL, SearchPlace.CLOUD), search.places)
        assertEquals(SearchPlace.CLOUD, viewModel.state.value.place)
    }

    @Test
    fun `a place picked before any text searches nothing`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()

        viewModel.onPlaceChange(SearchPlace.PHONE)
        advanceUntilIdle()
        assertTrue(search.searched.isEmpty())

        viewModel.onTextChange("mor")
        advanceUntilIdle()
        assertEquals(listOf(SearchPlace.PHONE), search.places)
    }

    @Test
    fun `downloaded searches again when a download is done or removed, not while one moves on`() =
        runTest(mainDispatcher.dispatcher) {
            val viewModel = viewModel()
            viewModel.onTextChange("mor")
            viewModel.onPlaceChange(SearchPlace.DOWNLOADED)
            advanceUntilIdle()
            assertEquals(listOf(SearchPlace.DOWNLOADED), search.places)

            downloads.states.value = mapOf("a" to SongDownload(DownloadState.RUNNING, 10))
            advanceUntilIdle()
            downloads.states.value = mapOf("a" to SongDownload(DownloadState.RUNNING, 60))
            advanceUntilIdle()
            assertEquals(1, search.places.size)

            downloads.states.value = mapOf("a" to SongDownload(DownloadState.DONE, 100))
            advanceUntilIdle()
            downloads.states.value = emptyMap()
            advanceUntilIdle()
            assertEquals(3, search.places.size)
        }

    @Test
    fun `other places do not follow the downloads`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        viewModel.onTextChange("mor")
        viewModel.onPlaceChange(SearchPlace.CLOUD)
        advanceUntilIdle()

        downloads.states.value = mapOf("a" to SongDownload(DownloadState.DONE, 100))
        advanceUntilIdle()

        assertEquals(listOf(SearchPlace.CLOUD), search.places)
    }

    @Test
    fun `with a cloud storage the places can be picked and the rows have downloads`() {
        val viewModel = viewModel()

        assertTrue(viewModel.canPickPlace)
        assertNotNull(viewModel.songActions.downloads)
    }

    @Test
    fun `with no cloud storage there are no places and no downloads`() {
        val viewModel = viewModel(downloads = FakeSongDownloads(isAvailable = false))

        assertFalse(viewModel.canPickPlace)
        assertNull(viewModel.songActions.downloads)
    }

    @Test
    fun `downloads that cannot be read still search once`() = runTest(mainDispatcher.dispatcher) {
        val broken = object : SongDownloads by downloads {
            override fun states() = flow<Map<String, SongDownload>> { error("index unreadable") }
        }
        val viewModel = viewModel(downloads = broken)
        viewModel.onTextChange("mor")
        viewModel.onPlaceChange(SearchPlace.DOWNLOADED)
        advanceUntilIdle()

        assertEquals(listOf(SearchPlace.DOWNLOADED), search.places)
        assertEquals(search.results, viewModel.state.value.results)
    }

    @Test
    fun `an emptied field keeps the picked place`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        viewModel.onPlaceChange(SearchPlace.CLOUD)
        viewModel.onTextChange("mor")
        advanceUntilIdle()

        viewModel.onTextChange("")
        runCurrent()

        assertEquals(SearchPlace.CLOUD, viewModel.state.value.place)
    }

    private fun manySongs(count: Int) = SearchResults(
        songs = (1..count).map { testSong(it.toLong(), "Morning $it") },
        albums = listOf(testAlbum(1, "Morning")),
    )

    @Test
    fun `the overview shows a few rows of each group and says which groups have more`() =
        runTest(mainDispatcher.dispatcher) {
            search.results = manySongs(20)
            val viewModel = viewModel()

            viewModel.onTextChange("mor")
            advanceUntilIdle()

            val state = viewModel.state.value
            assertEquals(OVERVIEW_ROWS, state.results?.songs?.size)
            assertEquals(setOf(SearchKind.SONGS), state.more)
            // One row more than shown is asked for, so the screen knows there is more.
            assertEquals(listOf(OVERVIEW_ROWS + 1), search.limits)
        }

    @Test
    fun `a group with no more rows than the overview shows has no more`() = runTest(mainDispatcher.dispatcher) {
        search.results = manySongs(OVERVIEW_ROWS)
        val viewModel = viewModel()

        viewModel.onTextChange("mor")
        advanceUntilIdle()

        assertTrue(viewModel.state.value.more.isEmpty())
        assertEquals(OVERVIEW_ROWS, viewModel.state.value.results?.songs?.size)
    }

    @Test
    fun `a kind chip shows only that group, with the most rows, and searches at once`() =
        runTest(mainDispatcher.dispatcher) {
            search.results = manySongs(20)
            val viewModel = viewModel()
            viewModel.onTextChange("mor")
            advanceUntilIdle()

            viewModel.onKindChange(SearchKind.SONGS)
            runCurrent()

            val state = viewModel.state.value
            assertEquals(SearchKind.SONGS, viewModel.kind.value)
            assertEquals(SearchKind.SONGS, state.kind)
            assertEquals(20, state.results?.songs?.size)
            assertTrue(state.results?.albums.orEmpty().isEmpty())
            assertTrue(state.more.isEmpty())
            assertEquals(listOf(OVERVIEW_ROWS + 1, SearchRepository.MAX_LIMIT), search.limits)

            viewModel.onKindChange(SearchKind.ALBUMS)
            runCurrent()

            assertEquals(listOf("Morning"), viewModel.state.value.results?.albums?.map { it.title })
            assertTrue(viewModel.state.value.results?.songs.orEmpty().isEmpty())
        }

    @Test
    fun `a tap on a song of the overview plays all the songs that were found, not only the ones shown`() =
        runTest(mainDispatcher.dispatcher) {
            search.results = manySongs(12)
            val viewModel = viewModel()
            viewModel.onTextChange("mor")
            advanceUntilIdle()

            viewModel.songActions.onPlay(search.results.songs[2])
            advanceUntilIdle()

            assertEquals(1, playback.commands.size)
            assertTrue(playback.commands.single().startsWith("play [test:1, test:2, test:3, "))
            assertTrue(playback.commands.single().endsWith("test:12] from 2"))
        }

    @Test
    fun `the matches say where the words of the text are in each row`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()

        viewModel.onTextChange("mor")
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(listOf(0..2), state.matches.of(search.results.songs[0]).title)
        assertEquals(listOf(0..2), state.matches.of(search.results.albums[0]).title)
        assertTrue(state.matches.of(testSong(99, "Other")).title.isEmpty())
    }

    @Test
    fun `a text is kept in the recent searches when a result is picked, and not before`() =
        runTest(mainDispatcher.dispatcher) {
            val viewModel = viewModel()
            viewModel.onTextChange("mor")
            advanceUntilIdle()
            assertTrue(recent.saved.value.isEmpty())

            viewModel.songActions.onPlay(search.results.songs[0])
            advanceUntilIdle()

            assertEquals(listOf("mor"), recent.saved.value)
            assertEquals(listOf("mor"), viewModel.state.value.recent)
        }

    @Test
    fun `the search key keeps the text, but a text with no result is not kept`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        viewModel.onTextChange("mor")
        advanceUntilIdle()
        viewModel.remember()
        advanceUntilIdle()
        assertEquals(listOf("mor"), recent.saved.value)

        search.results = SearchResults()
        viewModel.onTextChange("zzz")
        advanceUntilIdle()
        viewModel.remember()
        advanceUntilIdle()

        assertEquals(listOf("mor"), recent.saved.value)
    }

    @Test
    fun `a recent search goes back into the field, and clear forgets them all`() = runTest(mainDispatcher.dispatcher) {
        recent.saved.value = listOf("bhairavi", "thumri")
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(listOf("bhairavi", "thumri"), viewModel.state.value.recent)

        viewModel.onRecent("thumri")
        advanceUntilIdle()

        assertEquals("thumri", viewModel.text)
        assertEquals(listOf("thumri"), search.searched)

        viewModel.onClearRecent()
        advanceUntilIdle()

        assertTrue(viewModel.state.value.recent.isEmpty())
    }
}
