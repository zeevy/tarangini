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
import com.siliconcircuits.tarangini.core.domain.search.RecentSearches
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * The recent searches in the one settings store of the app, as one text with a line for each
 * search. A search text never holds a line break, so the line is a safe divider.
 */
internal class DefaultRecentSearches @Inject constructor(private val settings: DataStore<Preferences>) :
    RecentSearches {
    // A settings file that cannot be read gives an empty list, as for every other setting.
    override fun texts(): Flow<List<String>> = settings.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { saved -> split(saved[SettingsKeys.RECENT_SEARCHES]) }
        .distinctUntilChanged()

    override suspend fun add(text: String) {
        val clean = clean(text)
        if (clean.none(Char::isLetterOrDigit)) return
        settings.edit { saved ->
            val kept = split(saved[SettingsKeys.RECENT_SEARCHES]).filterNot { it.equals(clean, ignoreCase = true) }
            saved[SettingsKeys.RECENT_SEARCHES] =
                (listOf(clean) + kept).take(RecentSearches.MAX_SAVED).joinToString(DIVIDER)
        }
    }

    override suspend fun clear() {
        settings.edit { it.remove(SettingsKeys.RECENT_SEARCHES) }
    }

    /** One line with single spaces, cut at the longest length. The text is a person's, so it is checked. */
    private fun clean(text: String): String = text.replace(spaces, " ").trim().take(RecentSearches.MAX_LENGTH).trim()

    private fun split(saved: String?): List<String> =
        saved.orEmpty().split(DIVIDER).filter { it.isNotBlank() }.take(RecentSearches.MAX_SAVED)

    private companion object {
        const val DIVIDER = "\n"
        val spaces = Regex("""\s+""")
    }
}
