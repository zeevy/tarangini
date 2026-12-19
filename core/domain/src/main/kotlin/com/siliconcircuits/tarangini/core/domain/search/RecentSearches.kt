/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.search

import kotlinx.coroutines.flow.Flow

/**
 * The texts a person searched for, newest first, kept on the phone only. The search screen shows
 * them before anything is typed and when nothing is found.
 */
interface RecentSearches {
    /** The saved texts, newest first, at most [MAX_SAVED]. */
    fun texts(): Flow<List<String>>

    /**
     * Saves [text] as the newest. Spaces at the ends are cut, the same text typed in another case
     * is saved once, and a text with no letter and no digit is not saved.
     */
    suspend fun add(text: String)

    /** Forgets all saved texts. */
    suspend fun clear()

    companion object {
        /** The most texts kept. */
        const val MAX_SAVED = 10

        /** The longest text kept; a longer one is cut. */
        const val MAX_LENGTH = 60
    }
}
