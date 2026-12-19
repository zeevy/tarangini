/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.library

import com.siliconcircuits.tarangini.core.domain.model.ArtistPhoto
import kotlinx.coroutines.flow.Flow

/** The photos of the artists that the person keeps in the folder `Artists` of a cloud storage. */
interface ArtistPhotos {
    /** The photos on the phone, by the exact name of the artist. A new value comes after a scan changed them. */
    val photos: Flow<Map<String, ArtistPhoto>>
}
