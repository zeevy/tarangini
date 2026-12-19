/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.testing.library

import com.siliconcircuits.tarangini.core.domain.search.RecentSearches
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Recent searches for tests that keep the texts in memory, with the rules of the real one. */
class FakeRecentSearches(initial: List<String> = emptyList()) : RecentSearches {
    /** The saved texts, newest first. */
    val saved = MutableStateFlow(initial)

    override fun texts(): Flow<List<String>> = saved

    override suspend fun add(text: String) {
        val clean = text.replace(Regex("""\s+"""), " ").trim().take(RecentSearches.MAX_LENGTH).trim()
        if (clean.none(Char::isLetterOrDigit)) return
        saved.value = (listOf(clean) + saved.value.filterNot { it.equals(clean, ignoreCase = true) })
            .take(RecentSearches.MAX_SAVED)
    }

    override suspend fun clear() {
        saved.value = emptyList()
    }
}
