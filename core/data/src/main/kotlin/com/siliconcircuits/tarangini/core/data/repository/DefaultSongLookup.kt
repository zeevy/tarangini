/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.repository

import com.siliconcircuits.tarangini.core.data.local.dao.LibraryDao
import com.siliconcircuits.tarangini.core.data.local.dao.SongAddressDao
import com.siliconcircuits.tarangini.core.data.local.dao.SongRow
import com.siliconcircuits.tarangini.core.data.local.entity.SongSource
import com.siliconcircuits.tarangini.core.data.mapper.toSong
import com.siliconcircuits.tarangini.core.data.scan.localSourceIdOf
import com.siliconcircuits.tarangini.core.domain.library.SongLookup
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import javax.inject.Inject

/** [SongLookup] on the library tables. */
internal class DefaultSongLookup @Inject constructor(
    private val library: LibraryDao,
    private val addresses: SongAddressDao,
) : SongLookup {
    override suspend fun byMediaUri(mediaUris: List<String>): Map<String, Song> {
        val local = mediaUris.mapNotNull(::localSourceIdOf)
        // The source id of a storage song is its address.
        val storage = mediaUris.filter { StorageAddress.parse(it) != null }
        return (read(SongSource.LOCAL, local) + read(SongSource.STORAGE, storage)).associateBy(Song::mediaUri)
    }

    // The source id of a storage song is its address, so a song of the phone finds no row here.
    override fun fileVersion(mediaUri: String): String? = addresses.fileVersion(SongSource.STORAGE, mediaUri)

    private suspend fun read(source: SongSource, sourceIds: List<String>): List<Song> = sourceIds
        .distinct()
        .chunked(MAX_IDS_PER_READ)
        .flatMap { library.songsBySourceIds(source, it) }
        .map(SongRow::toSong)

    private companion object {
        /** How many file ids one read takes. SQLite limits the values of one statement. */
        const val MAX_IDS_PER_READ = 500
    }
}
