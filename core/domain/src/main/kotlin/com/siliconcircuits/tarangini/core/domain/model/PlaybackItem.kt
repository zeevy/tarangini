/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.model

/**
 * One item in the player's queue. A text is null when the player does not know it.
 *
 * @property id the id the item was loaded with
 * @property coverUri the cover address the item came with, used when the id names no song of the phone
 *   or the cloud (a stream)
 * @property isStream true for a radio stream. Its title is the song on air or the name of the station,
 *   and it may have no artist
 * @property durationMs the length the library gave, or null when it is not known or the item is a stream
 */
data class PlaybackItem(
    val id: String,
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val coverUri: String? = null,
    val isStream: Boolean = false,
    val durationMs: Long? = null,
) {
    /**
     * The address of the cover picture. It is made when it is read, not kept: a queue can hold
     * many thousand items, and only the rows on screen and the current song show a cover.
     */
    val artworkUri: String? get() = artworkUriOf(id) ?: coverUri
}
