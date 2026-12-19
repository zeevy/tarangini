/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.browse

import com.siliconcircuits.tarangini.core.testing.library.FakeFavouriteRepository
import com.siliconcircuits.tarangini.core.testing.library.FakeLibraryLetters
import com.siliconcircuits.tarangini.core.testing.library.FakeLibraryRepository
import com.siliconcircuits.tarangini.core.testing.library.FakePlayHistory
import com.siliconcircuits.tarangini.core.testing.library.FakePlaylistRepository
import com.siliconcircuits.tarangini.core.testing.library.testSong
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** "Play all" and "Shuffle all" at the top of an album and of an artist in the car. */
@RunWith(RobolectricTestRunner::class)
class ListPlayTest {
    private val library = FakeLibraryRepository()
    private val labels =
        BrowseLabels(
            "Library", "Songs", "Albums", "Artists", "Folders", "?", "?", null,
            favourites = "Favourites",
            favouritesIcon = null,
            recent = "Recent",
            recentIcon = null,
            playlists = "Playlists",
            mostPlayed = "Most played",
            mostPlayedIcon = null,
            playAll = "Play all",
            shuffleAll = "Shuffle all",
        )
    private val tree = BrowseTree(
        library,
        FakeLibraryLetters(library),
        BrowseItems(labels),
        FakeFavouriteRepository(),
        FakePlayHistory(),
        FakePlaylistRepository(),
    )

    private suspend fun under(id: MediaId) = requireNotNull(tree.children(id, 4))

    private suspend fun ids(id: MediaId) = under(id).map { MediaId.parse(it.mediaId) }

    @Test
    fun `an album and an artist start with Play all and Shuffle all, which play and open nothing`() = runTest {
        library.songs = listOf(testSong(1, albumId = 5, artistId = 7))

        listOf(MediaId.Album(5) to "album", MediaId.Artist(7) to "artist").forEach { (list, _) ->
            val rows = under(list)

            assertEquals(listOf("Play all", "Shuffle all"), rows.take(2).map { it.mediaMetadata.title.toString() })
            assertEquals(
                listOf(MediaId.PlayAll(list, shuffle = false), MediaId.PlayAll(list, shuffle = true)),
                ids(list).take(2),
            )
            rows.take(2).forEach {
                assertEquals(true, it.mediaMetadata.isPlayable)
                assertEquals(false, it.mediaMetadata.isBrowsable)
            }
            assertEquals(MediaId.SongIn(1, list), ids(list)[2])
        }
    }

    @Test
    fun `an album or an artist with no song has no rows, and its Play all is not an item`() = runTest {
        library.songs = listOf(testSong(1, albumId = 5, artistId = 7))

        assertEquals(emptyList<MediaId>(), ids(MediaId.Album(6)))
        assertEquals(emptyList<MediaId>(), ids(MediaId.Artist(8)))
        assertNull(tree.item(MediaId.PlayAll(MediaId.Album(6), shuffle = false)))
        assertNull(tree.item(MediaId.PlayAll(MediaId.Artist(8), shuffle = true)))
    }

    @Test
    fun `the two rows are items of their own and have nothing under them`() = runTest {
        library.songs = listOf(testSong(1, albumId = 5, artistId = 7))
        val shuffle = MediaId.PlayAll(MediaId.Album(5), shuffle = true)

        assertEquals("Shuffle all", tree.item(shuffle)?.mediaMetadata?.title)
        assertNull(tree.children(shuffle, 4))
    }

    @Test
    fun `the songs of Play all are the songs the car shows, 500 at most`() = runTest {
        library.songs = (1L..700L).map { testSong(it, albumId = 5, artistId = 7) }

        assertEquals(500, tree.songsOf(MediaId.Album(5)).size)
        assertEquals(500, tree.songsOf(MediaId.Artist(7)).size)
    }
}
