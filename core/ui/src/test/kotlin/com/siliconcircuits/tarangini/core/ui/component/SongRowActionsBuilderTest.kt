/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import com.siliconcircuits.tarangini.core.domain.library.SongRowSources
import com.siliconcircuits.tarangini.core.domain.repository.FavouriteRepository
import com.siliconcircuits.tarangini.core.testing.library.FakeFavouriteRepository
import com.siliconcircuits.tarangini.core.testing.library.FakePlayHistory
import com.siliconcircuits.tarangini.core.testing.library.FakePlaylistRepository
import com.siliconcircuits.tarangini.core.testing.library.FakeSongDownloads
import com.siliconcircuits.tarangini.core.testing.library.testSong
import com.siliconcircuits.tarangini.core.testing.playback.FakeNetworkState
import com.siliconcircuits.tarangini.core.testing.playback.FakePlaybackController
import com.siliconcircuits.tarangini.core.testing.playback.FakePlaybackQueue
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

class SongRowActionsBuilderTest {
    @Test
    fun `a cancelled favourite save stays cancelled`() = runTest {
        var save: Job? = null
        val favourites = object : FavouriteRepository by FakeFavouriteRepository() {
            override suspend fun setFavourite(songId: Long, favourite: Boolean) {
                save = currentCoroutineContext().job
                throw CancellationException("stopped")
            }
        }
        val builder = SongRowActionsBuilder(
            FakePlaybackController(),
            FakePlaybackQueue(),
            favourites,
            FakePlaylistRepository(),
            SongRowSources(FakeSongDownloads(), FakePlayHistory(), FakeNetworkState()),
        )

        builder.build(backgroundScope, onPlay = {}).onSetFavourite(testSong(1), true)
        runCurrent()

        assertTrue(save!!.isCancelled)
    }
}
