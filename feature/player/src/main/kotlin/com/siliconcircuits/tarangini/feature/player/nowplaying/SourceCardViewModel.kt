/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.player.nowplaying

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.siliconcircuits.tarangini.core.domain.download.SongDownloads
import com.siliconcircuits.tarangini.core.domain.model.Song
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * The one action of the source card of the full player: removing the download of the song that
 * plays. It is its own view model because the other two of the full player have no room for more.
 */
@HiltViewModel
internal class SourceCardViewModel @Inject constructor(private val downloads: SongDownloads) : ViewModel() {
    /** Removes the download of [song] from the phone. The song stays in the library. A failure leaves it as it was. */
    fun removeDownload(song: Song) {
        viewModelScope.launch {
            // The card still shows the download after a failure, so the person can try again.
            runCatching { downloads.remove(listOf(song)) }.onFailure { if (it is CancellationException) throw it }
        }
    }
}
