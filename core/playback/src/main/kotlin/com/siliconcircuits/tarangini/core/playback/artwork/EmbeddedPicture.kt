/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.artwork

import androidx.annotation.OptIn
import androidx.media3.common.Metadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.metadata.flac.PictureFrame
import androidx.media3.extractor.metadata.id3.ApicFrame
import com.siliconcircuits.tarangini.core.domain.storage.StorageSource
import com.siliconcircuits.tarangini.core.playback.storage.readTags

/** The picture type "front cover" of ID3 and FLAC pictures. */
private const val FRONT_COVER = 3

/** The largest picture that is taken from a file. A tag comes from outside and can claim much more. */
internal const val MAX_PICTURE_BYTES = 8 * 1024 * 1024

/**
 * The picture inside the file at [path]: an ID3 `APIC` frame of an MP3 file, the `covr` atom of an
 * M4A file or a `PICTURE` block of a FLAC file. Only the bytes the reader of the format needs are
 * fetched: the start of the file, and for an M4A file with its tags at the end the place the
 * reader jumps to. Null when the file has no picture or is no MP3, M4A or FLAC file. A failed
 * read throws, so a caller does not take a network fault for a missing picture.
 */
internal fun StorageSource.embeddedPicture(path: String): ByteArray? = pictureIn(readTags(path)?.metadata)

/** The front cover in [metadata], else the first picture, or null when there is none or it is too large. */
// The tag classes of Media3 are marked unstable; they are the only way to read a picture.
@OptIn(UnstableApi::class)
internal fun pictureIn(metadata: Metadata?): ByteArray? {
    val found = metadata?.let { tags -> List(tags.length()) { tags[it] } }.orEmpty().mapNotNull { entry ->
        when (entry) {
            is ApicFrame -> entry.pictureType to entry.pictureData
            is PictureFrame -> entry.pictureType to entry.pictureData
            else -> null
        }
    }.filter { it.second.isNotEmpty() && it.second.size <= MAX_PICTURE_BYTES }
    return (found.firstOrNull { it.first == FRONT_COVER } ?: found.firstOrNull())?.second
}
