/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.service

import android.content.Context
import com.siliconcircuits.tarangini.core.playback.audio.EqualizerProcessor
import com.siliconcircuits.tarangini.core.playback.audio.LoudnessProcessor
import com.siliconcircuits.tarangini.core.playback.audio.followCarLoudness
import com.siliconcircuits.tarangini.core.playback.audio.followEqualizer
import com.siliconcircuits.tarangini.core.playback.session.CarWithController
import com.siliconcircuits.tarangini.core.playback.session.carConnected
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** The processors of the player, in the order the sound goes through them. */
internal class SoundProcessors {
    val equalizer = EqualizerProcessor()
    val loudness = LoudnessProcessor()
    val inOrder = listOf(equalizer, loudness)
}

/** Keeps the processors in step with the settings and the car, until the returned job is cancelled. */
internal fun SoundProcessors.follow(app: PlaybackService.Dependencies, context: Context, car: CarWithController): Job =
    app.playbackScope().launch {
        followEqualizer(app.equalizerRepository(), app.equalizerBands(), equalizer, this)
        val inCar = context.carConnected(app.ioDispatcher())
        followCarLoudness(app.carLoudnessSettings(), inCar, loudness, this)
        // The Like gesture reads the same answer, so it stops when the car is unplugged.
        inCar.collect { car.projecting = it }
    }
