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
import com.siliconcircuits.tarangini.core.domain.audio.CarLoudness
import com.siliconcircuits.tarangini.core.domain.audio.CarLoudnessSettings
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** The loudness in the car in the one settings store of the app. */
internal class DefaultCarLoudnessSettings @Inject constructor(private val settings: DataStore<Preferences>) :
    CarLoudnessSettings {
    // A settings file that cannot be read gives the first value, as for every other setting.
    override fun carLoudness(): Flow<CarLoudness> = settings.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { saved ->
            CarLoudness.entries.firstOrNull { it.name == saved[SettingsKeys.CAR_LOUDNESS] } ?: CarLoudness.NORMAL
        }
        .distinctUntilChanged()

    override suspend fun setCarLoudness(loudness: CarLoudness) {
        settings.edit { it[SettingsKeys.CAR_LOUDNESS] = loudness.name }
    }
}
