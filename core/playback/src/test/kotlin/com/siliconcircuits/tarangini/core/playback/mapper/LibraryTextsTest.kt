/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.mapper

import androidx.media3.common.MediaItem
import com.siliconcircuits.tarangini.core.testing.library.FakeGenreRepository
import com.siliconcircuits.tarangini.core.testing.library.FakeSongLookup
import com.siliconcircuits.tarangini.core.testing.library.testSong
import com.siliconcircuits.tarangini.core.testing.station.FakeStationStreams
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LibraryTextsTest {
    private val uri = "content://media/external/audio/media/7"
    private val item = MediaItem.Builder().setMediaId(uri).setUri(uri).build()

    private suspend fun textsOf(artist: String): MediaItem {
        val song = testSong(7, title = "Andama Ne Peremiti").copy(mediaUri = uri, artist = artist)
        return LibraryTexts(
            FakeSongLookup(listOf(song)),
            FakeStationStreams(),
            FakeGenreRepository(),
            unknownArtist = "Unknown artist",
        ) { false }.addTo(listOf(item)).single()
    }

    @Test
    fun `a song with no artist gets the unknown artist text`() = runTest {
        // With no artist, the media controls of the phone print the word "null".
        assertEquals("Unknown artist", textsOf(artist = "").mediaMetadata.artist)
    }

    @Test
    fun `a song with an artist keeps it`() = runTest {
        assertEquals("Ravi Shankar", textsOf(artist = "Ravi Shankar").mediaMetadata.artist)
    }
}
