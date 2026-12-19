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
import com.siliconcircuits.tarangini.core.domain.audio.FadeSettings
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** The fade time in the one settings store of the app. */
internal class DefaultFadeSettings @Inject constructor(private val settings: DataStore<Preferences>) : FadeSettings {
    // A settings file that cannot be read gives the first value, as for every other setting.
    override fun fadeMs(): Flow<Int> = settings.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { (it[SettingsKeys.FADE_MS] ?: FadeSettings.DEFAULT_FADE_MS).coerceIn(0, MAX_FADE_MS) }
        .distinctUntilChanged()

    override suspend fun setFadeMs(fadeMs: Int) {
        settings.edit { it[SettingsKeys.FADE_MS] = fadeMs.coerceIn(0, MAX_FADE_MS) }
    }

    private companion object {
        // A longer fade would hold a pause back for too long.
        const val MAX_FADE_MS = 10_000
    }
}
