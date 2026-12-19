/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.settings.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.siliconcircuits.tarangini.core.domain.stats.AppStats
import com.siliconcircuits.tarangini.core.domain.stats.StatsReport
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The Your stats page: the numbers, or null while they are read. */
@HiltViewModel
internal class StatsViewModel @Inject constructor(private val stats: AppStats) : ViewModel() {
    /** The numbers. A failed read leaves the page on its loading text, and the music goes on. */
    val report: StateFlow<StatsReport?> = stats.stats()
        .catch { }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val resets = Channel<Unit>(Channel.BUFFERED)

    /** Fires after the data counters were set back to zero. */
    val dataReset: Flow<Unit> = resets.receiveAsFlow()

    /** Sets the bytes counted for the network back to zero. */
    fun resetDataCounters() {
        viewModelScope.launch {
            runCatching { stats.resetDataCounters() }.onSuccess { resets.send(Unit) }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
