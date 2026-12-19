/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.audio

import com.siliconcircuits.tarangini.core.domain.audio.CarLoudnessSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Hands [processor] the gain of the saved choice while the phone is connected to a car, and no gain
 * otherwise. A new choice and a car that comes or goes are heard while the song plays.
 */
internal fun followCarLoudness(
    saved: CarLoudnessSettings,
    inCar: Flow<Boolean>,
    processor: LoudnessProcessor,
    scope: CoroutineScope,
): Job = scope.launch {
    combine(saved.carLoudness(), inCar) { loudness, car -> if (car) loudness.gainDb else 0f }
        .collect(processor::setGainDb)
}
