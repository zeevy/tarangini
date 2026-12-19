/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.browse

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaConstants
import com.siliconcircuits.tarangini.core.testing.library.testSong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// The names of the extras are API of Media3 that may still change.
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class BrowseItemsTest {
    private val labels = BrowseLabels(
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

    @Test
    fun `a downloaded song carries the download mark, another song does not`() {
        val items = BrowseItems(labels) { setOf("test:1") }

        val downloaded = items.song(testSong(1), MediaId.Favourites).mediaMetadata.extras
        val other = items.song(testSong(2), MediaId.Favourites).mediaMetadata.extras

        assertEquals(
            MediaConstants.EXTRAS_VALUE_STATUS_DOWNLOADED,
            downloaded?.getLong(MediaConstants.EXTRAS_KEY_DOWNLOAD_STATUS),
        )
        assertFalse(other?.containsKey(MediaConstants.EXTRAS_KEY_DOWNLOAD_STATUS) == true)
    }
}
