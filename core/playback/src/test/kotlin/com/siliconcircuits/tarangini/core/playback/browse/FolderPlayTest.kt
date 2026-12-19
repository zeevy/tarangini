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
import com.siliconcircuits.tarangini.core.testing.library.testFolder
import com.siliconcircuits.tarangini.core.testing.library.testSong
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** "Play all" and "Shuffle all" at the top of a folder in the car. */
@RunWith(RobolectricTestRunner::class)
class FolderPlayTest {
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

    private val play = MediaId.PlayFolder(1, shuffle = false)
    private val shuffle = MediaId.PlayFolder(1, shuffle = true)

    private suspend fun under(id: MediaId) = requireNotNull(tree.children(id, 4))

    private suspend fun ids(id: MediaId) = under(id).map { MediaId.parse(it.mediaId) }

    /** Music (1) holds Old (2); Empty (3) holds no song. */
    private fun folders() {
        library.folders = listOf(testFolder(1, "Music"), testFolder(2, "Old", parentId = 1), testFolder(3, "Empty"))
    }

    @Test
    fun `a folder with songs starts with Play all and Shuffle all, which play and open nothing`() = runTest {
        folders()
        library.songs = listOf(testSong(1))
        library.folderOfSong = mapOf(1L to 1L)

        val rows = under(MediaId.Folder(1))

        assertEquals(listOf("Play all", "Shuffle all"), rows.take(2).map { it.mediaMetadata.title.toString() })
        assertEquals(listOf(play, shuffle), ids(MediaId.Folder(1)).take(2))
        rows.take(2).forEach {
            assertEquals(true, it.mediaMetadata.isPlayable)
            assertEquals(false, it.mediaMetadata.isBrowsable)
        }
    }

    @Test
    fun `a folder with only folders has the two rows and plays the songs below it`() = runTest {
        folders()
        library.songs = listOf(testSong(1), testSong(2))
        library.folderOfSong = mapOf(1L to 2L, 2L to 2L)

        assertEquals(listOf(play, shuffle, MediaId.Folder(2)), ids(MediaId.Folder(1)))
        assertEquals(listOf(1L, 2L), tree.folderSongs(1).map { it.id })
    }

    @Test
    fun `an empty folder has no rows, and its Play all is not an item`() = runTest {
        folders()

        assertEquals(emptyList<MediaId>(), ids(MediaId.Folder(3)))
        assertNull(tree.item(MediaId.PlayFolder(3, shuffle = false)))
        assertNull(tree.item(MediaId.PlayFolder(99, shuffle = true)))
    }

    @Test
    fun `the two rows are items of their own and have nothing under them`() = runTest {
        folders()
        library.songs = listOf(testSong(1))
        library.folderOfSong = mapOf(1L to 1L)

        assertEquals("Shuffle all", tree.item(shuffle)?.mediaMetadata?.title)
        assertNull(tree.children(play, 4))
    }

    @Test
    fun `a folder plays no more songs than one read of the library gives`() = runTest {
        folders()
        library.songs = (1L..700L).map { testSong(it) }
        library.folderOfSong = library.songs.associate { it.id to 2L }

        assertEquals(500, tree.folderSongs(1).size)
    }
}
