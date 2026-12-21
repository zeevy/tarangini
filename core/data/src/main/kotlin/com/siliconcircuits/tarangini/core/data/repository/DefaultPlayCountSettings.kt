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
import com.siliconcircuits.tarangini.core.domain.playback.PlayCountSettings
import com.siliconcircuits.tarangini.core.domain.playback.PlayCountTime
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** The play count time in the one settings store of the app. */
internal class DefaultPlayCountSettings @Inject constructor(private val settings: DataStore<Preferences>) :
    PlayCountSettings {
    // A settings file that cannot be read gives the first value, as for every other setting.
    override fun playCountTime(): Flow<PlayCountTime> = settings.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { saved -> timeNamed(saved[SettingsKeys.PLAY_COUNT_TIME]) }
        .distinctUntilChanged()

    override suspend fun setPlayCountTime(time: PlayCountTime) {
        settings.edit { it[SettingsKeys.PLAY_COUNT_TIME] = time.name }
    }

    private fun timeNamed(name: String?): PlayCountTime =
        PlayCountTime.entries.firstOrNull { it.name == name } ?: PlayCountTime.DEFAULT
}
