/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.player

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ListenedTimeTest {
    private val written = mutableListOf<Triple<String?, Long, Long>>()
    private var car = false

    private fun TestScope.time(length: Long? = null) =
        ListenedTime(backgroundScope, { length }, { car }) { id, ms, carMs -> written += Triple(id, ms, carMs) }

    // Time moves, and the steps that fall exactly on the end are run too.
    private fun TestScope.hear(ms: Long) {
        advanceTimeBy(ms)
        runCurrent()
    }

    private fun TestScope.total() = written.sumOf { it.second }

    @Test
    fun `time while the sound plays is written when it stops`() = runTest {
        val time = time()
        time.itemStarted("a")
        time.playing(true)

        hear(12_500)
        time.playing(false)
        runCurrent()

        assertEquals(listOf(Triple<String?, Long, Long>("a", 12_000, 0)), written)
    }

    @Test
    fun `time in a pause adds nothing`() = runTest {
        val time = time()
        time.itemStarted("a")
        time.playing(true)
        hear(3_000)
        time.playing(false)
        hear(60_000)
        runCurrent()

        assertEquals(3_000L, total())
    }

    @Test
    fun `one play adds at most the length of the song`() = runTest {
        val time = time(length = 10_000)
        time.itemStarted("a")
        time.playing(true)

        hear(45_000)
        time.playing(false)
        runCurrent()

        assertEquals(10_000L, total())
    }

    @Test
    fun `the same song again is a new play with its own cap`() = runTest {
        val time = time(length = 10_000)
        time.itemStarted("a")
        time.playing(true)
        hear(20_000)

        time.itemStarted("a")
        hear(20_000)
        time.playing(false)
        runCurrent()

        assertEquals(20_000L, total())
    }

    @Test
    fun `a change of song hands on the time to the old song`() = runTest {
        val time = time()
        time.itemStarted("a")
        time.playing(true)
        hear(5_000)

        time.itemStarted("b")
        hear(2_000)
        time.playing(false)
        runCurrent()

        assertEquals(listOf("a" to 5_000L, "b" to 2_000L), written.map { it.first to it.second })
    }

    @Test
    fun `time heard while Android Auto is connected is marked as car time`() = runTest {
        val time = time()
        time.itemStarted("a")
        time.playing(true)
        hear(4_000)
        car = true
        hear(3_000)
        time.playing(false)
        runCurrent()

        assertEquals(7_000L, total())
        assertEquals(3_000L, written.sumOf { it.third })
    }

    @Test
    fun `long listening is written in pieces`() = runTest {
        val time = time()
        time.itemStarted("a")
        time.playing(true)

        hear(95_000)
        runCurrent()

        assertEquals(90_000L, total())
    }
}
