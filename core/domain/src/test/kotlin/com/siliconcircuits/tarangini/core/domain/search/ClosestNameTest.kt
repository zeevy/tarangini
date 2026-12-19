/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClosestNameTest {
    private val names = listOf("Bhairavi", "Ilaiyaraaja", "Palms in Moonlight", "Morning Raga", "Thunder Road")

    @Test
    fun `a name heard another way finds the name of the tag`() {
        assertEquals("Bhairavi", ClosestName.pick("Bairavi", names))
        assertEquals("Ilaiyaraaja", ClosestName.pick("ilayaraja", names))
        assertEquals("Palms in Moonlight", ClosestName.pick("palms in moonlite", names))
        assertEquals("Morning Raga", ClosestName.pick("morning ragaa", names))
    }

    @Test
    fun `words with nothing close find nothing`() {
        assertNull(ClosestName.pick("zebra crossing", names))
        assertNull(ClosestName.pick("road", listOf("Rain")))
        assertNull(ClosestName.pick("rain", listOf("Main")))
        assertNull(ClosestName.pick("love", listOf("Live")))
        assertNull(ClosestName.pick("", names))
        assertNull(ClosestName.pick("...", names))
    }

    @Test
    fun `a name heard as two words is found`() {
        val ragas = listOf("Abhogi Kannada", "Abhogi", "Raag Bhopali")

        assertEquals("Abhogi", ClosestName.pick("ab Hogi", ragas))
        assertEquals("Abhogi", ClosestName.pick("a Bogi", ragas))
    }

    @Test
    fun `the shorter name wins when both fit as well`() {
        assertEquals("Bhairavi", ClosestName.pick("bairavi", listOf("Bhairavi Raga Long", "Bhairavi")))
    }

    @Test
    fun `the same spoken key for the usual spellings`() {
        assertEquals(ClosestName.spokenKey("Bhairavi"), ClosestName.spokenKey("bairavi"))
        assertEquals(ClosestName.spokenKey("Shreya"), ClosestName.spokenKey("sreya"))
        assertEquals(ClosestName.spokenKey("Deewana"), ClosestName.spokenKey("divana"))
        assertEquals("తరంగిణి", ClosestName.spokenKey("తరంగిణి"))
    }

    @Test
    fun `a name scores nothing when no word is near`() {
        assertEquals(0.0, ClosestName.score(listOf("in", "on"), listOf("an", "un")), 0.0)
    }
}
