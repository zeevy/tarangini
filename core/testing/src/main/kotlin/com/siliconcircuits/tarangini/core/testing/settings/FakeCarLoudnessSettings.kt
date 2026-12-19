/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.testing.settings

import com.siliconcircuits.tarangini.core.domain.audio.CarLoudness
import com.siliconcircuits.tarangini.core.domain.audio.CarLoudnessSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** A car loudness setting for tests that keeps the value in memory. */
class FakeCarLoudnessSettings(loudness: CarLoudness = CarLoudness.NORMAL) : CarLoudnessSettings {
    /** The saved choice. */
    val saved = MutableStateFlow(loudness)

    override fun carLoudness(): Flow<CarLoudness> = saved

    override suspend fun setCarLoudness(loudness: CarLoudness) {
        saved.value = loudness
    }
}
