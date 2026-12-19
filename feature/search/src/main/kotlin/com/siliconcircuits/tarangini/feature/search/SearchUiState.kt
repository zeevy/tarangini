/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.search

import com.siliconcircuits.tarangini.core.domain.model.Album
import com.siliconcircuits.tarangini.core.domain.model.Artist
import com.siliconcircuits.tarangini.core.domain.model.SearchPlace
import com.siliconcircuits.tarangini.core.domain.model.SearchResults
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.domain.search.SearchMatch

/** Which group of results the chips under the field show. */
internal enum class SearchKind {
    /** Songs, albums and artists, a few of each. */
    ALL,

    /** Songs only, as many as the search gives. */
    SONGS,

    /** Albums only. */
    ALBUMS,

    /** Artists only. */
    ARTISTS,
}

/**
 * Where the words of the search text are in the texts of one row, as character ranges. A row can
 * mark them. Empty lists mean nothing to mark.
 *
 * @property title the ranges in the title of a song or an album, or in the name of an artist
 * @property artist the ranges in the artist of a song or an album
 * @property album the ranges in the album of a song
 */
internal data class RowMatches(
    val title: List<IntRange> = emptyList(),
    val artist: List<IntRange> = emptyList(),
    val album: List<IntRange> = emptyList(),
) {
    companion object {
        /** A row with nothing to mark. */
        val None = RowMatches()
    }
}

/** The matches of every row of one result, found for the text that was searched. */
internal class SearchMatches private constructor(
    private val songs: Map<Long, RowMatches>,
    private val albums: Map<Long, RowMatches>,
    private val artists: Map<Long, RowMatches>,
) {
    /** The ranges to mark in [song]. */
    fun of(song: Song): RowMatches = songs[song.id] ?: RowMatches.None

    /** The ranges to mark in [album]. */
    fun of(album: Album): RowMatches = albums[album.id] ?: RowMatches.None

    /** The ranges to mark in [artist]. */
    fun of(artist: Artist): RowMatches = artists[artist.id] ?: RowMatches.None

    companion object {
        /** No row has a match. */
        val None = SearchMatches(emptyMap(), emptyMap(), emptyMap())

        /** Finds where the words of [text] are in each row of [results]. */
        fun of(text: String, results: SearchResults): SearchMatches = SearchMatches(
            songs = results.songs.associate { song ->
                song.id to RowMatches(
                    title = SearchMatch.ranges(song.title, text),
                    artist = SearchMatch.ranges(song.artist, text),
                    album = SearchMatch.ranges(song.album, text),
                )
            },
            albums = results.albums.associate { album ->
                album.id to RowMatches(
                    title = SearchMatch.ranges(album.title, text),
                    artist = SearchMatch.ranges(album.artist, text),
                )
            },
            artists = results.artists.associate { it.id to RowMatches(title = SearchMatch.ranges(it.name, text)) },
        )
    }
}

/**
 * What the search found.
 *
 * @property searched the text the results belong to. It can be older than what is in the field
 * @property results what was found, or null while nothing was searched yet
 * @property failed true when the last search went wrong
 * @property place where the songs of the results come from
 * @property kind the group the chips show
 * @property more the groups that have more rows than are shown; a tap on "See all" shows them
 * @property matches where the words of [searched] are in each row, for a row that can mark them
 * @property recent the texts of the last searches, newest first
 */
internal data class SearchUiState(
    val searched: String = "",
    val results: SearchResults? = null,
    val failed: Boolean = false,
    val place: SearchPlace = SearchPlace.ALL,
    val kind: SearchKind = SearchKind.ALL,
    val more: Set<SearchKind> = emptySet(),
    val matches: SearchMatches = SearchMatches.None,
    val recent: List<String> = emptyList(),
)

/** What a tap or a key on the search screen does. Only the ones that every screen has are required. */
internal class SearchActions(
    val onTextChange: (String) -> Unit,
    val onOpenAlbum: (Album) -> Unit,
    val onOpenArtist: (Artist) -> Unit,
    val onBack: () -> Unit,
    val onKindChange: (SearchKind) -> Unit = {},
    val onPlaceChange: ((SearchPlace) -> Unit)? = null,
    val onRecent: (String) -> Unit = {},
    val onClearRecent: () -> Unit = {},
    val onSearchKey: () -> Unit = {},
)
