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
import com.siliconcircuits.tarangini.core.domain.theme.ThemeSettings
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** The theme choices in the one settings store of the app. */
internal class DefaultThemeSettings @Inject constructor(private val settings: DataStore<Preferences>) : ThemeSettings {
    // A settings file that cannot be read gives the first values, as for every other setting.
    private val saved: Flow<Preferences> = settings.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }

    override fun dynamicColour(): Flow<Boolean> = saved
        .map { it[SettingsKeys.DYNAMIC_COLOUR_ON] ?: false }
        .distinctUntilChanged()

    override suspend fun setDynamicColour(on: Boolean) {
        settings.edit { it[SettingsKeys.DYNAMIC_COLOUR_ON] = on }
    }

    override fun fullScreen(): Flow<Boolean> = saved
        .map { it[SettingsKeys.FULL_SCREEN] ?: false }
        .distinctUntilChanged()

    override suspend fun setFullScreen(on: Boolean) {
        settings.edit { it[SettingsKeys.FULL_SCREEN] = on }
    }
}
