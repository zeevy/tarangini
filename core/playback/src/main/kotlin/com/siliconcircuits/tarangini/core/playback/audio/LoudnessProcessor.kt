/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.StreamMetadata
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow

/**
 * Makes the sound of the player louder, for the car, with a limiter.
 *
 * The limiter turns the whole sound down for as long as a sample would go past full scale, at once,
 * and then lets it come back slowly. So a loud part is turned down and not cut flat, and a quiet part
 * gets the full gain. Both channels are turned down together.
 *
 * The processor stays in the chain also with no gain, and then hands on the bytes as they are. So the
 * gain can go on and off while a song plays: it glides to the new value in 20 ms, with no click and no
 * new start. The number of samples never changes.
 */
// A processor of the audio sink is API of Media3 that may still change.
@OptIn(UnstableApi::class)
internal class LoudnessProcessor : BaseAudioProcessor() {
    @Volatile
    private var wanted = 1.0
    private var target = 1.0
    private var gain = 1.0
    private var step = 0.0
    private var stepsLeft = 0

    /** How far the limiter turns the sound down now; 1 is not at all. */
    private var held = 1.0
    private var release = 0.0
    private var frame = DoubleArray(0)

    /** The rate the state below belongs to, or 0 while no sound has passed. */
    private var runningAt = 0

    /** Asks for [gainDb] more. Safe from any thread; it is heard from the next buffer. */
    fun setGainDb(gainDb: Float) {
        wanted = 10.0.pow(gainDb / DB_PER_TENFOLD)
    }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        // The sink hands 16 bit or float samples to the processors. Any other format plays as it is.
        val isKnown =
            inputAudioFormat.encoding == C.ENCODING_PCM_16BIT || inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        return if (isKnown) inputAudioFormat else AudioFormat.NOT_SET
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) return
        follow()
        runningAt = inputAudioFormat.sampleRate
        val output = replaceOutputBuffer(inputBuffer.remaining())
        if (stepsLeft == 0 && gain == 1.0 && held == 1.0) {
            output.put(inputBuffer)
        } else {
            amplify(inputBuffer, output)
        }
        output.flip()
    }

    /** Starts the glide to a new gain, from where the gain is now. */
    private fun follow() {
        val asked = wanted
        if (asked == target) return
        target = asked
        stepsLeft = max(1, inputAudioFormat.sampleRate / GLIDES_PER_SECOND)
        step = (target - gain) / stepsLeft
    }

    private fun amplify(input: ByteBuffer, output: ByteBuffer) {
        val isFloat = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        val frameBytes = inputAudioFormat.bytesPerFrame
        while (input.remaining() >= frameBytes) {
            var peak = 0.0
            for (channel in frame.indices) {
                val read = if (isFloat) input.getFloat().toDouble() else input.getShort() / SHORT_SCALE
                // A sample that is no number would make the limiter useless.
                frame[channel] = if (read.isFinite()) read else 0.0
                peak = max(peak, abs(frame[channel]))
            }
            val level = levelFor(peak)
            for (sample in frame) {
                val value = (sample * level).coerceIn(-CEILING, CEILING)
                if (isFloat) {
                    output.putFloat(
                        value.toFloat(),
                    )
                } else {
                    output.putShort((value * SHORT_SCALE).toInt().toShort())
                }
            }
        }
        // A part of a frame cannot be played; it is dropped as the sink would drop it.
        input.position(input.limit())
    }

    /** What the next frame, with its largest sample at [peak], is multiplied by. */
    private fun levelFor(peak: Double): Double {
        if (stepsLeft > 0) gain = if (--stepsLeft == 0) target else gain + step
        held += (1.0 - held) * release
        if (held > RELEASED) held = 1.0
        if (peak * gain * held > CEILING) held = CEILING / (peak * gain)
        return gain * held
    }

    override fun onFlush(streamMetadata: StreamMetadata) {
        // The sink flushes also at a new song, while the sound goes on. Then the gain and the limiter stay as
        // they are, or the level would jump. Before the first sound there is nothing to glide from.
        val goesOn = runningAt == inputAudioFormat.sampleRate && frame.size == inputAudioFormat.channelCount
        if (!goesOn) {
            target = wanted
            gain = target
            stepsLeft = 0
            held = 1.0
        }
        frame = DoubleArray(max(0, inputAudioFormat.channelCount))
        release = 1.0 - exp(-1.0 / (inputAudioFormat.sampleRate * RELEASE_SECONDS))
    }

    override fun onReset() {
        // The wanted gain stays: it changes only with the setting or the car.
        runningAt = 0
        onFlush(StreamMetadata.DEFAULT)
    }

    private companion object {
        /** A glide of 20 ms. */
        const val GLIDES_PER_SECOND = 50

        /** The limiter lets the sound come back in about this time. A shorter time would bend low notes. */
        const val RELEASE_SECONDS = 0.2
        const val RELEASED = 0.999_99
        const val DB_PER_TENFOLD = 20.0

        /** 16 bit samples to -1 to 1 and back. */
        const val SHORT_SCALE = 32_768.0

        /** The largest sample a 16 bit output holds. */
        const val CEILING = 32_767.0 / SHORT_SCALE
    }
}
