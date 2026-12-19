/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.library

import com.siliconcircuits.tarangini.core.domain.model.SongList

/**
 * The media addresses of a whole list of songs, for Play all, Shuffle and the queue. It reads only
 * the addresses, so a list of thousands of songs makes no song objects.
 */
interface SongAddresses {
    /** The media addresses of every song of [list], in the order the list is shown. */
    suspend fun mediaUris(list: SongList): List<String>
}
