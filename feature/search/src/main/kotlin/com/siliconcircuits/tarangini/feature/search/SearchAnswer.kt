/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.search

import com.siliconcircuits.tarangini.core.domain.model.SearchPlace
import com.siliconcircuits.tarangini.core.domain.model.SearchResults
import com.siliconcircuits.tarangini.core.domain.repository.SearchRepository

/** The rows of a group in the overview. A group with more rows has a "See all". */
internal const val OVERVIEW_ROWS = 8

/** The rows to ask for: one more than the overview shows, so it is known there is more; a group view takes the most. */
internal fun limitFor(kind: SearchKind): Int = if (kind ==
    SearchKind.ALL
) {
    OVERVIEW_ROWS + 1
} else {
    SearchRepository.MAX_LIMIT
}

/**
 * The screen state for [all], the answer to a search of [text]: cut to what [kind] shows, with the
 * groups that have more rows than are shown, and the places of the words in each row.
 */
internal fun answerOf(text: String, place: SearchPlace, kind: SearchKind, all: SearchResults): SearchUiState {
    val shown = when (kind) {
        SearchKind.ALL -> SearchResults(
            all.songs.take(OVERVIEW_ROWS),
            all.albums.take(OVERVIEW_ROWS),
            all.artists.take(OVERVIEW_ROWS),
        )

        SearchKind.SONGS -> SearchResults(songs = all.songs)

        SearchKind.ALBUMS -> SearchResults(albums = all.albums)

        SearchKind.ARTISTS -> SearchResults(artists = all.artists)
    }
    val more = if (kind == SearchKind.ALL) {
        buildSet {
            if (all.songs.size > OVERVIEW_ROWS) add(SearchKind.SONGS)
            if (all.albums.size > OVERVIEW_ROWS) add(SearchKind.ALBUMS)
            if (all.artists.size > OVERVIEW_ROWS) add(SearchKind.ARTISTS)
        }
    } else {
        emptySet()
    }
    return SearchUiState(
        searched = text,
        results = shown,
        place = place,
        kind = kind,
        more = more,
        matches = SearchMatches.of(text, shown),
    )
}
