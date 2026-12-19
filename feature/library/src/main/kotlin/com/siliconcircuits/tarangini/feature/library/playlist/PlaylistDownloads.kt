/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library.playlist

import com.siliconcircuits.tarangini.core.domain.download.SongDownloads
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.feature.library.list.attempt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Downloads every cloud song of a playlist, or removes those downloads. The songs of the phone in
 * it are passed over. [songs] reads the whole playlist at the moment of the tap, so a song added
 * since the screen opened is part of it.
 */
internal class PlaylistDownloads(
    private val scope: CoroutineScope,
    private val downloads: SongDownloads,
    private val songs: suspend () -> List<Song>,
) {
    /** False with no cloud storage: the menu then has no download entries. */
    val isAvailable: Boolean get() = downloads.isAvailable

    /** Downloads the cloud songs of the playlist that are not on the phone yet. */
    fun downloadAll() {
        scope.launch { attempt { downloads.download(songs()) } }
    }

    /** Removes the downloads of the songs of the playlist; the same songs in other lists lose theirs too. */
    fun removeAll() {
        scope.launch { attempt { downloads.remove(songs()) } }
    }
}
