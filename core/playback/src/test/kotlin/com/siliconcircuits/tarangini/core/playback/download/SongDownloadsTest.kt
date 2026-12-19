/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.download

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadProgress
import androidx.media3.exoplayer.offline.DownloadRequest
import com.siliconcircuits.tarangini.core.domain.download.DownloadState
import com.siliconcircuits.tarangini.core.domain.download.SongDownload
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import com.siliconcircuits.tarangini.core.testing.library.testSong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// The download classes of Media3 are API that may still change.
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class SongDownloadsTest {
    private val cloud = StorageAddress("s3", "a.mp3").uri
    private val other = StorageAddress("s3", "b.mp3").uri

    private fun download(state: Int, percent: Float = 0f): Download {
        val request = DownloadRequest.Builder(cloud, Uri.parse(cloud)).build()
        val progress = DownloadProgress().apply { percentDownloaded = percent }
        // Media3 asks for a reason with a stopped and with a failed download.
        val stop = if (state == Download.STATE_STOPPED) 1 else Download.STOP_REASON_NONE
        val failure = if (state ==
            Download.STATE_FAILED
        ) {
            Download.FAILURE_REASON_UNKNOWN
        } else {
            Download.FAILURE_REASON_NONE
        }
        return Download(request, state, 0, 0, 0, stop, failure, progress)
    }

    @Test
    fun `only cloud songs that are not on the phone yet are downloaded, each once`() {
        val songs = listOf(
            testSong(1).copy(mediaUri = cloud),
            testSong(2).copy(mediaUri = other),
            testSong(3).copy(mediaUri = other),
            testSong(4).copy(mediaUri = "content://media/external/audio/media/4"),
        )

        assertEquals(listOf(other), songsToDownload(songs, mapOf(cloud to SongDownload(DownloadState.DONE, 100))))
    }

    @Test
    fun `a failed or waiting download is asked for again`() {
        val songs = listOf(testSong(1).copy(mediaUri = cloud))

        assertEquals(listOf(cloud), songsToDownload(songs, mapOf(cloud to SongDownload(DownloadState.FAILED))))
    }

    @Test
    fun `the states of Media3 become the states of the app, with the percent`() {
        assertEquals(SongDownload(DownloadState.WAITING), download(Download.STATE_QUEUED).toSongDownload())
        assertEquals(SongDownload(DownloadState.WAITING), download(Download.STATE_STOPPED).toSongDownload())
        assertEquals(
            SongDownload(DownloadState.RUNNING, 42),
            download(Download.STATE_DOWNLOADING, 42.7f).toSongDownload(),
        )
        assertEquals(SongDownload(DownloadState.DONE, 100), download(Download.STATE_COMPLETED).toSongDownload())
        assertEquals(SongDownload(DownloadState.FAILED, 10), download(Download.STATE_FAILED, 10f).toSongDownload())
        assertNull(download(Download.STATE_REMOVING).toSongDownload())
    }

    @Test
    fun `an unknown percent counts as nothing yet`() {
        assertEquals(SongDownload(DownloadState.RUNNING, 0), download(Download.STATE_DOWNLOADING, -1f).toSongDownload())
    }

    @Test
    fun `downloads wait for Wi-Fi only while the setting asks for it`() {
        assertTrue(requirementsFor(wifiOnly = true).isUnmeteredNetworkRequired)
        assertFalse(requirementsFor(wifiOnly = false).isUnmeteredNetworkRequired)
        assertTrue(requirementsFor(wifiOnly = false).isNetworkRequired)
    }

    @Test
    fun `a download removed while the list was read does not come back from it`() {
        val kept = SongDownload(DownloadState.DONE, 100)
        val stored = mapOf(cloud to kept, other to kept)
        val seen = mapOf(cloud to SongDownload(DownloadState.RUNNING, 5))

        val merged = mergeStored(stored, seen, removed = setOf(other))

        assertEquals(mapOf(cloud to SongDownload(DownloadState.RUNNING, 5)), merged)
    }

    @Test
    fun `a download added again after its removal is kept, as the change seen is newer`() {
        val added = SongDownload(DownloadState.WAITING)

        val merged = mergeStored(mapOf(cloud to added), mapOf(cloud to added), removed = setOf(cloud))

        assertEquals(mapOf(cloud to added), merged)
    }
}
