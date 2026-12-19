/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.storage

/**
 * What the copies of one storage are.
 *
 * @property photos the file name of the photo of each artist
 * @property credits the file name of the copy of `credits.json`, or null when there is none
 */
internal data class ArtistPhotoIndex(val photos: Map<String, String> = emptyMap(), val credits: String? = null)
