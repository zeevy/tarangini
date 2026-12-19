/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import com.siliconcircuits.tarangini.core.data.settings.SettingsKeys
import com.siliconcircuits.tarangini.core.domain.download.DownloadSettings
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** The download setting in the one settings store of the app. */
internal class DefaultDownloadSettings @Inject constructor(private val settings: DataStore<Preferences>) :
    DownloadSettings {
    override fun wifiOnly(): Flow<Boolean> = switch(SettingsKeys.DOWNLOADS_WIFI_ONLY)

    override suspend fun setWifiOnly(wifiOnly: Boolean) {
        settings.edit { it[SettingsKeys.DOWNLOADS_WIFI_ONLY] = wifiOnly }
    }

    override fun keepPlayed(): Flow<Boolean> = switch(SettingsKeys.KEEP_PLAYED_SONGS)

    override suspend fun setKeepPlayed(keepPlayed: Boolean) {
        settings.edit { it[SettingsKeys.KEEP_PLAYED_SONGS] = keepPlayed }
    }

    // Both switches are on until changed. A settings file that cannot be read gives the first value,
    // as for every other setting.
    private fun switch(key: Preferences.Key<Boolean>): Flow<Boolean> = settings.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[key] ?: true }
        .distinctUntilChanged()
}
