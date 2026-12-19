/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.extension

import androidx.compose.runtime.compositionLocalOf
import com.siliconcircuits.tarangini.core.domain.model.ArtistPhoto

/**
 * The photos of the artists, by the exact name of the artist. An artist with no photo shows the first
 * letters of the name. The app provides them; a preview and a test have none.
 */
val LocalArtistPhotos = compositionLocalOf<Map<String, ArtistPhoto>> { emptyMap() }
