/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.kept

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import com.siliconcircuits.tarangini.core.playback.storage.StorageDataSource

/**
 * The storage side of a copy. When the storage tells another size of the whole file than the one in
 * the key, the file was replaced after the last scan. Its copy is then dropped and nothing more is
 * written under that key, so old and new bytes are never kept as one song.
 */
// The data source classes of Media3 are API that may still change.
@OptIn(UnstableApi::class)
internal class SameFileSource(private val storage: DataSource, private val cache: KeptCache) :
    DataSource by storage {
    override fun open(dataSpec: DataSpec): Long {
        val length = storage.open(dataSpec)
        val key = dataSpec.key
        val total = (storage as? StorageDataSource)?.totalBytes
        if (key != null && total != null && replaced(key, total)) {
            cache.changed += key
            cache.remove(key)
        }
        return length
    }

    private fun replaced(key: String, total: Long) = sizeIn(key).let { it > 0 && it != total }

    // Kotlin does not hand on the default methods of a Java interface.
    override fun getResponseHeaders(): Map<String, List<String>> = storage.responseHeaders
}
