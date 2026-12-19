/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library.playlist

import com.siliconcircuits.tarangini.core.domain.download.SongDownloads
import com.siliconcircuits.tarangini.feature.library.list.SongActions
import javax.inject.Inject

/** The song services a playlist screen needs besides the playlist itself, handed in as one. */
internal class PlaylistSongServices @Inject constructor(val downloads: SongDownloads, val rows: SongActions)
