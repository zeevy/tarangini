/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.local.dao

import androidx.room3.ColumnInfo
import androidx.room3.Embedded
import com.siliconcircuits.tarangini.core.data.local.entity.ArtistEntity

/** An artist with the number of their songs that can be played. */
internal data class ArtistRow(
    @Embedded val artist: ArtistEntity,
    @ColumnInfo(name = "song_count") val songCount: Int,
    @ColumnInfo(name = "album_count") val albumCount: Int,
)
