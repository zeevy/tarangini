/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library.playlist

import com.siliconcircuits.tarangini.core.domain.model.Page
import com.siliconcircuits.tarangini.core.domain.model.PlaylistSong
import com.siliconcircuits.tarangini.core.domain.repository.PlaylistRepository

/** Every song of a playlist in its order, read in pages. */
internal suspend fun PlaylistRepository.wholeList(playlistId: Long): List<PlaylistSong> {
    val all = mutableListOf<PlaylistSong>()
    do {
        val page = songs(playlistId, Page(Page.MAX_LIMIT, all.size))
        all += page
    } while (page.size == Page.MAX_LIMIT)
    return all
}
