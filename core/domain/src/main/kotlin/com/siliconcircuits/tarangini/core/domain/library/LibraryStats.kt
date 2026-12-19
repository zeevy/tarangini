/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.library

import com.siliconcircuits.tarangini.core.domain.storage.StorageProblem
import kotlinx.coroutines.flow.Flow

/**
 * How much of the library one source gives, and when it was last scanned.
 *
 * @property songs the songs of the source that are there; a song whose file is gone is not counted
 * @property albums the albums that hold such a song
 * @property artists the artists of such songs
 * @property lastScanMs the time of the last scan that read the source, or null when it was never scanned
 * @property problem why the last scan could not read a storage source, or null when it could or the
 *   reason was only the network. A good listing clears it
 */
data class SourceStats(
    val songs: Int,
    val albums: Int,
    val artists: Int,
    val lastScanMs: Long?,
    val problem: StorageProblem? = null,
)

/** The numbers shown for each source in Settings. */
interface LibraryStats {
    /**
     * The stats of [source]: [PHONE] or the id of a storage source such as `s3`. A new value comes
     * after every change of the library and every scan.
     */
    fun of(source: String): Flow<SourceStats>

    companion object {
        /** The source of the songs on the phone. */
        const val PHONE = "phone"
    }
}
