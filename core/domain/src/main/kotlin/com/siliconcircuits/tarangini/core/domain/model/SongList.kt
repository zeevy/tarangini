/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.model

/** A list of songs as a screen shows it, named so its media addresses can be read in the same order. */
sealed interface SongList {
    /** Every song of the library in the order [sort]. */
    data class All(val sort: SongSort) : SongList

    /** The songs of an album. */
    data class OfAlbum(val albumId: Long) : SongList

    /** The songs of an artist. */
    data class OfArtist(val artistId: Long) : SongList

    /** The songs of a folder, with the songs of every folder below it when [withSubfolders] is true. */
    data class InFolder(val folderId: Long, val withSubfolders: Boolean) : SongList

    /** The songs of a genre. */
    data class OfGenre(val genreId: Long) : SongList

    /** The favourite songs in the order [sort]. */
    data class Favourites(val sort: FavouriteSort) : SongList

    /** The songs of a playlist in its order. A song that is in it twice comes twice. */
    data class OfPlaylist(val playlistId: Long) : SongList
}
