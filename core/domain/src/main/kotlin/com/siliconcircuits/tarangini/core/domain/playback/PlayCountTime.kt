/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.playback

import kotlinx.coroutines.flow.Flow

/**
 * How much of a song must be heard before it counts as played.
 *
 * @property seconds the time, or null for the full song. A song shorter than the time counts near its end.
 */
@Suppress("MagicNumber") // Each name says its number.
enum class PlayCountTime(val seconds: Int?) {
    SECONDS_5(5),
    SECONDS_10(10),
    SECONDS_15(15),
    SECONDS_20(20),
    SECONDS_30(30),
    SECONDS_60(60),
    FULL(null),
    ;

    companion object {
        /** The time of a new install. */
        val DEFAULT = SECONDS_30
    }
}

/** The saved [PlayCountTime]. */
interface PlayCountSettings {
    /** The picked time. [PlayCountTime.DEFAULT] until changed. */
    fun playCountTime(): Flow<PlayCountTime>

    /** Saves the time; a song that plays now is counted by it at once. */
    suspend fun setPlayCountTime(time: PlayCountTime)
}
