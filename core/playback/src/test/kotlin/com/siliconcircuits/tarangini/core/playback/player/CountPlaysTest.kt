/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.player

import com.siliconcircuits.tarangini.core.domain.playback.PlayCountTime
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CountPlaysTest {
    private val counted = mutableListOf<String>()

    private var time = PlayCountTime.SECONDS_10

    // How far the clock is ahead of the timer, as when the steps of the count run late.
    private var late = 0L

    private fun TestScope.counter(length: () -> Long? = { null }, speed: () -> Float = { 1f }) =
        CountPlays(backgroundScope, length, { time }, speed, { testScheduler.currentTime + late }) { counted += it }

    private fun TestScope.hear(ms: Long) {
        advanceTimeBy(ms)
        runCurrent()
    }

    @Test
    fun `a song counts once it was heard for ten seconds, and only once`() = runTest {
        val counter = counter()
        counter.itemStarted("one")
        counter.playing(true)

        hear(9_000)
        val early = counted.toList()
        hear(60_000)

        assertEquals(emptyList<String>(), early)
        assertEquals(listOf("one"), counted)
    }

    @Test
    fun `a song counts once the picked time of it was heard`() = runTest {
        time = PlayCountTime.SECONDS_30
        val counter = counter(length = { 200_000L })
        counter.itemStarted("one")
        counter.playing(true)

        hear(29_000)
        val early = counted.toList()
        hear(2_000)

        assertEquals(emptyList<String>(), early)
        assertEquals(listOf("one"), counted)
    }

    @Test
    fun `a jump forward adds no time, only sound heard counts`() = runTest {
        // The counter never reads the position: a jump to the end of the song changes nothing here.
        time = PlayCountTime.SECONDS_30
        val counter = counter(length = { 200_000L })
        counter.itemStarted("one")
        counter.playing(true)
        hear(10_000)
        counter.playing(false)
        counter.playing(true)
        hear(10_000)

        assertEquals(emptyList<String>(), counted)
        hear(10_000)
        assertEquals(listOf("one"), counted)
    }

    @Test
    fun `a length told after the start is used`() = runTest {
        time = PlayCountTime.FULL
        var length: Long? = null
        val counter = counter(length = { length })
        counter.itemStarted("one")
        counter.playing(true)
        hear(5_000)
        length = 20_000
        hear(12_000)
        val early = counted.toList()
        hear(2_000)

        assertEquals(emptyList<String>(), early)
        assertEquals(listOf("one"), counted)
    }

    @Test
    fun `a song skipped in its first seconds does not count`() = runTest {
        val counter = counter()
        counter.itemStarted("one")
        counter.playing(true)
        hear(5_000)

        counter.itemStarted("two")
        hear(6_000)

        assertEquals(emptyList<String>(), counted)
        hear(4_000)
        assertEquals(listOf("two"), counted)
    }

    @Test
    fun `time in pause does not count, and what was heard before the pause does`() = runTest {
        val counter = counter()
        counter.itemStarted("one")
        counter.playing(true)
        hear(6_000)

        counter.playing(false)
        hear(60_000)
        val paused = counted.toList()
        counter.playing(true)
        hear(4_000)

        assertEquals(emptyList<String>(), paused)
        assertEquals(listOf("one"), counted)
    }

    @Test
    fun `a song that starts again counts again, and nothing counts while nothing is loaded`() = runTest {
        val counter = counter()
        counter.itemStarted("one")
        counter.playing(true)
        hear(10_000)
        counter.itemStarted("one")
        hear(10_000)

        counter.itemStarted(null)
        hear(60_000)

        assertEquals(listOf("one", "one"), counted)
    }

    @Test
    fun `a pause in the moment a song counts does not lose the play`() = runTest {
        lateinit var counter: CountPlays
        counter = CountPlays(backgroundScope, neededTime = { time }, now = { testScheduler.currentTime }) {
            counter.playing(false)
            delay(50)
            counted += it
        }
        counter.itemStarted("one")
        counter.playing(true)

        hear(11_000)

        assertEquals(listOf("one"), counted)
    }

    @Test
    fun `the same song played again from its start counts again`() = runTest {
        val counter = counter()
        counter.itemStarted("one")
        counter.playing(true)
        hear(11_000)

        counter.sought(toMs = 0)
        hear(11_000)

        assertEquals(listOf("one", "one"), counted)
    }

    @Test
    fun `a restart before the song counted needs the full time again and counts once`() = runTest {
        val counter = counter()
        counter.itemStarted("one")
        counter.playing(true)
        hear(5_000)

        counter.sought(toMs = 0)
        hear(6_000)
        val early = counted.toList()
        hear(5_000)

        assertEquals(emptyList<String>(), early)
        assertEquals(listOf("one"), counted)
    }

    @Test
    fun `a seek into the song does not start a new count`() = runTest {
        val counter = counter()
        counter.itemStarted("one")
        counter.playing(true)
        hear(11_000)

        counter.sought(toMs = 30_000)
        hear(60_000)

        assertEquals(listOf("one"), counted)
    }

    @Test
    fun `a song shorter than the picked time counts near its end`() = runTest {
        time = PlayCountTime.SECONDS_60
        val counter = counter(length = { 30_000L })
        counter.itemStarted("one")
        counter.playing(true)

        hear(27_000)
        val early = counted.toList()
        hear(2_000)

        assertEquals(emptyList<String>(), early)
        assertEquals(listOf("one"), counted)
    }

    @Test
    fun `the full song counts just before the song ends, also with a length that is no whole second`() = runTest {
        time = PlayCountTime.FULL
        val counter = counter(length = { 200_400L })
        counter.itemStarted("one")
        counter.playing(true)

        hear(197_000)
        val early = counted.toList()
        hear(3_000)

        assertEquals(emptyList<String>(), early)
        assertEquals(listOf("one"), counted)
    }

    @Test
    fun `at double speed the song is heard in half the time`() = runTest {
        time = PlayCountTime.FULL
        val counter = counter(length = { 100_000L }, speed = { 2f })
        counter.itemStarted("one")
        counter.playing(true)

        hear(50_000)

        assertEquals(listOf("one"), counted)
    }

    @Test
    fun `a time picked while the song plays is used for it`() = runTest {
        time = PlayCountTime.SECONDS_60
        val counter = counter(length = { 200_000L })
        counter.itemStarted("one")
        counter.playing(true)
        hear(8_000)

        time = PlayCountTime.SECONDS_5
        hear(1_000)

        assertEquals(listOf("one"), counted)
    }

    @Test
    fun `a count whose steps run late still counts the full song`() = runTest {
        time = PlayCountTime.FULL
        val counter = counter(length = { 200_000L })
        counter.itemStarted("one")
        counter.playing(true)
        hear(100_000)

        // The timer is 5 seconds behind the clock by now.
        late = 5_000
        hear(93_500)

        assertEquals(listOf("one"), counted)
    }
}
