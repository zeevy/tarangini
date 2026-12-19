/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.download

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * Sends the changes to [TaranginiDownloadService]. They come from a tap in the app, so the app is in
 * front and the service may be started as a plain service; it puts itself in front while it works.
 */
// The download classes of Media3 are API that may still change.
@OptIn(UnstableApi::class)
internal class ServiceDownloadCommands @Inject constructor(@param:ApplicationContext private val context: Context) {
    /** Downloads the cloud song with this media address. */
    fun add(mediaUri: String) {
        val request = DownloadRequest.Builder(mediaUri, Uri.parse(mediaUri)).build()
        DownloadService.sendAddDownload(context, TaranginiDownloadService::class.java, request, false)
    }

    /** Removes the download of the song with this media address. */
    fun remove(mediaUri: String) =
        DownloadService.sendRemoveDownload(context, TaranginiDownloadService::class.java, mediaUri, false)

    /** Removes every download. */
    fun removeAll() = DownloadService.sendRemoveAllDownloads(context, TaranginiDownloadService::class.java, false)
}
