/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library.list

import com.siliconcircuits.tarangini.core.domain.library.SongRowSources
import com.siliconcircuits.tarangini.core.domain.model.Page
import com.siliconcircuits.tarangini.core.domain.model.QueueSource
import com.siliconcircuits.tarangini.core.domain.model.QueueSourceKind
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.testing.library.FakeFavouriteRepository
import com.siliconcircuits.tarangini.core.testing.library.FakePlayHistory
import com.siliconcircuits.tarangini.core.testing.library.FakePlaylistRepository
import com.siliconcircuits.tarangini.core.testing.library.FakeSongAddresses
import com.siliconcircuits.tarangini.core.testing.library.FakeSongDownloads
import com.siliconcircuits.tarangini.core.testing.library.testSong
import com.siliconcircuits.tarangini.core.testing.playback.FakeNetworkState
import com.siliconcircuits.tarangini.core.testing.playback.FakePlaybackController
import com.siliconcircuits.tarangini.core.testing.playback.FakePlaybackQueue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class SongActionsTest {
    private val playback = FakePlaybackController()
    private val favourites = FakeFavouriteRepository()
    private val queue = FakePlaybackQueue()
    private val history = FakePlayHistory()
    private val network = FakeNetworkState()
    private val actions =
        SongActions(
            playback,
            queue,
            favourites,
            FakePlaylistRepository(),
            SongRowSources(FakeSongDownloads(), history, network),
            FakeSongAddresses(),
        )
    private val songs = listOf(testSong(1), testSong(2), testSong(3))

    private suspend fun slowUris(): List<String> {
        delay(100)
        return songs.map { it.mediaUri }
    }

    @Test
    fun `a second tap takes the place of a first one that still reads the list`() = runTest {
        val rows = actions.rowActions(backgroundScope, uris = ::slowUris)

        rows.onPlay(songs[0])
        rows.onPlay(songs[2])
        advanceTimeBy(1_000)

        assertEquals(listOf("play [test:1, test:2, test:3] from 2"), playback.commands)
    }

    @Test
    fun `a song that left the list plays alone`() = runTest {
        val rows = actions.rowActions(backgroundScope, uris = ::slowUris)

        rows.onPlay(testSong(9))
        advanceTimeBy(1_000)

        assertEquals(listOf("play [test:9] from 0"), playback.commands)
    }

    @Test
    fun `a row can read how often its song was heard`() = runTest {
        history.songPlayed(songs[1].id)
        val rows = actions.rowActions(backgroundScope, uris = ::slowUris)

        assertEquals(1, rows.plays?.invoke(songs[1])?.count)
        assertEquals(0, rows.plays?.invoke(songs[0])?.count)
    }

    @Test
    fun `the rows know while the phone is offline`() = runTest {
        val rows = actions.rowActions(backgroundScope, uris = ::slowUris)
        backgroundScope.launch { rows.offline.collect {} }

        network.online.value = false
        advanceTimeBy(1_000)

        assertEquals(true, rows.offline.value)
    }

    @Test
    fun `a list that cannot be read plays the song alone`() = runTest {
        val rows = actions.rowActions(backgroundScope) { error("disk full") }

        rows.onPlay(songs[1])
        advanceTimeBy(1_000)

        assertEquals(listOf("play [test:2] from 0"), playback.commands)
    }

    @Test
    fun `a row can mark its song as a favourite, and every row sees the mark`() = runTest {
        val rows = actions.rowActions(backgroundScope, uris = ::slowUris)
        val otherList = actions.rowActions(backgroundScope, uris = ::slowUris)

        rows.onSetFavourite(songs[1], true)
        advanceTimeBy(1_000)
        val marked = otherList.favourites.value
        rows.onSetFavourite(songs[1], false)
        advanceTimeBy(1_000)

        assertEquals(setOf(2L), marked)
        assertEquals(emptySet<Long>(), otherList.favourites.value)
    }

    @Test
    fun `play all plays the whole list in its order from the first song, with its source`() = runTest {
        val play = actions.listPlay(
            backgroundScope,
            QueueSource.named(QueueSourceKind.ARTIST, "Ravi Shankar"),
            ::slowUris,
        )

        play.onPlay()
        advanceTimeBy(1_000)

        assertEquals(listOf("play [test:1, test:2, test:3] from 0 as ARTIST Ravi Shankar in order"), playback.commands)
    }

    @Test
    fun `add to queue adds the whole list to the end and tells how many songs it added`() = runTest {
        val play = actions.listPlay(backgroundScope, uris = ::slowUris)
        val added = mutableListOf<Int>()
        backgroundScope.launch { play.added.collect { added += it } }

        play.onAddToQueue()
        advanceTimeBy(1_000)

        assertEquals(listOf("addToEnd [test:1, test:2, test:3]"), queue.commands)
        assertEquals(listOf(3), added)
        assertEquals(emptyList<String>(), playback.commands)
    }

    @Test
    fun `an empty list or one that cannot be read plays nothing and adds nothing`() = runTest {
        val empty = actions.listPlay(backgroundScope) { emptyList() }
        val broken = actions.listPlay(backgroundScope) { error("disk full") }
        val added = mutableListOf<Int>()
        backgroundScope.launch { broken.added.collect { added += it } }

        empty.onPlay()
        empty.onShuffle()
        broken.onAddToQueue()
        advanceTimeBy(1_000)

        assertEquals(emptyList<String>(), playback.commands)
        assertEquals(emptyList<String>(), queue.commands)
        assertEquals(emptyList<Int>(), added)
    }

    @Test
    fun `the addresses of a list that is no list of the library are read page by page to the end`() = runTest {
        val long = List(1_200) { testSong(it.toLong()) }
        val asked = mutableListOf<Page>()

        val uris = actions.urisOf { page -> long.drop(page.offset).take(page.limit).also { asked += page } }

        assertEquals(long.map { it.mediaUri }, uris)
        assertEquals(listOf(Page(500, 0), Page(500, 500), Page(500, 1_000)), asked)
    }
}
