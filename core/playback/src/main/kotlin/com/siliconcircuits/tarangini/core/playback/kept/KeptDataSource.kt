/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.kept

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import java.io.IOException

/**
 * Reads one cloud file: through [copying] under the key of its version, or from [storage] alone
 * when [keyFor] gives no key.
 *
 * A player does not always read a file to its very end. An MP3 reader stops before the tag at the
 * end, and the copy would never be whole. So a rest of at most [REST_BYTES] is read at close, from
 * the request that is already open.
 */
// The data source classes of Media3 are API that may still change.
@OptIn(UnstableApi::class)
internal class KeptDataSource(
    private val cache: KeptCache,
    private val storage: DataSource,
    private val copying: () -> DataSource,
    private val keyFor: (Uri) -> String?,
) : DataSource {
    private val listeners = mutableListOf<TransferListener>()
    private var current: DataSource? = null
    private var key: String? = null
    private var left = C.LENGTH_UNSET.toLong()

    override fun addTransferListener(transferListener: TransferListener) {
        listeners += transferListener
        storage.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val chosen = keyFor(dataSpec.uri)
        if (chosen == null) {
            current = storage
            return storage.open(dataSpec)
        }
        val source = copying().also { made -> listeners.forEach(made::addTransferListener) }
        current = source
        key = chosen
        cache.open.opened(chosen)
        return source.open(dataSpec.buildUpon().setKey(chosen).build()).also { left = it }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        val source = checkNotNull(current) { "Read before open" }
        val read = try {
            source.read(buffer, offset, length)
        } catch (failure: IOException) {
            // A read that failed is not tried again at close. A cancelled load is no fault of the file.
            if (!Thread.currentThread().isInterrupted) left = C.LENGTH_UNSET.toLong()
            throw failure
        }
        if (read > 0 && left != C.LENGTH_UNSET.toLong()) left -= read
        return read
    }

    override fun getUri(): Uri? = current?.uri

    override fun getResponseHeaders(): Map<String, List<String>> = current?.responseHeaders.orEmpty()

    override fun close() {
        val source = current ?: return
        try {
            if (key != null) readRest()
            source.close()
        } finally {
            key?.let(cache.open::closed)
            key = null
            current = null
            left = C.LENGTH_UNSET.toLong()
        }
    }

    // A skip cancels the load, which interrupts its thread, and a network read would then fail. The
    // interrupt is held back for the rest. A rest that cannot be read only leaves the copy short.
    @Suppress("SwallowedException")
    private fun readRest() {
        if (left !in 1..REST_BYTES) return
        val buffer = ByteArray(BUFFER_BYTES)
        val cancelled = Thread.interrupted()
        try {
            while (read(buffer, 0, buffer.size) != C.RESULT_END_OF_INPUT) Unit
        } catch (failure: IOException) {
            return
        } finally {
            if (cancelled) Thread.currentThread().interrupt()
        }
    }

    private companion object {
        /** Far more than an ID3 tag with no picture, and little enough to read after a skip. */
        const val REST_BYTES = 256L * 1024
        const val BUFFER_BYTES = 16 * 1024
    }
}
