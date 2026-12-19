/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.audio

import com.siliconcircuits.tarangini.core.domain.audio.CarLoudness
import kotlinx.coroutines.flow.Flow

/** How loud the app is in the car. */
interface CarLoudnessSettings {
    /** The saved choice; [CarLoudness.NORMAL] until changed. */
    fun carLoudness(): Flow<CarLoudness>

    /** Saves the choice. */
    suspend fun setCarLoudness(loudness: CarLoudness)
}
