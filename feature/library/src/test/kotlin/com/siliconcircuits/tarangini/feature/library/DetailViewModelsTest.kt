/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library

import androidx.lifecycle.SavedStateHandle
import com.siliconcircuits.tarangini.core.domain.library.SongRowSources
import com.siliconcircuits.tarangini.core.domain.model.FavouriteSort
import com.siliconcircuits.tarangini.core.testing.MainDispatcherRule
import com.siliconcircuits.tarangini.core.testing.library.FakeFavouriteRepository
import com.siliconcircuits.tarangini.core.testing.library.FakeLibraryRepository
import com.siliconcircuits.tarangini.core.testing.library.FakePlayHistory
import com.siliconcircuits.tarangini.core.testing.library.FakePlaylistRepository
import com.siliconcircuits.tarangini.core.testing.library.FakeSongAddresses
import com.siliconcircuits.tarangini.core.testing.library.FakeSongDownloads
import com.siliconcircuits.tarangini.core.testing.library.testAlbum
import com.siliconcircuits.tarangini.core.testing.library.testFolder
import com.siliconcircuits.tarangini.core.testing.library.testSong
import com.siliconcircuits.tarangini.core.testing.playback.FakeNetworkState
import com.siliconcircuits.tarangini.core.testing.playback.FakePlaybackController
import com.siliconcircuits.tarangini.core.testing.playback.FakePlaybackQueue
import com.siliconcircuits.tarangini.feature.library.album.AlbumViewModel
import com.siliconcircuits.tarangini.feature.library.artist.ArtistViewModel
import com.siliconcircuits.tarangini.feature.library.favourites.FavouritesViewModel
import com.siliconcircuits.tarangini.feature.library.folder.FolderViewModel
import com.siliconcircuits.tarangini.feature.library.history.HistoryList
import com.siliconcircuits.tarangini.feature.library.history.HistoryViewModel
import com.siliconcircuits.tarangini.feature.library.list.SongActions
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class DetailViewModelsTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val library = FakeLibraryRepository().apply {
        songs = listOf(
            testSong(1, "One", artistId = 1, albumId = 10),
            testSong(2, "Two", artistId = 1, albumId = 11),
            testSong(3, "Three", artistId = 2, albumId = 12),
        )
        albums =
            listOf(
                testAlbum(10, "First", artistId = 1),
                testAlbum(11, "Second", artistId = 1),
                testAlbum(12, "Other", artistId = 2),
            )
        folders = listOf(testFolder(1, "Music"), testFolder(2, "Ragas", parentId = 1), testFolder(3, "Else"))
        folderOfSong = mapOf(1L to 1L, 2L to 1L, 3L to 2L)
    }
    private val playback = FakePlaybackController()
    private val favourites = FakeFavouriteRepository()
    private val playlists = FakePlaylistRepository()
    private val actions = SongActions(
        playback,
        FakePlaybackQueue(),
        favourites,
        playlists,
        SongRowSources(FakeSongDownloads(), FakePlayHistory(), FakeNetworkState()),
        FakeSongAddresses(library, favourites, playlists),
    )

    @Test
    fun `an album shows its songs and plays them as the queue`() = runTest(mainDispatcher.dispatcher) {
        val saved = SavedStateHandle(mapOf("albumId" to 10L, "title" to "First", "artist" to "Ravi"))
        val viewModel = AlbumViewModel(saved, library, actions)
        advanceUntilIdle()

        assertEquals("First" to "Ravi", viewModel.title to viewModel.artist)
        assertEquals(listOf("One"), viewModel.songs.state.value.items.map { it.title })

        viewModel.songActions.onPlay(library.songs[0])
        advanceUntilIdle()
        assertEquals(listOf("play [test:1] from 0 as ALBUM First"), playback.commands)
    }

    @Test
    fun `an artist shows the albums and the songs, and plays the songs as the queue`() =
        runTest(mainDispatcher.dispatcher) {
            val viewModel =
                ArtistViewModel(SavedStateHandle(mapOf("artistId" to 1L, "name" to "Ravi")), library, actions)
            advanceUntilIdle()

            assertEquals("Ravi", viewModel.name)
            assertEquals(listOf("First", "Second"), viewModel.albums.value.map { it.title })
            assertEquals(listOf("One", "Two"), viewModel.songs.state.value.items.map { it.title })

            viewModel.songActions.onPlay(library.songs[1])
            advanceUntilIdle()
            assertEquals(listOf("play [test:1, test:2] from 1 as ARTIST Ravi"), playback.commands)
        }

    @Test
    fun `a folder shows the folders inside it and its own songs`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = FolderViewModel(SavedStateHandle(mapOf("folderId" to 1L, "name" to "Music")), library, actions)
        advanceUntilIdle()

        assertEquals("Music", viewModel.name)
        assertEquals(listOf("Ragas"), viewModel.folders.value.map { it.name })
        assertEquals(listOf("One", "Two"), viewModel.songs.state.value.items.map { it.title })

        viewModel.songActions.onPlay(library.songs[1])
        advanceUntilIdle()
        assertEquals(listOf("play [test:1, test:2] from 1 as FOLDER Music"), playback.commands)
    }

    @Test
    fun `a detail screen follows a change of the library`() = runTest(mainDispatcher.dispatcher) {
        val saved = SavedStateHandle(mapOf("albumId" to 10L, "title" to "First", "artist" to "Ravi"))
        val viewModel = AlbumViewModel(saved, library, actions)
        advanceUntilIdle()

        library.songs = library.songs + testSong(4, "Four", albumId = 10)
        library.version.value++
        advanceUntilIdle()

        assertEquals(listOf("Four", "One"), viewModel.songs.state.value.items.map { it.title })
    }

    @Test
    fun `the favourites show the song marked last first, follow a new mark and play as the queue`() =
        runTest(mainDispatcher.dispatcher) {
            favourites.known = library.songs
            favourites.setFavourite(1, true)
            val viewModel = FavouritesViewModel(favourites, library, actions)
            advanceUntilIdle()
            val before = viewModel.songs.state.value.items.map { it.title }

            viewModel.songActions.onSetFavourite(library.songs[2], true)
            advanceUntilIdle()
            viewModel.songActions.onPlay(library.songs[0])
            advanceUntilIdle()

            assertEquals(listOf("One"), before)
            assertEquals(listOf("Three", "One"), viewModel.songs.state.value.items.map { it.title })
            assertEquals(listOf("play [test:3, test:1] from 1 as FAVOURITES"), playback.commands)
        }

    @Test
    fun `the favourites can be sorted A to Z, and the play button follows the order`() =
        runTest(mainDispatcher.dispatcher) {
            favourites.known = library.songs
            favourites.setFavourite(1, true)
            favourites.setFavourite(3, true)
            val viewModel = FavouritesViewModel(favourites, library, actions)
            advanceUntilIdle()
            val recent = viewModel.songs.state.value.items.map { it.title }

            viewModel.sortBy(FavouriteSort.TITLE)
            advanceUntilIdle()
            viewModel.play()
            advanceUntilIdle()

            assertEquals(listOf("Three", "One"), recent)
            assertEquals(listOf("One", "Three"), viewModel.songs.state.value.items.map { it.title })
            assertEquals(listOf("play [test:1, test:3] from 0 as FAVOURITES in order"), playback.commands)
        }

    @Test
    fun `an artist and a folder play all their songs from the first, the folder with its subfolders`() =
        runTest(mainDispatcher.dispatcher) {
            val artist = ArtistViewModel(SavedStateHandle(mapOf("artistId" to 1L, "name" to "Ravi")), library, actions)
            val folder = FolderViewModel(SavedStateHandle(mapOf("folderId" to 1L, "name" to "Music")), library, actions)
            advanceUntilIdle()

            artist.play.onPlay()
            advanceUntilIdle()
            folder.play.onPlay()
            advanceUntilIdle()

            assertEquals(
                listOf(
                    "play [test:1, test:2] from 0 as ARTIST Ravi in order",
                    "play [test:1, test:2, test:3] from 0 as FOLDER Music in order",
                ),
                playback.commands,
            )
        }

    @Test
    fun `the history lists show the songs heard last and most, and follow a new play`() =
        runTest(mainDispatcher.dispatcher) {
            val history = FakePlayHistory().apply { known = library.songs }
            listOf(1L, 2L, 2L).forEach { history.songPlayed(it) }
            val viewModel = HistoryViewModel(history, library, actions)
            advanceUntilIdle()
            val recent = viewModel.recent.songs.state.value.items.map { it.id }
            val most = viewModel.mostPlayed.songs.state.value.items.map { it.id }

            history.songPlayed(3)
            advanceUntilIdle()
            viewModel.part(HistoryList.RECENT).play.onPlay()
            advanceUntilIdle()

            assertEquals(listOf(2L, 1L), recent)
            assertEquals(listOf(2L, 1L), most)
            assertEquals(listOf(3L, 2L, 1L), viewModel.recent.songs.state.value.items.map { it.id })
            assertEquals(listOf("play [test:3, test:2, test:1] from 0 in order"), playback.commands)
        }

    @Test
    fun `the never played list pages the songs with no play and drops a song once it is played`() =
        runTest(mainDispatcher.dispatcher) {
            val history = FakePlayHistory().apply { known = library.songs }
            history.songPlayed(2)
            val viewModel = HistoryViewModel(history, library, actions)
            advanceUntilIdle()
            val before = viewModel.neverPlayed.songs.state.value.items.map { it.id }

            history.songPlayed(1)
            advanceUntilIdle()
            viewModel.part(HistoryList.NEVER_PLAYED).play.onPlay()
            advanceUntilIdle()

            assertEquals(library.songs.map { it.id }.filter { it != 2L }, before)
            assertEquals(listOf(3L), viewModel.neverPlayed.songs.state.value.items.map { it.id })
            assertEquals(listOf("play [test:3] from 0 in order"), playback.commands)
        }
}
