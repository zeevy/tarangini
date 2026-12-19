/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.storage

/**
 * Reads the tags and the length of a file of a storage source, for the library scan. The phone
 * gives these for its own files; for a cloud file only the file itself has them.
 */
interface StorageTagReader {
    /**
     * The tags of the file at [address], read from its start (and its end for an M4A file that
     * keeps them there). Null when the file cannot be read now or is no MP3, M4A or FLAC file. Every
     * text is cut to a safe length, because a tag comes from outside.
     */
    suspend fun read(address: StorageAddress): FileTags?
}

/**
 * What the tags of one audio file say. Each value is null when the file does not state it.
 *
 * @property albumArtist the artist of the whole album
 * @property genre the genre tag as the file states it; it can name more than one genre
 * @property durationMs the length, from the headers of the file
 */
data class FileTags(
    val title: String? = null,
    val artist: String? = null,
    val albumArtist: String? = null,
    val album: String? = null,
    val trackNumber: Int? = null,
    val discNumber: Int? = null,
    val year: Int? = null,
    val genre: String? = null,
    val durationMs: Long? = null,
)
