/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.download

import kotlinx.coroutines.flow.Flow

/**
 * Cloud songs that stayed on the phone because they were heard to their end. The app keeps and
 * removes them by itself, apart from the downloads the person makes. It watches the setting
 * [DownloadSettings.keepPlayed] and removes every kept song when it is off.
 */
interface KeptSongs {
    /** How many bytes the kept songs take on the phone. */
    fun usedBytes(): Flow<Long>

    /** Removes every kept song from the phone; the songs stay in the library. */
    suspend fun removeAll()

    /** Removes the kept songs of the storage source with [sourceId], such as when its connection is removed. */
    suspend fun removeSource(sourceId: String)
}
