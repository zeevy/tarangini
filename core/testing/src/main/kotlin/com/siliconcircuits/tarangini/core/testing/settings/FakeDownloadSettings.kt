/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.testing.settings

import com.siliconcircuits.tarangini.core.domain.download.DownloadSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** The download settings in memory. A test reads and sets [wifiOnly] and [keepPlayed]. */
class FakeDownloadSettings : DownloadSettings {
    val wifiOnly = MutableStateFlow(true)

    override fun wifiOnly(): Flow<Boolean> = wifiOnly

    override suspend fun setWifiOnly(wifiOnly: Boolean) {
        this.wifiOnly.value = wifiOnly
    }

    val keepPlayed = MutableStateFlow(true)

    override fun keepPlayed(): Flow<Boolean> = keepPlayed

    override suspend fun setKeepPlayed(keepPlayed: Boolean) {
        this.keepPlayed.value = keepPlayed
    }
}
