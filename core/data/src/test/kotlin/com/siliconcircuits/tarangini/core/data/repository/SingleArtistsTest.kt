/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.repository

import com.siliconcircuits.tarangini.core.data.local.addSong
import com.siliconcircuits.tarangini.core.data.local.testDatabase
import com.siliconcircuits.tarangini.core.domain.model.LetterCount
import com.siliconcircuits.tarangini.core.domain.model.Page
import com.siliconcircuits.tarangini.core.domain.model.SongList
import com.siliconcircuits.tarangini.core.testing.library.FakeSongDownloads
import dagger.Lazy
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** An artist is each single name of an artist tag: a song of "A, B" is a song of A and a song of B. */
@RunWith(RobolectricTestRunner::class)
class SingleArtistsTest {
    private val database = testDatabase()
    private val library = DefaultLibraryRepository(database.libraryDao(), database.folderDao()) { it }
    private val search =
        DefaultSearchRepository(database.searchDao(), database.libraryDao(), Lazy { FakeSongDownloads() })
    private val addresses = DefaultSongAddresses(database.songAddressDao(), database.listAddressDao())
    private var nextFileId = 1

    @After
    fun closeDatabase() = database.close()

    private suspend fun song(title: String, artist: String, album: String = "Album") =
        database.addSong(title, artist, album, "${nextFileId++}")

    private suspend fun duetAndSolo() {
        song("Duet", "Hariprasad Chaurasia, Ravi Shankar", album = "Together")
        song("Solo", "Ravi Shankar", album = "Alone")
    }

    private suspend fun artistNamed(name: String) = library.artists(Page()).single { it.name == name }

    @Test
    fun `the artist list has each single artist once and no joined names`() = runTest {
        duetAndSolo()

        val artists = library.artists(Page())

        assertEquals(listOf("Hariprasad Chaurasia", "Ravi Shankar"), artists.map { it.name })
        assertEquals(listOf(1, 2), artists.map { it.songCount })
    }

    @Test
    fun `an artist has every song they are part of, alone or with others`() = runTest {
        duetAndSolo()
        val ravi = artistNamed("Ravi Shankar")

        assertEquals(listOf("Duet", "Solo"), library.songsOfArtist(ravi.id, Page()).map { it.title })
        assertEquals(
            listOf("Duet"),
            library.songsOfArtist(artistNamed("Hariprasad Chaurasia").id, Page()).map {
                it.title
            },
        )
        assertEquals(2, addresses.mediaUris(SongList.OfArtist(ravi.id)).size)
    }

    @Test
    fun `go to artist from a duet opens the songs and album of that whole tag`() = runTest {
        duetAndSolo()
        val duet = library.songsOfArtist(artistNamed("Ravi Shankar").id, Page()).first()

        assertEquals(listOf("Duet"), library.songsOfArtist(duet.artistId, Page()).map { it.title })
        assertEquals(listOf("Together"), library.albumsOfArtist(duet.artistId).map { it.title })
        assertEquals(1, addresses.mediaUris(SongList.OfArtist(duet.artistId)).size)
    }

    @Test
    fun `a song keeps its whole artist tag for its rows`() = runTest {
        duetAndSolo()

        val duet = library.songsOfArtist(artistNamed("Ravi Shankar").id, Page()).first()

        assertEquals("Hariprasad Chaurasia, Ravi Shankar", duet.artist)
    }

    @Test
    fun `the albums of an artist are the ones with a song of theirs`() = runTest {
        duetAndSolo()

        val albums = library.albumsOfArtist(artistNamed("Ravi Shankar").id)

        assertEquals(listOf("Alone", "Together"), albums.map { it.title })
    }

    @Test
    fun `the letters count the single artists`() = runTest {
        duetAndSolo()

        assertEquals(
            listOf(LetterCount("h", 1), LetterCount("r", 1)),
            DefaultLibraryLetters(database.letterDao()).ofArtists().map { it.copy(letter = it.letter.lowercase()) },
        )
    }

    @Test
    fun `a search lists the single artist that matches, not the others of a duet`() = runTest {
        duetAndSolo()

        val found = search.search("ravi").artists

        assertEquals(listOf("Ravi Shankar"), found.map { it.name })
        assertEquals(listOf(2), found.map { it.songCount })
    }

    @Test
    fun `a search by initials still finds a song with one artist`() = runTest {
        song("Ee Reyi", "S.P. Balasubrahmanyam")

        assertEquals(listOf("S.P. Balasubrahmanyam"), search.search("spb").artists.map { it.name })
    }
}
