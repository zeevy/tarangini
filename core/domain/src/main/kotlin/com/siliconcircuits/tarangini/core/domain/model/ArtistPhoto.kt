/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.model

/**
 * The photo of an artist.
 *
 * @property uri where the copy of the photo on the phone is
 * @property author who took the photo, or empty when it is not known
 * @property licence the licence of the photo, or empty when it is not known
 */
data class ArtistPhoto(val uri: String, val author: String = "", val licence: String = "")
