/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.di

import com.siliconcircuits.tarangini.core.data.repository.DefaultCarLoudnessSettings
import com.siliconcircuits.tarangini.core.data.repository.DefaultEqualizerRepository
import com.siliconcircuits.tarangini.core.data.repository.DefaultPlayCountSettings
import com.siliconcircuits.tarangini.core.domain.audio.CarLoudnessSettings
import com.siliconcircuits.tarangini.core.domain.playback.PlayCountSettings
import com.siliconcircuits.tarangini.core.domain.repository.EqualizerRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Binds the saved sound settings: the equalizer, the loudness in the car and the play count time. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class SoundSettingsModule {
    @Binds
    abstract fun equalizerRepository(repository: DefaultEqualizerRepository): EqualizerRepository

    @Binds
    abstract fun carLoudnessSettings(settings: DefaultCarLoudnessSettings): CarLoudnessSettings

    @Binds
    abstract fun playCountSettings(settings: DefaultPlayCountSettings): PlayCountSettings
}
