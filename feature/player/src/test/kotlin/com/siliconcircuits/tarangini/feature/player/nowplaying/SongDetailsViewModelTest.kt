/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.player.nowplaying

import com.siliconcircuits.tarangini.core.domain.download.DownloadState
import com.siliconcircuits.tarangini.core.domain.download.SongDownload
import com.siliconcircuits.tarangini.core.domain.model.PlaybackItem
import com.siliconcircuits.tarangini.core.domain.model.PlaybackState
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.domain.model.SongPlays
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import com.siliconcircuits.tarangini.core.testing.MainDispatcherRule
import com.siliconcircuits.tarangini.core.testing.library.FakeGenreRepository
import com.siliconcircuits.tarangini.core.testing.library.FakeLibraryRepository
import com.siliconcircuits.tarangini.core.testing.library.FakePlayHistory
import com.siliconcircuits.tarangini.core.testing.library.FakeSongDownloads
import com.siliconcircuits.tarangini.core.testing.library.FakeSongLookup
import com.siliconcircuits.tarangini.core.testing.library.testAlbum
import com.siliconcircuits.tarangini.core.testing.library.testSong
import com.siliconcircuits.tarangini.core.testing.playback.FakePlaybackController
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SongDetailsViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val playback = FakePlaybackController()
    private val lookup = FakeSongLookup()
    private val library = FakeLibraryRepository()
    private val downloads = FakeSongDownloads()
    private val genres = FakeGenreRepository()
    private val history = FakePlayHistory()
    private val song = testSong(1, "Bhairavi", artist = "Ravi", album = "Morning Ragas", artistId = 5, albumId = 7)

    private fun play(uri: String) {
        playback.state.value = PlaybackState(queue = listOf(PlaybackItem(uri, "Bhairavi", "Ravi")), currentIndex = 0)
    }

    private fun TestScope.watched(): SongDetailsViewModel =
        SongDetailsViewModel(playback, lookup, library, genres, downloads, history).also { viewModel ->
            backgroundScope.launch { viewModel.details.collect() }
            runCurrent()
        }

    private fun known(vararg songs: Song) {
        lookup.songs = songs.toList()
        library.songs = songs.toList()
    }

    @Test
    fun `nothing is shown while nothing plays`() = runTest(mainDispatcher.dispatcher) {
        assertNull(watched().details.value)
    }

    @Test
    fun `a song gets its details and the other songs of its artist`() = runTest(mainDispatcher.dispatcher) {
        known(song)
        library.songs = listOf(
            song,
            testSong(2, "Ahir Bhairav", artistId = 5),
            testSong(3, "Other", artistId = 6),
        )
        val viewModel = watched()

        play(song.mediaUri)
        runCurrent()

        val details = viewModel.details.value
        assertEquals(song, details?.song)
        assertEquals(SongPlace.PHONE, details?.place)
        assertEquals(listOf("Ahir Bhairav"), details?.more?.map { it.title })
    }

    @Test
    fun `the plays of the song are read, and follow a new play and a clear`() = runTest(mainDispatcher.dispatcher) {
        known(song)
        val viewModel = watched()

        play(song.mediaUri)
        runCurrent()
        assertEquals(SongPlays(), viewModel.details.value?.plays)

        history.songPlayed(song.id)
        runCurrent()
        assertEquals(1, viewModel.details.value?.plays?.count)

        history.clear()
        runCurrent()
        assertEquals(SongPlays(), viewModel.details.value?.plays)
    }

    @Test
    fun `the genre names of the song and the size of its album are read`() = runTest(mainDispatcher.dispatcher) {
        known(song)
        library.albums = listOf(testAlbum(7, "Morning Ragas", artistId = 5, songCount = 6))
        genres.songsByGenre = mapOf(
            "Hindustani classical" to listOf(song),
            "Devotional" to listOf(song),
            "Pop" to emptyList(),
        )
        val viewModel = watched()

        play(song.mediaUri)
        runCurrent()

        assertEquals(listOf("Devotional", "Hindustani classical"), viewModel.details.value?.genres)
        assertEquals(6, viewModel.details.value?.trackTotal)
    }

    @Test
    fun `a song with no genre and no known album has neither`() = runTest(mainDispatcher.dispatcher) {
        known(song)
        val viewModel = watched()

        play(song.mediaUri)
        runCurrent()

        assertEquals(emptyList<String>(), viewModel.details.value?.genres)
        assertNull(viewModel.details.value?.trackTotal)
    }

    @Test
    fun `at most twenty songs are offered, and a tap plays them as the artist's list`() =
        runTest(mainDispatcher.dispatcher) {
            known(song)
            library.songs = listOf(song) + (10L..40L).map { testSong(it, "Song $it", artistId = 5) }
            val viewModel = watched()

            play(song.mediaUri)
            runCurrent()
            val details = requireNotNull(viewModel.details.value)
            viewModel.playMore(details, 2)

            assertEquals(20, details.more.size)
            assertEquals(false, details.more.any { it.id == song.id })
            assertEquals("play ${details.more.map { it.mediaUri }} from 2 as ARTIST Ravi", playback.commands.last())
        }

    @Test
    fun `the other songs of the album are offered in track order, and a tap plays them as the album's list`() =
        runTest(mainDispatcher.dispatcher) {
            known(song)
            val second = testSong(
                3,
                "Todi",
                artist = "Ravi",
                album = "Morning Ragas",
                albumId = 7,
            ).copy(trackNumber = 2)
            val first = testSong(
                2,
                "Lalit",
                artist = "Ravi",
                album = "Morning Ragas",
                albumId = 7,
            ).copy(trackNumber = 1)
            library.songs = listOf(song, second, first, testSong(4, "Elsewhere", albumId = 8))
            val viewModel = watched()

            play(song.mediaUri)
            runCurrent()
            val details = requireNotNull(viewModel.details.value)
            viewModel.playMore(details, 1, fromAlbum = true)

            assertEquals(listOf("Lalit", "Todi"), details.albumMore.map { it.title })
            assertEquals(
                "play ${details.albumMore.map {
                    it.mediaUri
                }} from 1 as ALBUM Morning Ragas",
                playback.commands.last(),
            )
        }

    @Test
    fun `the album row starts after the song that plays, and the artist row leaves the album out`() =
        runTest(mainDispatcher.dispatcher) {
            val playing = song.copy(trackNumber = 3)
            known(playing)
            val album = (1..5).map {
                testSong(100L + it, "Track $it", artist = "Ravi", album = "Morning Ragas", artistId = 5, albumId = 7)
                    .copy(trackNumber = it)
            }.filter { it.trackNumber != 3 }
            val elsewhere = testSong(200, "Yaman", artist = "Ravi", artistId = 5, albumId = 8)
            library.songs = album + playing + elsewhere
            val viewModel = watched()

            play(playing.mediaUri)
            runCurrent()
            val details = requireNotNull(viewModel.details.value)

            assertEquals(listOf("Track 4", "Track 5", "Track 1", "Track 2"), details.albumMore.map { it.title })
            assertEquals(listOf("Yaman"), details.more.map { it.title })
        }

    @Test
    fun `a song of a storage source is in the cloud, and a downloaded one is on the phone`() =
        runTest(mainDispatcher.dispatcher) {
            val cloud = testSong(2).copy(mediaUri = StorageAddress("s3", "a/b.mp3").uri)
            known(cloud)
            val viewModel = watched()

            play(cloud.mediaUri)
            runCurrent()
            assertEquals(SongPlace.CLOUD, viewModel.details.value?.place)

            downloads.states.value = mapOf(cloud.mediaUri to SongDownload(DownloadState.DONE, 100))
            runCurrent()
            assertEquals(SongPlace.DOWNLOADED, viewModel.details.value?.place)
        }

    @Test
    fun `a failed read gives no details and no crash`() = runTest(mainDispatcher.dispatcher) {
        known(song)
        lookup.failure = IllegalStateException("closed")
        val viewModel = watched()

        play(song.mediaUri)
        runCurrent()

        assertNull(viewModel.details.value)
    }

    @Test
    fun `an item that is not in the library has no details`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = watched()

        play("https://radio.example/stream")
        runCurrent()

        assertNull(viewModel.details.value)
    }

    @Test
    fun `a new song takes the details of the old one away`() = runTest(mainDispatcher.dispatcher) {
        known(song)
        val viewModel = watched()
        play(song.mediaUri)
        runCurrent()

        play("https://radio.example/stream")
        runCurrent()

        assertNull(viewModel.details.value)
    }
}
