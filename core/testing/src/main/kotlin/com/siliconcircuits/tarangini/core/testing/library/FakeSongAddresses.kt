/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.testing.library

import com.siliconcircuits.tarangini.core.domain.library.SongAddresses
import com.siliconcircuits.tarangini.core.domain.model.Page
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.domain.model.SongList

/**
 * The media addresses of the lists of the fake repositories, in the order those fakes give, so a
 * test sees the same songs in a list and in its queue. A repository that is not handed in has no songs.
 * [reads] counts the calls, and [failing] makes every call throw, as a database that cannot be read.
 */
class FakeSongAddresses(
    private val library: FakeLibraryRepository = FakeLibraryRepository(),
    private val favourites: FakeFavouriteRepository = FakeFavouriteRepository(),
    private val playlists: FakePlaylistRepository = FakePlaylistRepository(),
    private val genres: FakeGenreRepository = FakeGenreRepository(),
) : SongAddresses {
    var reads = 0
        private set
    var failing = false

    override suspend fun mediaUris(list: SongList): List<String> {
        reads++
        check(!failing) { "The library cannot be read" }
        return when (list) {
            is SongList.All -> all { library.songs(list.sort, it) }
            is SongList.OfAlbum -> all { library.songsOfAlbum(list.albumId, it) }
            is SongList.OfArtist -> all { library.songsOfArtist(list.artistId, it) }
            is SongList.InFolder -> all { library.songsInFolder(list.folderId, it, list.withSubfolders) }
            is SongList.OfGenre -> all { genres.songsOfGenre(list.genreId, it) }
            is SongList.Favourites -> all { favourites.songs(it, list.sort) }
            is SongList.OfPlaylist -> all { page -> playlists.songs(list.playlistId, page).map { it.song } }
        }
    }

    private suspend fun all(read: suspend (Page) -> List<Song>): List<String> {
        val uris = mutableListOf<String>()
        do {
            val page = read(Page(Page.MAX_LIMIT, uris.size))
            uris += page.map { it.mediaUri }
        } while (page.size == Page.MAX_LIMIT)
        return uris
    }
}
