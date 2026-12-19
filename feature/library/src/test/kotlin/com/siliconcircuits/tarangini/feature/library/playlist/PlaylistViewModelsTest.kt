/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library.playlist

import androidx.lifecycle.SavedStateHandle
import com.siliconcircuits.tarangini.core.domain.library.SongRowSources
import com.siliconcircuits.tarangini.core.domain.playlist.PlaylistImport
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import com.siliconcircuits.tarangini.core.testing.MainDispatcherRule
import com.siliconcircuits.tarangini.core.testing.library.FakeFavouriteRepository
import com.siliconcircuits.tarangini.core.testing.library.FakeLibraryRepository
import com.siliconcircuits.tarangini.core.testing.library.FakePlayHistory
import com.siliconcircuits.tarangini.core.testing.library.FakePlaylistFiles
import com.siliconcircuits.tarangini.core.testing.library.FakePlaylistRepository
import com.siliconcircuits.tarangini.core.testing.library.FakeSongAddresses
import com.siliconcircuits.tarangini.core.testing.library.FakeSongDownloads
import com.siliconcircuits.tarangini.core.testing.library.testSong
import com.siliconcircuits.tarangini.core.testing.playback.FakeNetworkState
import com.siliconcircuits.tarangini.core.testing.playback.FakePlaybackController
import com.siliconcircuits.tarangini.core.testing.playback.FakePlaybackQueue
import com.siliconcircuits.tarangini.feature.library.list.SongActions
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PlaylistViewModelsTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val songs = listOf(testSong(1, "One"), testSong(2, "Two"), testSong(3, "Three"))
    private val downloads = FakeSongDownloads()
    private val favourites = FakeFavouriteRepository()
    private val rows by lazy {
        SongActions(
            playback,
            FakePlaybackQueue(),
            favourites,
            FakePlaylistRepository(),
            SongRowSources(downloads, FakePlayHistory(), FakeNetworkState()),
            FakeSongAddresses(library, favourites, playlists),
        )
    }
    private val library = FakeLibraryRepository().apply { songs = this@PlaylistViewModelsTest.songs }
    private val playlists = FakePlaylistRepository().apply { known = songs }
    private val playback = FakePlaybackController()
    private val files = FakePlaylistFiles()

    private suspend fun TestScope.filled(): PlaylistViewModel {
        val id = requireNotNull(playlists.create("Drive"))
        songs.forEach { playlists.add(id, it.id) }
        val saved = SavedStateHandle(mapOf("playlistId" to id, "name" to "Drive"))
        return PlaylistViewModel(
            saved,
            playlists,
            library,
            playback,
            files,
            PlaylistSongServices(downloads, rows),
        ).also {
            advanceUntilIdle()
        }
    }

    @Test
    fun `download playlist takes its cloud songs, and remove downloads takes them away`() =
        runTest(mainDispatcher.dispatcher) {
            val cloud = listOf(4L, 5L).map { testSong(it).copy(mediaUri = StorageAddress("s3", "$it.mp3").uri) }
            playlists.known = songs + cloud
            val viewModel = filled()
            val id = playlists.playlists().first().id
            cloud.forEach { playlists.add(id, it.id) }

            viewModel.downloads.downloadAll()
            advanceUntilIdle()
            assertEquals(cloud.map { it.mediaUri }.toSet(), downloads.states.value.keys)

            viewModel.downloads.removeAll()
            advanceUntilIdle()
            assertTrue(downloads.states.value.isEmpty())
        }

    private fun PlaylistViewModel.titles() = songs.state.value.items.map { it.song.title }

    @Test
    fun `the list of playlists shows a new playlist, and a bad name makes none`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = PlaylistsViewModel(playlists, library, files)

        viewModel.create("Morning")
        viewModel.create("   ")
        advanceUntilIdle()

        assertEquals(listOf("Morning"), viewModel.state.value.items.map { it.name })
    }

    @Test
    fun `a playlist shows its songs in order and plays from the tapped song`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = filled()

        viewModel.play(viewModel.songs.state.value.items[1])
        viewModel.play()
        advanceUntilIdle()

        assertEquals(listOf("One", "Two", "Three"), viewModel.titles())
        assertEquals(
            listOf(
                "play [test:1, test:2, test:3] from 1 as PLAYLIST Drive",
                "play [test:1, test:2, test:3] from 0 as PLAYLIST Drive in order",
            ),
            playback.commands,
        )
    }

    @Test
    fun `shuffle plays every song of the playlist`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = filled()

        viewModel.shuffle()
        advanceUntilIdle()

        // The list keeps its order; the player picks the songs at random.
        assertEquals(listOf("playShuffled [test:1, test:2, test:3] as PLAYLIST Drive"), playback.commands)
    }

    @Test
    fun `a place can be taken out`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = filled()

        viewModel.remove(viewModel.songs.state.value.items.first { it.song.title == "One" })
        advanceUntilIdle()

        assertEquals(listOf("Two", "Three"), viewModel.titles())
    }

    @Test
    fun `a rename shows the new name, and a removed playlist closes the screen`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = filled()

        viewModel.rename("Night")
        advanceUntilIdle()
        val renamed = viewModel.state.value
        viewModel.delete()
        advanceUntilIdle()

        assertEquals(PlaylistUiState("Night"), renamed)
        assertTrue(viewModel.state.value.isGone)
    }

    @Test
    fun `the heart of a playlist song row follows the favourites and changes them`() =
        runTest(mainDispatcher.dispatcher) {
            val viewModel = filled()
            val song = songs.first()

            viewModel.songActions.onSetFavourite(song, true)
            advanceUntilIdle()
            val marked = viewModel.songActions.favourites.value
            viewModel.songActions.onSetFavourite(song, false)
            advanceUntilIdle()

            assertTrue(song.id in marked)
            assertTrue(song.id !in viewModel.songActions.favourites.value)
        }

    @Test
    fun `a picked file is imported, and its result stays until it is read`() = runTest(mainDispatcher.dispatcher) {
        val done = PlaylistImport.Done(7, "Drive", matched = 2, total = 3, notFound = listOf("x.mp3"))
        files.importResult = done
        val viewModel = PlaylistsViewModel(playlists, library, files)

        viewModel.import.from("content://files/1")
        advanceUntilIdle()

        assertEquals(listOf("import content://files/1"), files.calls)
        assertEquals(done, viewModel.import.result.value)

        viewModel.import.close()

        assertEquals(null, viewModel.import.result.value)
    }

    @Test
    fun `a playlist is written to the picked file, and a failure is told`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = filled()

        viewModel.export.to("content://files/2")
        advanceUntilIdle()
        val first = viewModel.export.result.value
        files.exportWorks = false
        viewModel.export.to("content://files/3")
        advanceUntilIdle()

        assertEquals(listOf(true, false), listOf(first, viewModel.export.result.value))
        assertEquals(2, files.calls.count { it.startsWith("export ") })
    }
}
