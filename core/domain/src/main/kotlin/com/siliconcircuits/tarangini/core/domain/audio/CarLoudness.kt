/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.audio

/**
 * How loud the app is while the phone is connected to a car.
 *
 * @property gainDb how much is added to the sound of the app
 */
enum class CarLoudness(val gainDb: Float) {
    NORMAL(gainDb = 0f),
    LOUDER(gainDb = 4f),
    LOUDEST(gainDb = 8f),
}
