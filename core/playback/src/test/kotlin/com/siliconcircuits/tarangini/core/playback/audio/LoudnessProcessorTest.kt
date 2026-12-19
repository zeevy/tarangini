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
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LoudnessProcessorTest {
    private val processor = processor(C.ENCODING_PCM_16BIT)

    private fun processor(encoding: Int) = LoudnessProcessor().apply {
        configure(AudioFormat(RATE, 2, encoding))
        flush(StreamMetadata.DEFAULT)
    }

    private fun turnedTo(loudness: CarLoudness) {
        // Each step starts as a new player does, with nothing played yet.
        processor.reset()
        processor.configure(AudioFormat(RATE, 2, C.ENCODING_PCM_16BIT))
        processor.setGainDb(loudness.gainDb)
        // The gain is set before the first sound, so it is there from the first sample.
        processor.flush(StreamMetadata.DEFAULT)
    }

    @Test
    fun `at Normal every sample stays as it was, also one at full scale`() {
        val input = shortArrayOf(Short.MIN_VALUE, Short.MAX_VALUE, -1, 1, 0, 12_345)

        assertArrayEquals(input, run(input))
    }

    @Test
    fun `each step adds its gain to a quiet sound`() {
        for (loudness in CarLoudness.entries) {
            turnedTo(loudness)
            val input = tone(440.0, 0.1, seconds = 0.1)
            val factor = 10.0.pow(loudness.gainDb / 20.0)

            val out = run(input)

            out.forEachIndexed { index, sample ->
                assertEquals("$loudness at $index", input[index] * factor, sample.toDouble(), 1.0)
            }
        }
    }

    @Test
    fun `the steps are 0, 4 and 8 dB`() {
        assertEquals(listOf(0f, 4f, 8f), CarLoudness.entries.map { it.gainDb })
    }

    @Test
    fun `a sound at full level stays inside full scale and is not cut flat`() {
        turnedTo(CarLoudness.LOUDEST)

        val out = run(tone(100.0, 1.0, seconds = 1.0))

        val settled = out.drop(out.size / 2)
        assertTrue(settled.maxOf { abs(it.toInt()) } <= Short.MAX_VALUE)
        assertTrue(settled.maxOf { abs(it.toInt()) } > Short.MAX_VALUE * 0.9)
        // A cut off wave stays at the top for a long part of each wave. A turned down wave only touches it.
        val atTheTop = settled.count { abs(it.toInt()) > Short.MAX_VALUE * 0.99 }
        assertTrue("$atTheTop of ${settled.size}", atTheTop < settled.size / 5)
    }

    @Test
    fun `the loudest sample that fits no more reaches full scale and no further`() {
        turnedTo(CarLoudness.LOUDEST)

        val out = run(shortArrayOf(Short.MIN_VALUE, Short.MAX_VALUE))

        assertEquals(-Short.MAX_VALUE.toInt(), out[0].toInt())
        assertTrue(out[1] > 0)
    }

    @Test
    fun `after a loud part a quiet sound gets the full gain again`() {
        turnedTo(CarLoudness.LOUDER)
        run(tone(440.0, 1.0, seconds = 0.2))
        val quiet = tone(440.0, 0.1, seconds = 2.0)

        val out = run(quiet)

        val factor = 10.0.pow(4.0 / 20.0)
        for (index in out.size - 1_000 until out.size) assertEquals(quiet[index] * factor, out[index].toDouble(), 1.5)
    }

    @Test
    fun `a new song in the middle of a loud part does not jump back to the full gain`() {
        turnedTo(CarLoudness.LOUDEST)
        run(tone(hz = 440.0, level = 0.9, seconds = 0.2))

        // The sink empties the processors at each new song, also when the sound goes on without a gap.
        processor.flush(StreamMetadata.DEFAULT)
        val quiet = tone(hz = 440.0, level = 0.05, seconds = 0.01)
        val out = run(quiet)

        val loudest = quiet.indices.maxBy { abs(quiet[it].toInt()) }
        assertTrue(abs(out[loudest].toDouble() / quiet[loudest]) < 1.5)
    }

    @Test
    fun `both channels are turned down by the same amount, so the stereo picture stays`() {
        turnedTo(CarLoudness.LOUDEST)

        val out = run(shortArrayOf(Short.MAX_VALUE, 1_000))

        val turnedDown = out[0] / Short.MAX_VALUE.toDouble()
        assertEquals(1_000 * turnedDown, out[1].toDouble(), 1.0)
    }

    @Test
    fun `a change while a tone plays makes no click, on and off`() {
        val part = tone(1_000.0, 0.3, seconds = 0.2)

        val off = run(part)
        processor.setGainDb(CarLoudness.LOUDEST.gainDb)
        val on = run(part)
        processor.setGainDb(CarLoudness.NORMAL.gainDb)
        val offAgain = run(part)
        val joined = off + on + offAgain

        assertEquals(part.size * 3, joined.size)
        val largestToneStep = 0.3 * 10.0.pow(8.0 / 20.0) * Short.MAX_VALUE * 2 * PI * 1_000.0 / RATE
        val steps = (2 until joined.size step 2).map { abs(joined[it] - joined[it - 2]) }
        assertTrue("largest step ${steps.max()}", steps.max() < largestToneStep * 1.2)
        // The new level is there, and at Normal again the samples are as they were.
        assertEquals(part.last() * 10.0.pow(8.0 / 20.0), on.last().toDouble(), 1.0)
        assertArrayEquals(part.copyOfRange(part.size / 2, part.size), offAgain.copyOfRange(part.size / 2, part.size))
    }

    @Test
    fun `it stays in the audio chain at Normal, so a change needs no restart of the song`() {
        assertTrue(processor.isActive)
    }

    @Test
    fun `float samples get the gain and stay inside full scale`() {
        val floats = processor(C.ENCODING_PCM_FLOAT)
        floats.setGainDb(CarLoudness.LOUDER.gainDb)
        floats.flush(StreamMetadata.DEFAULT)

        val out = run(floats, floatArrayOf(0.1f, -0.1f, 1f, -1f, 1.5f, Float.NaN, 0.1f, 0.1f))

        assertEquals(0.1f * 1.5849f, out[0], 0.0001f)
        assertEquals(-0.1f * 1.5849f, out[1], 0.0001f)
        assertTrue(out.all { it.isFinite() && abs(it) <= 1f })
    }

    @Test
    fun `at Normal float samples stay as they are`() {
        val input = floatArrayOf(0.5f, -1f, 1.2f, 0f)

        assertArrayEquals(input, run(processor(C.ENCODING_PCM_FLOAT), input), 0f)
    }

    @Test
    fun `another format is left alone, not an error`() {
        val other = LoudnessProcessor()

        assertEquals(AudioFormat.NOT_SET, other.configure(AudioFormat(RATE, 2, C.ENCODING_PCM_24BIT)))
        assertFalse(other.isActive)
    }

    /** Stereo 16 bit samples of a sine at [hz], both channels the same. */
    private fun tone(hz: Double, level: Double, seconds: Double): ShortArray {
        val frames = (RATE * seconds).toInt()
        return ShortArray(frames * 2) { index ->
            (sin(2 * PI * hz * (index / 2) / RATE) * level * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun run(samples: ShortArray): ShortArray = processor.run(samples)

    private fun run(floats: LoudnessProcessor, samples: FloatArray): FloatArray {
        val input = ByteBuffer.allocateDirect(samples.size * Float.SIZE_BYTES).order(ByteOrder.nativeOrder())
        input.asFloatBuffer().put(samples)
        floats.queueInput(input)
        val output = floats.output.asFloatBuffer()
        return FloatArray(output.remaining()).also(output::get)
    }

    private companion object {
        const val RATE = 44_100
    }
}

/** What the processor gives out for 16 bit [samples]. */
internal fun LoudnessProcessor.run(samples: ShortArray): ShortArray {
    val input = ByteBuffer.allocateDirect(samples.size * Short.SIZE_BYTES).order(ByteOrder.nativeOrder())
    input.asShortBuffer().put(samples)
    queueInput(input)
    val output = output.asShortBuffer()
    return ShortArray(output.remaining()).also(output::get)
}
