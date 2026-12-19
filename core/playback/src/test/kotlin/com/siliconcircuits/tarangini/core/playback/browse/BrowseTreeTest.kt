/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.browse

import androidx.media3.common.MediaItem
import androidx.media3.session.MediaConstants
import com.siliconcircuits.tarangini.core.testing.library.FakeFavouriteRepository
import com.siliconcircuits.tarangini.core.testing.library.FakeGenreRepository
import com.siliconcircuits.tarangini.core.testing.library.FakeLibraryLetters
import com.siliconcircuits.tarangini.core.testing.library.FakeLibraryRepository
import com.siliconcircuits.tarangini.core.testing.library.FakePlayHistory
import com.siliconcircuits.tarangini.core.testing.library.FakePlaylistRepository
import com.siliconcircuits.tarangini.core.testing.library.testAlbum
import com.siliconcircuits.tarangini.core.testing.library.testArtist
import com.siliconcircuits.tarangini.core.testing.library.testFolder
import com.siliconcircuits.tarangini.core.testing.library.testSong
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BrowseTreeTest {
    private val favourites = FakeFavouriteRepository()
    private val history = FakePlayHistory()
    private val playlists = FakePlaylistRepository()
    private val genres = FakeGenreRepository()
    private val library = FakeLibraryRepository()
    private val labels =
        BrowseLabels(
            "Library", "Songs", "Albums", "Artists", "Folders", "Unknown album", "Unknown artist", null,
            favourites = "Favourites",
            favouritesIcon = null,
            recent = "Recent",
            recentIcon = null,
            playlists = "Playlists",
            genres = "Genres",
            unknownGenre = "Unknown",
            mostPlayed = "Most played",
            mostPlayedIcon = null,
        )
    private val tree =
        BrowseTree(library, FakeLibraryLetters(library), BrowseItems(labels), favourites, history, playlists, genres)

    private suspend fun under(id: MediaId, tabLimit: Int = MAX_TABS): List<MediaItem> =
        requireNotNull(tree.children(id, tabLimit))

    private fun List<MediaItem>.titles() = map { it.mediaMetadata.title.toString() }

    private fun List<MediaItem>.ids() = map { it.id() }

    private fun MediaItem.id(): MediaId = requireNotNull(MediaId.parse(mediaId))

    /** A library too long for one list: 60 songs under "a", 50 under "b", 3 that start with a digit or a sign. */
    @Test
    fun `the Favourites tab lists the favourite songs, the one marked last first, and a tap plays them`() = runTest {
        library.songs = listOf(testSong(1, "One"), testSong(2, "Two"), testSong(3, "Three"))
        favourites.known = library.songs
        favourites.setFavourite(3, true)
        favourites.setFavourite(1, true)

        val rows = under(MediaId.Favourites)
        val queue = tree.queue(MediaId.SongIn(3, MediaId.Favourites))

        assertEquals(listOf("One", "Three"), rows.titles())
        assertEquals(listOf(MediaId.SongIn(1, MediaId.Favourites), MediaId.SongIn(3, MediaId.Favourites)), rows.ids())
        assertEquals(listOf(1L, 3L) to 1, queue?.songs?.map { it.id } to queue?.index)
    }

    @Test
    fun `the Recent tab lists the songs heard last, each once, and a tap plays them`() = runTest {
        library.songs = listOf(testSong(1, "One"), testSong(2, "Two"), testSong(3, "Three"))
        history.known = library.songs
        listOf(1L, 2L, 1L).forEach { history.songPlayed(it) }

        val rows = under(MediaId.Recent)
        val queue = tree.queue(MediaId.SongIn(2, MediaId.Recent))

        assertEquals(listOf("One", "Two"), rows.titles())
        assertEquals(listOf(1L, 2L) to 1, queue?.songs?.map { it.id } to queue?.index)
    }

    @Test
    fun `a playlist lists its songs in its order, each once, and a tap plays them from that song on`() = runTest {
        library.songs = listOf(testSong(1, "One"), testSong(2, "Two"), testSong(3, "Three"))
        playlists.known = library.songs
        val id = requireNotNull(playlists.create("Drive"))
        listOf(3L, 1L, 3L, 2L).forEach { playlists.add(id, it) }

        val lists = under(MediaId.Playlists)
        val rows = under(MediaId.Playlist(id))
        val queue = tree.queue(MediaId.SongIn(1, MediaId.Playlist(id)))

        assertEquals(listOf("Drive"), lists.titles())
        assertEquals(listOf(MediaId.Playlist(id)), lists.ids())
        assertEquals(listOf("Three", "One", "Two"), rows.titles())
        assertEquals(listOf(3L, 1L, 2L) to 1, queue?.songs?.map { it.id } to queue?.index)
        assertEquals(emptyList<String>(), under(MediaId.Playlist(999)).titles())
    }

    private fun longLibrary() {
        val a = (1L..60L).map { testSong(it, title = "a song %03d".format(it)) }
        val b = (61L..110L).map { testSong(it, title = "B song %03d".format(it)) }
        val other =
            listOf(testSong(111, title = "9 to 5"), testSong(112, title = "(live)"), testSong(113, title = "1999"))
        library.songs = a + b + other
    }

    @Test
    fun `the top shows its tabs, and the Library shows its six lists`() = runTest {
        assertEquals(listOf("Library", "Favourites", "Recent", "Most played"), under(MediaId.Root).titles())
        assertEquals(
            listOf("Songs", "Albums", "Artists", "Genres", "Folders", "Playlists"),
            under(MediaId.Library).titles(),
        )
    }

    @Test
    fun `the top never shows more tabs than the car allows, and never more than four`() = runTest {
        (0..MAX_TABS).forEach { limit -> assertTrue(under(MediaId.Root, limit).size <= limit) }
        assertTrue(under(MediaId.Root, Int.MAX_VALUE).size <= MAX_TABS)
    }

    @Test
    fun `a short list of songs comes whole, by title, and each song names the list it is in`() = runTest {
        library.songs = listOf(testSong(1, title = "Beta"), testSong(2, title = "alpha"))

        val songs = under(MediaId.Section(LibraryList.SONGS))

        assertEquals(listOf("alpha", "Beta"), songs.titles())
        val list = MediaId.Section(LibraryList.SONGS)
        assertEquals(listOf(MediaId.SongIn(2, list), MediaId.SongIn(1, list)), songs.ids())
        assertNull(songs.first().localConfiguration)
    }

    @Test
    fun `a long list of songs comes as its letters, with digits and signs under one node`() = runTest {
        longLibrary()

        val letters = under(MediaId.Section(LibraryList.SONGS))

        assertEquals(listOf("#", "A", "B"), letters.titles())
        assertTrue(letters.all { it.mediaMetadata.isBrowsable == true && it.mediaMetadata.isPlayable == false })
        val underB = under(letters[2].id())
        assertEquals(50, underB.size)
        assertEquals("B song 061", underB.titles().first())
        assertEquals(listOf("(live)", "1999", "9 to 5"), under(letters[0].id()).titles())
    }

    @Test
    fun `no node gives more rows than one read of the library`() = runTest {
        library.songs = (1L..700L).map { testSong(it, title = "a %04d".format(it)) }

        val letter = under(MediaId.Section(LibraryList.SONGS)).ids().single()

        assertEquals(MAX_ROWS, under(letter).size)
        // An album starts with Play all and Shuffle all, then at most one read of songs.
        assertEquals(MAX_ROWS + 2, under(MediaId.Album(1)).size)
    }

    @Test
    fun `a letter the library does not have gives an empty list`() = runTest {
        longLibrary()

        assertTrue(under(MediaId.Letter(LibraryList.SONGS, 'z'.code)).isEmpty())
        assertTrue(under(MediaId.Letter(LibraryList.ALBUMS, 'z'.code)).isEmpty())
    }

    @Test
    fun `the genres open their songs, a song is under each of its genres, and no genre shows as Unknown`() = runTest {
        val rock = testSong(1, "Rock song")
        val both = testSong(2, "Rock and pop song")
        val plain = testSong(3, "Song with no genre")
        library.songs = listOf(rock, both, plain)
        genres.songsByGenre = linkedMapOf("Pop" to listOf(both), "Rock" to listOf(rock, both), "" to listOf(plain))

        assertEquals(listOf("Pop", "Rock", "Unknown"), under(MediaId.Genres).titles())
        assertEquals(listOf(MediaId.Genre(1), MediaId.Genre(2), MediaId.Genre(3)), under(MediaId.Genres).ids())
        assertEquals(
            listOf(MediaId.SongIn(1, MediaId.Genre(2)), MediaId.SongIn(2, MediaId.Genre(2))),
            under(MediaId.Genre(2)).ids(),
        )
        assertEquals(
            listOf(rock, both) to 1,
            tree.queue(MediaId.SongIn(2, MediaId.Genre(2)))?.let {
                it.songs to
                    it.index
            },
        )
    }

    @Test
    fun `albums and artists open their songs, and a name the files do not give gets a text`() = runTest {
        library.albums = listOf(testAlbum(1, "Kind of Blue", artist = "Miles"), testAlbum(2, "", artist = ""))
        library.artists = listOf(testArtist(1, "Miles"), testArtist(2, ""))
        library.songs = listOf(testSong(1, albumId = 1, artistId = 1), testSong(2, albumId = 2, artistId = 2))

        val albums = under(MediaId.Section(LibraryList.ALBUMS))
        val artists = under(MediaId.Section(LibraryList.ARTISTS))

        assertEquals(listOf("Unknown album", "Kind of Blue"), albums.titles())
        assertEquals("Miles", albums[1].mediaMetadata.artist)
        assertEquals(listOf("Unknown artist", "Miles"), artists.titles())
        assertEquals(MediaId.SongIn(1, MediaId.Album(1)), under(MediaId.Album(1)).ids().last())
        assertEquals(MediaId.SongIn(2, MediaId.Artist(2)), under(MediaId.Artist(2)).ids().last())
    }

    @Test
    fun `the Most played tab lists the songs by their plays, and a tap plays them from that song on`() = runTest {
        library.songs = listOf(testSong(1), testSong(2), testSong(3))
        history.known = library.songs
        listOf(1L, 2L, 2L, 3L, 3L, 3L).forEach { history.songPlayed(it) }

        val rows = under(MediaId.MostPlayed)
        val queue = tree.queue(MediaId.SongIn(2, MediaId.MostPlayed))

        assertEquals(listOf(3L, 2L, 1L).map { MediaId.SongIn(it, MediaId.MostPlayed) }, rows.ids())
        assertEquals(listOf(3L, 2L, 1L) to 1, queue?.songs?.map { it.id } to queue?.index)
    }

    @Test
    fun `an album asks the car for a tile with its cover, and no other row does`() = runTest {
        library.albums = listOf(testAlbum(1, "Kind of Blue", artist = "Miles"))
        library.artists = listOf(testArtist(1, "Miles"))
        val grid = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM
        val key = MediaConstants.EXTRAS_KEY_CONTENT_STYLE_SINGLE_ITEM
        fun MediaItem?.style() = this?.mediaMetadata?.extras?.getInt(key)

        assertEquals(grid, under(MediaId.Section(LibraryList.ALBUMS)).single().style())
        assertEquals(null, under(MediaId.Section(LibraryList.ARTISTS)).single().style())
        assertEquals(null, tree.item(MediaId.Section(LibraryList.ALBUMS)).style())
        assertEquals(null, tree.item(MediaId.Letter(LibraryList.ALBUMS, 'k'.code)).style())
    }

    @Test
    fun `a long list of albums comes as its letters`() = runTest {
        library.albums =
            (1L..150L).map { testAlbum(it, if (it <= 100) "Album %03d".format(it) else "Zebra %03d".format(it)) }

        val letters = under(MediaId.Section(LibraryList.ALBUMS))

        assertEquals(listOf("A", "Z"), letters.titles())
        val underZ = under(letters[1].id())
        assertEquals(50, underZ.size)
        assertEquals(MediaId.Album(101), underZ.ids().first())
    }

    @Test
    fun `a folder shows the folders in it first, then its songs`() = runTest {
        library.folders = listOf(testFolder(1, "Music"), testFolder(2, "Old", parentId = 1))
        library.songs = listOf(testSong(1), testSong(2))
        library.folderOfSong = mapOf(1L to 1L, 2L to 2L)

        assertEquals(listOf(MediaId.Folder(1)), under(MediaId.Folders).ids())
        val rows = listOf(
            MediaId.PlayFolder(1, shuffle = false),
            MediaId.PlayFolder(1, shuffle = true),
            MediaId.Folder(2),
            MediaId.SongIn(1, MediaId.Folder(1)),
        )
        assertEquals(rows, under(MediaId.Folder(1)).ids())
    }

    @Test
    fun `every item either opens a list or plays, never both`() = runTest {
        longLibrary()
        library.albums = listOf(testAlbum(1, "Album"))
        library.artists = listOf(testArtist(1, "Artist"))
        library.folders = listOf(testFolder(1, "Music"))
        library.folderOfSong = mapOf(1L to 1L)

        val seen = walk(MediaId.Root, depth = 0)

        assertTrue(seen.isNotEmpty())
        seen.forEach { (item, _) ->
            assertNotEquals(item.mediaId, item.mediaMetadata.isBrowsable, item.mediaMetadata.isPlayable)
        }
    }

    @Test
    fun `a song is never more than four taps below a tab`() = runTest {
        longLibrary()
        library.albums = listOf(testAlbum(1, "Album"))
        library.artists = listOf(testArtist(1, "Artist"))

        val deepest = walk(MediaId.Root, depth = 0).maxOf { (_, depth) -> depth }

        // Tab, list, letter, song. Folders go as deep as the folders of the phone, so the test has none nested.
        assertEquals(MAX_DEPTH, deepest)
    }

    @Test
    fun `a tap on a song plays the list it was shown in, from that song on`() = runTest {
        library.songs = listOf(testSong(1, albumId = 7), testSong(2, albumId = 7), testSong(3, albumId = 8))

        val queue = requireNotNull(tree.queue(MediaId.SongIn(2, MediaId.Album(7))))

        assertEquals(listOf(1L, 2L), queue.songs.map { it.id })
        assertEquals(1, queue.index)
    }

    @Test
    fun `a tap on a song under a letter plays the songs of that letter`() = runTest {
        longLibrary()
        val letterB = MediaId.Letter(LibraryList.SONGS, 'b'.code)

        val queue = requireNotNull(tree.queue(MediaId.SongIn(70, letterB)))

        assertEquals(50, queue.songs.size)
        assertEquals(70L, queue.songs[queue.index].id)
    }

    @Test
    fun `a song that left its list plays alone, and a song the library does not have plays nothing`() = runTest {
        library.songs = listOf(testSong(1, albumId = 7))

        val moved = requireNotNull(tree.queue(MediaId.SongIn(1, MediaId.Album(99))))

        assertEquals(listOf(1L), moved.songs.map { it.id })
        assertEquals(0, moved.index)
        assertNull(tree.queue(MediaId.SongIn(404, MediaId.Album(7))))
    }

    @Test
    fun `an item is found by its id, and a song has nothing under it`() = runTest {
        library.songs = listOf(testSong(1))
        val song = MediaId.SongIn(1, MediaId.Album(1))

        assertEquals("Library", tree.item(MediaId.Library)?.mediaMetadata?.title)
        assertEquals("Songs", tree.item(MediaId.Section(LibraryList.SONGS))?.mediaMetadata?.title)
        assertEquals(true, tree.item(MediaId.Album(5))?.mediaMetadata?.isBrowsable)
        assertEquals(song.encode(), tree.item(song)?.mediaId)
        assertEquals(true, tree.item(song)?.mediaMetadata?.isPlayable)
        assertNull(tree.item(MediaId.SongIn(404, MediaId.Album(1))))
        assertNull(tree.children(song, MAX_TABS))
        assertFalse(tree.root.mediaMetadata.isPlayable == true)
    }

    /** Every item below [parent] with how many taps below the top it is. */
    private suspend fun walk(parent: MediaId, depth: Int): List<Pair<MediaItem, Int>> = under(parent).flatMap { item ->
        val id = requireNotNull(MediaId.parse(item.mediaId))
        listOf(item to depth) + if (item.mediaMetadata.isPlayable == true) emptyList() else walk(id, depth + 1)
    }

    private companion object {
        const val MAX_TABS = 4
        const val MAX_ROWS = 500
        const val MAX_DEPTH = 3
    }
}
