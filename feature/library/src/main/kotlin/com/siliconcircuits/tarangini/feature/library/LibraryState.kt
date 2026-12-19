/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library

import com.siliconcircuits.tarangini.core.domain.model.Album
import com.siliconcircuits.tarangini.core.domain.model.AlbumSort
import com.siliconcircuits.tarangini.core.domain.model.Artist
import com.siliconcircuits.tarangini.core.domain.model.Folder
import com.siliconcircuits.tarangini.core.domain.model.LetterIndex
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.domain.model.SongSort
import com.siliconcircuits.tarangini.feature.library.list.PagedItems

/** The lists of the Library tab. The order here is the order of the tabs on screen. */
internal enum class LibraryTab(val title: Int) {
    SONGS(R.string.library_tab_songs),
    ALBUMS(R.string.library_tab_albums),
    ARTISTS(R.string.library_tab_artists),
    FOLDERS(R.string.library_tab_folders),
    GENRES(R.string.library_tab_genres),
    PLAYLISTS(R.string.library_tab_playlists),
    RECENT(R.string.library_tab_recent),
    MOST_PLAYED(R.string.library_tab_most_played),
    NEVER_PLAYED(R.string.library_tab_never_played),
}

/** How many songs, albums and artists the library has, for the top line of each list. */
internal data class ListCounts(val songs: Int, val albums: Int, val artists: Int)

/**
 * Where each first letter starts in the lists by name. A list that is not in the order of its names
 * has [LetterIndex.None], so it shows no headings and no rail.
 */
internal data class ListLetters(
    val songs: LetterIndex = LetterIndex.None,
    val albums: LetterIndex = LetterIndex.None,
    val artists: LetterIndex = LetterIndex.None,
)

/**
 * What the four lists show now.
 *
 * @property folders the top folders, or null until they are read
 * @property sort the order of the songs list
 * @property albumSort the order of the albums list
 * @property counts the sizes of the lists, or null until they are read
 * @property letters where each letter starts, for the headings and the rail
 */
internal data class LibraryState(
    val songs: PagedItems<Song> = PagedItems(),
    val albums: PagedItems<Album> = PagedItems(),
    val artists: PagedItems<Artist> = PagedItems(),
    val folders: List<Folder>? = null,
    val sort: SongSort = SongSort.TITLE,
    val counts: ListCounts? = null,
    val albumSort: AlbumSort = AlbumSort.TITLE,
    val letters: ListLetters = ListLetters(),
)

/** What the Library tab can do besides the actions of a song row. */
internal class LibraryActions(
    val onSort: (SongSort) -> Unit = {},
    val onAlbumSort: (AlbumSort) -> Unit = {},
    val onMoreSongs: () -> Unit = {},
    val onMoreAlbums: () -> Unit = {},
    val onMoreArtists: () -> Unit = {},
    val onOpenAlbum: (Album) -> Unit = {},
    val onOpenArtist: (Artist) -> Unit = {},
    val onOpenFolder: (Folder) -> Unit = {},
    val onRescan: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onSearch: () -> Unit = {},
    val onSettings: () -> Unit = {},
    val onShuffleAll: () -> Unit = {},
)
