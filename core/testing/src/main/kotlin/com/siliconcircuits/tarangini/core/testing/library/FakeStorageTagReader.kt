/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.testing.library

import com.siliconcircuits.tarangini.core.domain.storage.FileTags
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import com.siliconcircuits.tarangini.core.domain.storage.StorageTagReader

/** Gives the tags set in [tags] by file address, and null for any other file. Counts the reads. */
class FakeStorageTagReader(val tags: MutableMap<StorageAddress, FileTags> = mutableMapOf()) : StorageTagReader {
    /** The files read so far, in order. */
    val read = mutableListOf<StorageAddress>()

    /** When true every read fails, as a read with no network does. */
    var failing = false

    /** The tags set for [address], no tags for any other file, or null while [failing]. */
    override suspend fun read(address: StorageAddress): FileTags? {
        read += address
        return if (failing) null else tags[address] ?: FileTags()
    }
}
