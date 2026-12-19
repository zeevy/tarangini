/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.player.nowplaying

import com.siliconcircuits.tarangini.core.domain.download.DownloadState
import com.siliconcircuits.tarangini.core.domain.download.SongDownload
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import com.siliconcircuits.tarangini.core.testing.MainDispatcherRule
import com.siliconcircuits.tarangini.core.testing.library.FakeSongDownloads
import com.siliconcircuits.tarangini.core.testing.library.testSong
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The source card of the full player removes the download and nothing else. */
class SourceCardViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    @Test
    fun `removing the download of the song takes only that song away`() = runTest(mainDispatcher.dispatcher) {
        val here = testSong(1).copy(mediaUri = StorageAddress("s3", "a.mp3").uri)
        val other = testSong(2).copy(mediaUri = StorageAddress("s3", "b.mp3").uri)
        val downloads = FakeSongDownloads()
        downloads.states.value = mapOf(
            here.mediaUri to SongDownload(DownloadState.DONE, 100),
            other.mediaUri to SongDownload(DownloadState.DONE, 100),
        )

        SourceCardViewModel(downloads).removeDownload(here)
        advanceUntilIdle()

        assertEquals(setOf(other.mediaUri), downloads.states.value.keys)
    }
}
