/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.testing.library

import com.siliconcircuits.tarangini.core.domain.model.SearchPlace
import com.siliconcircuits.tarangini.core.domain.model.SearchResults
import com.siliconcircuits.tarangini.core.domain.repository.SearchRepository

/**
 * A search for tests. It gives [results] for every text that has a letter or
 * a digit, and keeps the texts it was asked for in [searched], the
 * places in [places] and the limits in [limits].
 */
class FakeSearchRepository : SearchRepository {
    var results = SearchResults()

    /** Results for one text, in place of [results]. */
    val resultsFor = mutableMapOf<String, SearchResults>()
    val searched = mutableListOf<String>()

    /** Results for one text when the middle of words counts too, in place of the others. */
    val insideFor = mutableMapOf<String, SearchResults>()
    val places = mutableListOf<SearchPlace>()
    val limits = mutableListOf<Int>()

    override suspend fun search(text: String, limit: Int, place: SearchPlace, inside: Boolean): SearchResults {
        searched += text
        places += place
        limits += limit
        if (inside) insideFor[text]?.let { return it }
        return if (text.any(Char::isLetterOrDigit)) resultsFor[text] ?: results else SearchResults()
    }

    /** What [closestName] gives for each text; a text not in it has no close name. */
    val closest = mutableMapOf<String, String>()

    override suspend fun closestName(text: String): String? = closest[text]
}
