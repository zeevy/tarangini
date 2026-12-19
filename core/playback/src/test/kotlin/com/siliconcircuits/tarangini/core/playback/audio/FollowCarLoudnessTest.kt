/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.StreamMetadata
import com.siliconcircuits.tarangini.core.domain.audio.CarLoudness
import com.siliconcircuits.tarangini.core.testing.settings.FakeCarLoudnessSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class FollowCarLoudnessTest {
    private val settings = FakeCarLoudnessSettings()
    private val inCar = MutableStateFlow(false)
    private val processor = LoudnessProcessor().apply {
        configure(AudioFormat(RATE, 1, C.ENCODING_PCM_16BIT))
        flush(StreamMetadata.DEFAULT)
    }

    /** What a sample of 1000 comes out as, once a change has had its time. */
    private fun TestScope.heard(): Int {
        runCurrent()
        return processor.run(ShortArray(RATE / 10) { SAMPLE }).last().toInt()
    }

    private fun TestScope.follow() = followCarLoudness(settings, inCar, processor, backgroundScope)

    @Test
    fun `outside the car the sound stays as it is, also with Loudest picked`() = runTest {
        follow()
        settings.setCarLoudness(CarLoudness.LOUDEST)

        assertEquals(1_000, heard())
    }

    @Test
    fun `the car turns the picked gain on and off while the song plays`() = runTest {
        settings.setCarLoudness(CarLoudness.LOUDEST)
        follow()
        assertEquals(1_000, heard())

        inCar.value = true
        assertEquals(2_511, heard())

        inCar.value = false
        assertEquals(1_000, heard())
    }

    @Test
    fun `a new pick while the car is connected is heard at once`() = runTest {
        inCar.value = true
        follow()
        assertEquals(1_000, heard())

        settings.setCarLoudness(CarLoudness.LOUDER)
        assertEquals(1_584, heard())

        settings.setCarLoudness(CarLoudness.NORMAL)
        assertEquals(1_000, heard())
    }

    private companion object {
        const val RATE = 44_100
        const val SAMPLE: Short = 1_000
    }
}
