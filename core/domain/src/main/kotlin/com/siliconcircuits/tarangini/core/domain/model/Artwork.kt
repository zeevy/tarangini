/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.model

import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
/** The name of the content provider that serves covers of this app. It is the application id plus ".artwork". */
const val ARTWORK_AUTHORITY = "com.siliconcircuits.tarangini.artwork"

/** The first path part of the cover address of a song of a storage source. */
const val ARTWORK_STORAGE = "storage"

/**
 * The address of the cover picture of a song, made from the address the
 * song is played from, or null for anything that is not a song of the phone
 * or of a storage source.
 *
 * The phone gives the picture inside a local file there, in a small size.
 * For a song of a storage source the address is one of the artwork provider
 * of this app, `content://<authority>/storage/<source id>/<encoded path>`,
 * so every screen, the notification and the car load it the same way and
 * only the provider knows the source. In both cases an error comes back
 * when the song has no picture, so the address says where to ask, not that
 * a picture exists.
 */
fun artworkUriOf(mediaUri: String): String? = when {
    localSong.matches(mediaUri) -> "$mediaUri/albumart"

    else -> StorageAddress.parse(mediaUri)?.let {
        "content://$ARTWORK_AUTHORITY/$ARTWORK_STORAGE/${it.sourceId}/${it.encodedPath}"
    }
}

// Exactly the address of one audio file of the phone: no query, no fragment and nothing after the number.
private val localSong = Regex("""content://media/[^/?#]+/audio/media/\d+""")
