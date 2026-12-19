/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import com.siliconcircuits.tarangini.core.domain.model.Song

/**
 * Where "Go to album" and "Go to artist" of the song menu lead. The app sets it once around all
 * screens, so every list of songs has the two entries and no list passes them down by hand.
 *
 * @property onOpenAlbum opens the album of the song
 * @property onOpenArtist opens the artist of the song
 */
class SongLinks(val onOpenAlbum: (Song) -> Unit, val onOpenArtist: (Song) -> Unit)

/** The links of the song menu. With none set, the menu has no "Go to" entries. */
// The links come from the app shell, which knows the navigation; a parameter on every row would
// have to pass through every list of every feature.
@Suppress("CompositionLocalAllowlist")
val LocalSongLinks: ProvidableCompositionLocal<SongLinks?> = staticCompositionLocalOf { null }
