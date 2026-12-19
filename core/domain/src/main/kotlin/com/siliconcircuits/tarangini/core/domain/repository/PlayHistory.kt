/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.repository

import com.siliconcircuits.tarangini.core.domain.model.Page
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.domain.model.SongPlays
import kotlinx.coroutines.flow.Flow

/** What the person heard: one entry per song, with the time it played last and how often it played. */
interface PlayHistory {
    /** Counts one play of a song, now. A song the library does not know is left alone. */
    suspend fun songPlayed(songId: Long)

    /**
     * Adds [ms] of sound heard to the day, and to the song when it has a play. [carMs] is the part of
     * [ms] heard while Android Auto was connected. A song that is not in the library has no id.
     */
    suspend fun addListened(songId: Long?, ms: Long, carMs: Long)

    /** The songs heard last whose file is there, the newest first, each song once. At most [MAX_RECENT]. */
    suspend fun recentSongs(limit: Int = MAX_RECENT): List<Song>

    /**
     * The songs heard most often whose file is there, the one with the most plays first. Songs with
     * the same count come in the order they were heard last. At most [MAX_RECENT].
     */
    suspend fun mostPlayedSongs(limit: Int = MAX_RECENT): List<Song>

    /**
     * The songs of the library whose file is there and that have no play in the history, A to Z by
     * title, one [page] at a time. A song leaves this list with its first counted play, and comes back
     * after [clear].
     */
    suspend fun neverPlayedSongs(page: Page): List<Song>

    /** The plays of one song: none for a song never played, for one the library does not know and after [clear]. */
    suspend fun playsOf(songId: Long): SongPlays

    /** Fires at the start and after every play that was counted, and after the history was cleared. */
    fun changes(): Flow<Unit>

    /** Forgets every play, the counts too. */
    suspend fun clear()

    companion object {
        /** A list of recent songs is short: it is for a quick way back, not a record. */
        const val MAX_RECENT = 50
    }
}
