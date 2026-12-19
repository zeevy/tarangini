/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.audio

import kotlinx.coroutines.flow.Flow

/** How long the sound fades out before a pause or a song change, and in after it. */
interface FadeSettings {
    /** The fade time in milliseconds; 0 is off. [DEFAULT_FADE_MS] until changed. */
    fun fadeMs(): Flow<Int>

    /** Saves the fade time in milliseconds; 0 turns the fade off. */
    suspend fun setFadeMs(fadeMs: Int)

    companion object {
        /** The fade time of a new install: 2 seconds. */
        const val DEFAULT_FADE_MS = 2_000
    }
}
