/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.settings.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.siliconcircuits.tarangini.core.domain.download.DownloadSettings
import com.siliconcircuits.tarangini.core.domain.download.KeptSongs
import com.siliconcircuits.tarangini.core.domain.download.SongDownloads
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The Downloads group of Settings.
 *
 * @property wifiOnly true while downloads wait for Wi-Fi
 * @property usedBytes how much the downloaded songs take on the phone
 * @property keepPlayed true while a cloud song heard to its end stays on the phone
 * @property playedBytes how much the songs kept after playing take on the phone
 */
internal data class DownloadsUiState(
    val wifiOnly: Boolean = true,
    val usedBytes: Long = 0,
    val keepPlayed: Boolean = true,
    val playedBytes: Long = 0,
)

@HiltViewModel
internal class DownloadsViewModel @Inject constructor(
    private val settings: DownloadSettings,
    private val downloads: SongDownloads,
    private val kept: KeptSongs,
) : ViewModel() {
    private val removedSignal = Channel<Unit>(Channel.BUFFERED)
    private val playedRemovedSignal = Channel<Unit>(Channel.BUFFERED)

    /** False with no cloud storage: the group is then not shown. */
    val isAvailable: Boolean = downloads.isAvailable

    val state: StateFlow<DownloadsUiState> =
        combine(
            settings.wifiOnly(),
            downloads.usedBytes(),
            settings.keepPlayed(),
            kept.usedBytes(),
            ::DownloadsUiState,
        )
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), DownloadsUiState())

    /** Saves whether downloads wait for Wi-Fi. */
    fun setWifiOnly(wifiOnly: Boolean) {
        viewModelScope.launch { settings.setWifiOnly(wifiOnly) }
    }

    /** Switching off also removes the songs kept so far: [KeptSongs] watches the setting. */
    fun setKeepPlayed(keepPlayed: Boolean) {
        viewModelScope.launch { settings.setKeepPlayed(keepPlayed) }
    }

    /** Tells once each time the played songs were removed. */
    val playedRemoved: Flow<Unit> = playedRemovedSignal.receiveAsFlow()

    /** Removes the downloads of songs that were played. */
    fun removePlayed() {
        viewModelScope.launch {
            kept.removeAll()
            playedRemovedSignal.send(Unit)
        }
    }

    /** Tells once each time every download was removed. */
    val removed: Flow<Unit> = removedSignal.receiveAsFlow()

    /** Removes every download. */
    fun removeAll() {
        viewModelScope.launch {
            downloads.removeAll()
            removedSignal.send(Unit)
        }
    }

    private companion object {
        const val STOP_AFTER_MS = 5_000L
    }
}
