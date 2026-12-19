/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.session

import android.os.Bundle
import android.os.Looper
import android.os.Process
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaLibraryInfo
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionError
import com.siliconcircuits.tarangini.core.domain.model.QueueSource
import com.siliconcircuits.tarangini.core.domain.model.QueueSourceKind
import com.siliconcircuits.tarangini.core.playback.TestPlaybackApp
import com.siliconcircuits.tarangini.core.playback.browse.BrowseItems
import com.siliconcircuits.tarangini.core.playback.browse.BrowseLabels
import com.siliconcircuits.tarangini.core.playback.browse.BrowseTree
import com.siliconcircuits.tarangini.core.playback.browse.CarSearch
import com.siliconcircuits.tarangini.core.playback.browse.MediaId
import com.siliconcircuits.tarangini.core.playback.mapper.toPlaylistMetadata
import com.siliconcircuits.tarangini.core.playback.service.PlaybackService
import com.siliconcircuits.tarangini.core.testing.library.FakeFavouriteRepository
import com.siliconcircuits.tarangini.core.testing.library.FakeLibraryLetters
import com.siliconcircuits.tarangini.core.testing.library.FakeLibraryRepository
import com.siliconcircuits.tarangini.core.testing.library.FakePlayHistory
import com.siliconcircuits.tarangini.core.testing.library.FakePlaylistRepository
import com.siliconcircuits.tarangini.core.testing.library.FakeSearchRepository
import com.siliconcircuits.tarangini.core.testing.library.FakeSongAddresses
import com.siliconcircuits.tarangini.core.testing.library.FakeSongLookup
import com.siliconcircuits.tarangini.core.testing.library.testFolder
import com.siliconcircuits.tarangini.core.testing.library.testSong
import java.util.concurrent.ExecutionException
import kotlinx.coroutines.MainScope
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** A tap on "Play all" or "Shuffle all" of a folder, as the session gets it. */
// The test only way to make a caller is an API that Media3 may still change.
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = TestPlaybackApp::class)
class FolderPlayCallbackTest {
    private val controller = Robolectric.buildService(PlaybackService::class.java)
    private val service = controller.create().get()
    private val library = FakeLibraryRepository().apply {
        folders = listOf(testFolder(1, "Music"), testFolder(2, "Old", parentId = 1), testFolder(3, "Empty"))
        songs = (1L..20L).map { testSong(it) }
        folderOfSong = songs.associate { it.id to if (it.id <= 10) 1L else 2L }
    }
    private val callback = run {
        val items = BrowseItems(labels)
        val tree = BrowseTree(
            library,
            FakeLibraryLetters(library),
            items,
            FakeFavouriteRepository(),
            FakePlayHistory(),
            FakePlaylistRepository(),
        )
        val search = CarSearch(FakeSearchRepository(), library, items)
        val car = CarLibrary(
            tree,
            search,
            CarPlay(MainScope(), tree, search, FakeSongAddresses(library), FakeSongLookup(library = library)) { null },
            CarProblems(noAccess = { null }, noSongs = { null }),
        )
        val callers = CallerPolicy(service.packageName, Process.myUid()) { name, uid -> name == CAR && uid == CAR_UID }
        PlaybackSessionCallback(callers, MainScope(), car, { it }, { _, _, _ -> }, { null })
    }
    private val theCar = caller(CAR, CAR_UID)
    private val session = requireNotNull(service.onGetSession(caller(service.packageName, Process.myUid())))
    private val allSongs = library.songs.map { it.mediaUri }

    @After
    fun destroyService() {
        controller.destroy()
    }

    private fun tap(folderId: Long, shuffle: Boolean) = callback.onSetMediaItems(
        session,
        theCar,
        listOf(MediaItem.Builder().setMediaId(MediaId.PlayFolder(folderId, shuffle).encode()).build()),
        0,
        0,
    )

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    @Test
    fun `Play all plays the folder and the folders in it in list order, with shuffle off`() {
        session.player.shuffleModeEnabled = true
        session.player.playlistMetadata = QueueSource(QueueSourceKind.ALBUM, "Morning Ragas").toPlaylistMetadata()

        val queue = tap(1, shuffle = false).get()
        idle()

        assertEquals(allSongs, queue.mediaItems.map { it.mediaId })
        assertEquals(0, queue.startIndex)
        assertFalse(session.player.shuffleModeEnabled)
        assertEquals(null, session.player.playlistMetadata.title)
    }

    @Test
    fun `Shuffle all keeps the list, turns shuffle on and starts at a random song`() {
        val starts = (1..30).map {
            val queue = tap(1, shuffle = true).get()
            assertEquals(allSongs, queue.mediaItems.map { it.mediaId })
            queue.startIndex
        }
        idle()

        assertTrue(starts.all { it in allSongs.indices })
        assertTrue(starts.toSet().size > 1)
        assertTrue(session.player.shuffleModeEnabled)
    }

    @Test
    fun `an empty or unknown folder plays nothing and leaves shuffle as it was`() {
        listOf(3L, 99L).forEach { folder ->
            val answer = tap(folder, shuffle = true)
            idle()

            assertThrows(ExecutionException::class.java) { answer.get() }
        }
        assertFalse(session.player.shuffleModeEnabled)
    }

    @Test
    fun `the car cannot open Play all as a list`() {
        val id = MediaId.PlayFolder(1, shuffle = false).encode()

        val answer = callback.onGetChildren(session, theCar, id, 0, 100, null).get()

        assertEquals(SessionError.ERROR_BAD_VALUE, answer.resultCode)
    }
}

private val labels = BrowseLabels(
    "Library", "Songs", "Albums", "Artists", "Folders", "No album", "No artist", null,
    favourites = "Favourites",
    favouritesIcon = null,
    recent = "Recent",
    recentIcon = null,
    playlists = "Playlists",
    mostPlayed = "Most played",
    mostPlayedIcon = null,
)

private fun caller(packageName: String, uid: Int): MediaSession.ControllerInfo =
    MediaSession.ControllerInfo.createTestOnlyControllerInfo(
        packageName,
        1,
        uid,
        MediaLibraryInfo.VERSION_INT,
        MediaLibraryInfo.INTERFACE_VERSION,
        true,
        Bundle.EMPTY,
        true,
    )

private const val CAR = "com.google.android.projection.gearhead"
private val CAR_UID = Process.myUid() + 7
