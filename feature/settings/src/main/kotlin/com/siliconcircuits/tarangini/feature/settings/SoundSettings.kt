/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.settings

import com.siliconcircuits.tarangini.core.domain.audio.CarLoudnessSettings
import com.siliconcircuits.tarangini.core.domain.audio.FadeSettings
import com.siliconcircuits.tarangini.core.domain.playback.PlayCountSettings
import com.siliconcircuits.tarangini.core.domain.repository.EqualizerRepository
import javax.inject.Inject

/** Where the choices of the Playback group are saved. */
internal class SoundSettings @Inject constructor(
    val equalizer: EqualizerRepository,
    val fade: FadeSettings,
    val carLoudness: CarLoudnessSettings,
    val playCount: PlayCountSettings,
)
