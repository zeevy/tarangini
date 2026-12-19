/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.repository

import com.siliconcircuits.tarangini.core.data.local.addPlaylist
import com.siliconcircuits.tarangini.core.data.local.addSong
import com.siliconcircuits.tarangini.core.data.local.dao.SongRow
import com.siliconcircuits.tarangini.core.data.local.entity.SongSource
import com.siliconcircuits.tarangini.core.data.local.sortKey
import com.siliconcircuits.tarangini.core.data.local.testDatabase
import com.siliconcircuits.tarangini.core.data.mapper.toSong
import com.siliconcircuits.tarangini.core.domain.model.FavouriteSort
import com.siliconcircuits.tarangini.core.domain.model.SongList
import com.siliconcircuits.tarangini.core.domain.model.SongSort
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Every address list must hold the same songs in the same order as the list of songs it stands for. */
@RunWith(RobolectricTestRunner::class)
class DefaultSongAddressesTest {
    private val database = testDatabase()
    private val library = database.libraryDao()
    private val addresses = DefaultSongAddresses(database.songAddressDao(), database.listAddressDao())
    private var albumId = 0L
    private var artistId = 0L
    private var musicFolder = 0L
    private var genreId = 0L
    private var playlistId = 0L

    @After
    fun closeDatabase() = database.close()

    /**
     * Songs of the phone get a MediaStore number as their id, as a scan gives them.
     * A library where every order matters: equal titles, discs and tracks, dates, lengths, a cloud
     * song, a song whose file is gone, folders inside folders, a genre, favourites and a playlist
     * that holds one song twice.
     */
    @Before
    fun fillLibrary() = runTest {
        val ids = addSongs()
        library.markMissing(listOf(ids.last()), at = 1)
        val first = library.songsByTitle(100, 0).first().song
        albumId = first.albumId
        artistId = first.artistId
        val genres = database.genreDao()
        genreId = genres.saveGenre("Rock", sortKey("Rock"))
        ids.forEach { genres.setGenres(it, listOf(genreId)) }
        val favourites = database.favouriteDao()
        ids.forEachIndexed { at, id -> favourites.addKnownSong(id, addedAt = (at % 2).toLong()) }
        playlistId = database.addPlaylist("Mix")
        val playlists = database.playlistDao()
        listOf(ids[3], ids[0], ids[3], ids[5], ids[4]).forEach { playlists.addItem(playlistId, it, at = 0) }
    }

    /** The songs of the library with their folders. The last one is the song whose file is gone. */
    private suspend fun addSongs(): List<Long> {
        musicFolder = library.saveFolder("Music", "Music", parentId = null)
        val inner = library.saveFolder("Music/Inner", "Inner", parentId = musicFolder)
        return listOf(
            database.addSong(
                "Zebra",
                "Bea",
                "Two",
                sourceId = "1",
                folderId = musicFolder,
                disc = 1,
                track = 2,
                durationMs = 5,
                dateAdded = 3,
            ),
            database.addSong(
                "apple",
                "Abe",
                "One",
                sourceId = "2",
                folderId = inner,
                disc = 1,
                track = 1,
                durationMs = 9,
                dateAdded = 1,
            ),
            database.addSong(
                "Apple",
                "Abe",
                "Two",
                sourceId = "3",
                folderId = musicFolder,
                disc = 1,
                track = 1,
                durationMs = 5,
                dateAdded = 3,
            ),
            database.addSong(
                "Mango",
                "Bea",
                "One",
                sourceId = "4",
                folderId = inner,
                disc = 2,
                track = 1,
                durationMs = 1,
                dateAdded = 2,
            ),
            database.addSong(
                "Cloud",
                "Abe",
                "One",
                sourceId = "tarangini-storage://s3/a%2Fb.mp3",
                source = SongSource.STORAGE,
                dateAdded = 4,
            ),
            database.addSong("Gone", "Abe", "One", sourceId = "5", folderId = musicFolder),
        )
    }

    private fun List<SongRow>.uris() = map { it.toSong().mediaUri }

    @Test
    fun `the library in every order gives the same addresses as its songs`() = runTest {
        val songs = mapOf(
            SongSort.TITLE to library.songsByTitle(100, 0),
            SongSort.ARTIST to library.songsByArtist(100, 0),
            SongSort.ALBUM to library.songsByAlbum(100, 0),
            SongSort.DATE_ADDED to library.songsByDateAdded(100, 0),
            SongSort.DURATION to library.songsByDuration(100, 0),
        )

        songs.forEach { (sort, rows) ->
            assertEquals(sort.name, rows.uris(), addresses.mediaUris(SongList.All(sort)))
        }
        // The song whose file is gone is left out, and the cloud song is there with its own address.
        assertEquals(5, songs.getValue(SongSort.TITLE).size)
        assertTrue("tarangini-storage://s3/a%2Fb.mp3" in addresses.mediaUris(SongList.All(SongSort.TITLE)))
    }

    @Test
    fun `an album, an artist and a folder give the same addresses as their songs`() = runTest {
        assertEquals(library.songsOfAlbum(albumId, 100, 0).uris(), addresses.mediaUris(SongList.OfAlbum(albumId)))
        assertEquals(library.songsOfArtist(artistId, 100, 0).uris(), addresses.mediaUris(SongList.OfArtist(artistId)))
        assertEquals(
            library.songsInFolder(musicFolder, 100, 0).uris(),
            addresses.mediaUris(SongList.InFolder(musicFolder, withSubfolders = false)),
        )
        assertEquals(
            library.songsUnderFolder(musicFolder, 100, 0).uris(),
            addresses.mediaUris(SongList.InFolder(musicFolder, withSubfolders = true)),
        )
        assertEquals(4, addresses.mediaUris(SongList.InFolder(musicFolder, withSubfolders = true)).size)
    }

    @Test
    fun `a genre, the favourites and a playlist give the same addresses as their songs`() = runTest {
        assertEquals(
            database.genreDao().songsOfGenre(genreId, 100, 0).uris(),
            addresses.mediaUris(SongList.OfGenre(genreId)),
        )
        for (sort in FavouriteSort.entries) {
            assertEquals(
                sort.name,
                database.favouriteDao().favouriteSongs(100, 0, byTitle = sort == FavouriteSort.TITLE).uris(),
                addresses.mediaUris(SongList.Favourites(sort)),
            )
        }
        val playlist = database.playlistDao().items(playlistId, 100, 0).map { it.row.toSong().mediaUri }
        assertEquals(playlist, addresses.mediaUris(SongList.OfPlaylist(playlistId)))
        // The song that is in the playlist twice comes twice; the one whose file is gone is left out.
        assertEquals(4, playlist.size)
    }
}
