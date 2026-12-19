/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.hook

import kotlinx.coroutines.flow.Flow

/**
 * How long the crossfade between two songs is. The app has no crossfade setting yet, so its version
 * gives 0. The player does the fade itself, so the hook only gives the length.
 */
fun interface CrossfadeLength {
    /** The length in milliseconds, 0 for no crossfade, given again each time it changes. */
    fun millis(): Flow<Int>
}
