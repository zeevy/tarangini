/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.testing.settings

import com.siliconcircuits.tarangini.core.domain.audio.FadeSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** A fade setting for tests that keeps the value in memory. */
class FakeFadeSettings(fadeMs: Int = FadeSettings.DEFAULT_FADE_MS) : FadeSettings {
    /** The saved fade time. */
    val saved = MutableStateFlow(fadeMs)

    override fun fadeMs(): Flow<Int> = saved

    override suspend fun setFadeMs(fadeMs: Int) {
        saved.value = fadeMs
    }
}
