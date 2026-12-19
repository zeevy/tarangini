/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.repository

import com.siliconcircuits.tarangini.core.data.local.dao.ListAddressDao
import com.siliconcircuits.tarangini.core.data.local.dao.SongAddress
import com.siliconcircuits.tarangini.core.data.local.dao.SongAddressDao
import com.siliconcircuits.tarangini.core.data.mapper.toMediaUri
import com.siliconcircuits.tarangini.core.domain.library.SongAddresses
import com.siliconcircuits.tarangini.core.domain.model.FavouriteSort
import com.siliconcircuits.tarangini.core.domain.model.SongList
import com.siliconcircuits.tarangini.core.domain.model.SongSort
import javax.inject.Inject

/** Reads the media addresses of a song list from the library index, in the order its screen shows. */
internal class DefaultSongAddresses @Inject constructor(
    private val library: SongAddressDao,
    private val lists: ListAddressDao,
) : SongAddresses {
    override suspend fun mediaUris(list: SongList): List<String> = rows(list).map(SongAddress::toMediaUri)

    private suspend fun rows(list: SongList): List<SongAddress> = when (list) {
        is SongList.All -> when (list.sort) {
            SongSort.TITLE -> library.byTitle()
            SongSort.ARTIST -> library.byArtist()
            SongSort.ALBUM -> library.byAlbum()
            SongSort.DATE_ADDED -> library.byDateAdded()
            SongSort.DURATION -> library.byDuration()
        }

        is SongList.OfAlbum -> library.ofAlbum(list.albumId)

        is SongList.OfArtist -> library.ofArtist(list.artistId)

        is SongList.InFolder ->
            if (list.withSubfolders) library.underFolder(list.folderId) else library.inFolder(list.folderId)

        is SongList.OfGenre -> lists.ofGenre(list.genreId)

        is SongList.Favourites -> lists.favourites(byTitle = list.sort == FavouriteSort.TITLE)

        is SongList.OfPlaylist -> lists.ofPlaylist(list.playlistId)
    }
}
