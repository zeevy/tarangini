/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.source

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import com.siliconcircuits.tarangini.core.playback.source.isStorageAddress

/**
 * Sends a storage address to [storage] and every other address to [other]. The player's own data
 * source hands it every address that is not a file of the phone.
 */
// The data source classes of Media3 are API that may still change.
@OptIn(UnstableApi::class)
internal class StorageRouting(private val storage: DataSource, private val other: DataSource) : DataSource {
    private var current: DataSource? = null

    override fun addTransferListener(transferListener: TransferListener) {
        storage.addTransferListener(transferListener)
        other.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val chosen = if (dataSpec.uri.isStorageAddress()) storage else other
        current = chosen
        return chosen.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        checkNotNull(current) { "Read before open" }.read(buffer, offset, length)

    override fun getUri(): Uri? = current?.uri

    override fun getResponseHeaders(): Map<String, List<String>> = current?.responseHeaders.orEmpty()

    override fun close() {
        val open = current
        current = null
        open?.close()
    }

    /** Makes a [StorageRouting] from a factory for each side. */
    class Factory(private val storage: DataSource.Factory, private val other: DataSource.Factory) :
        DataSource.Factory {
        override fun createDataSource(): DataSource =
            StorageRouting(storage.createDataSource(), other.createDataSource())
    }
}
