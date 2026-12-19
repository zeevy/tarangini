/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.session

import org.junit.Assert.assertEquals
import org.junit.Test

class LikeGestureTest {
    private val liked = mutableListOf<String>()
    private var nowMs = 0L
    private var inCar = true
    private val gesture = LikeGesture(inCar = { inCar }, like = { liked += it }, now = { nowMs })

    private fun pass(ms: Long) {
        nowMs += ms
    }

    @Test
    fun `rewind, quiet and sound back within ten seconds adds the song`() {
        gesture.rewound("song.1", isQuiet = false)
        pass(2_000)
        gesture.quiet(true)
        pass(2_000)
        gesture.quiet(false)

        assertEquals(listOf("song.1"), liked)
    }

    @Test
    fun `the gesture adds only once, a second quiet without a new rewind does nothing`() {
        gesture.rewound("song.1", isQuiet = false)
        gesture.quiet(true)
        gesture.quiet(false)
        gesture.quiet(true)
        gesture.quiet(false)

        assertEquals(listOf("song.1"), liked)
    }

    @Test
    fun `sound that comes back after ten seconds adds nothing`() {
        gesture.rewound("song.1", isQuiet = false)
        pass(3_000)
        gesture.quiet(true)
        pass(7_001)
        gesture.quiet(false)

        assertEquals(emptyList<String>(), liked)
    }

    @Test
    fun `quiet after ten seconds adds nothing`() {
        gesture.rewound("song.1", isQuiet = false)
        pass(10_001)
        gesture.quiet(true)
        gesture.quiet(false)

        assertEquals(emptyList<String>(), liked)
    }

    @Test
    fun `a rewind while quiet and then sound back adds nothing`() {
        gesture.rewound("song.1", isQuiet = true)
        gesture.quiet(false)

        assertEquals(emptyList<String>(), liked)
    }

    @Test
    fun `a quiet and sound back with no rewind adds nothing`() {
        gesture.quiet(true)
        gesture.quiet(false)

        assertEquals(emptyList<String>(), liked)
    }

    @Test
    fun `a song change in the middle ends the gesture`() {
        gesture.rewound("song.1", isQuiet = false)
        gesture.quiet(true)
        gesture.songChanged()
        gesture.quiet(false)

        assertEquals(emptyList<String>(), liked)
    }

    @Test
    fun `without the car nothing is added`() {
        inCar = false
        gesture.rewound("song.1", isQuiet = false)
        gesture.quiet(true)
        gesture.quiet(false)

        assertEquals(emptyList<String>(), liked)
    }

    @Test
    fun `a car that leaves before the sound comes back adds nothing`() {
        gesture.rewound("song.1", isQuiet = false)
        gesture.quiet(true)
        inCar = false
        gesture.quiet(false)

        assertEquals(emptyList<String>(), liked)
    }

    @Test
    fun `a second rewind starts the ten seconds again`() {
        gesture.rewound("song.1", isQuiet = false)
        pass(9_000)
        gesture.rewound("song.1", isQuiet = false)
        pass(5_000)
        gesture.quiet(true)
        gesture.quiet(false)

        assertEquals(listOf("song.1"), liked)
    }
}
