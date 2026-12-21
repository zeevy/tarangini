/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.testing.settings

import com.siliconcircuits.tarangini.core.domain.playback.PlayCountSettings
import com.siliconcircuits.tarangini.core.domain.playback.PlayCountTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** A play count setting for tests that keeps the value in memory. */
class FakePlayCountSettings(time: PlayCountTime = PlayCountTime.DEFAULT) : PlayCountSettings {
    /** The saved time. */
    val saved = MutableStateFlow(time)

    override fun playCountTime(): Flow<PlayCountTime> = saved

    override suspend fun setPlayCountTime(time: PlayCountTime) {
        saved.value = time
    }
}
