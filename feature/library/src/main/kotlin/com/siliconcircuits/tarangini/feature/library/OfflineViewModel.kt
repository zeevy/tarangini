/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.siliconcircuits.tarangini.core.domain.download.SongDownloads
import com.siliconcircuits.tarangini.core.domain.network.NetworkState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Tells the Library whether to show the offline strip. It is apart from LibraryViewModel, which has no
 * room left. The strip is only for a library with a cloud source: songs on the phone play offline, so
 * a person with only phone files would get a notice that does not apply to them.
 */
@HiltViewModel
internal class OfflineViewModel @Inject constructor(network: NetworkState, downloads: SongDownloads) : ViewModel() {
    /** True while the phone has no network that reaches the internet and a cloud source is set up. */
    val offline: StateFlow<Boolean> = if (downloads.isAvailable) {
        network.changes()
            .map { !it }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), !network.isOnline())
    } else {
        flowOf(false).stateIn(viewModelScope, SharingStarted.Eagerly, false)
    }
}

private const val STOP_AFTER_MS = 5_000L
