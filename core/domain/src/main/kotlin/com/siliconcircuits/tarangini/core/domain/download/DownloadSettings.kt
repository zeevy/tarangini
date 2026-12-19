/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.download

import kotlinx.coroutines.flow.Flow

/** The settings of the songs kept on the phone, kept in the settings store of the app. */
interface DownloadSettings {
    /** True while songs download only on Wi-Fi and other networks that cost nothing per byte. On until changed. */
    fun wifiOnly(): Flow<Boolean>

    /** Saves whether songs download only on Wi-Fi. */
    suspend fun setWifiOnly(wifiOnly: Boolean)

    /** True while a cloud song heard to its end stays on the phone. On until changed. */
    fun keepPlayed(): Flow<Boolean>

    /** Saves whether played songs stay on the phone. */
    suspend fun setKeepPlayed(keepPlayed: Boolean)
}
