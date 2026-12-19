/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchMatchTest {
    @Test
    fun `the start of a word is marked, in any case`() {
        assertEquals(listOf(0..3), SearchMatch.ranges("Bhairavi", "bhai"))
        assertEquals(listOf(5..8), SearchMatch.ranges("Ahir Bhairav", "BHAI"))
        assertEquals(listOf(0..3), SearchMatch.ranges("Bhairavi Thumri", "bhai"))
    }

    @Test
    fun `each word of the text marks its own word, in any order`() {
        assertEquals(listOf(0..3, 5..7, 15..17), SearchMatch.ranges("Pyar Hua Ikrar Hua", "pyar hua"))
        assertEquals(listOf(0..3, 5..8), SearchMatch.ranges("Lata Mangeshkar", "mang lata"))
    }

    @Test
    fun `a word inside a name is marked and a middle of a word is not`() {
        assertEquals(listOf(5..9), SearchMatch.ranges("Lata Mangeshkar", "mange"))
        assertTrue(SearchMatch.ranges("Raga", "aga").isEmpty())
    }

    @Test
    fun `accents of Latin letters do not matter, in the text or in the name`() {
        assertEquals(listOf(0..3), SearchMatch.ranges("Caf\u00E9 Noir", "cafe"))
        assertEquals(listOf(0..3), SearchMatch.ranges("Cafe Noir", "caf\u00E9"))
        // A letter and its accent as two characters is one letter, so the range holds both.
        assertEquals(listOf(0..4), SearchMatch.ranges("Cafe\u0301 Noir", "cafe"))
    }

    @Test
    fun `signs in the text and the name do not count`() {
        assertEquals(listOf(0..2, 4..4), SearchMatch.ranges("Dil-e-Nadan", "dil-e"))
        assertEquals(listOf(0..2), SearchMatch.ranges("Dil-e-Nadan", "dil!!"))
    }

    @Test
    fun `a name in an Indian script is marked by whole letters with their vowel signs`() {
        val name = "\u0C2E\u0C39\u0C3E\u0C28\u0C41\u0C2D\u0C3E\u0C35\u0C41\u0C32\u0C41"
        assertEquals(listOf(name.indices), SearchMatch.ranges(name, name))
        assertEquals(listOf(0..2), SearchMatch.ranges(name, "\u0C2E\u0C39\u0C3E"))
        // The same consonant with another vowel sign is another word.
        assertTrue(SearchMatch.ranges("\u0C17\u0C4B\u0C35\u0C3F\u0C02\u0C26\u0C3E", "\u0C17\u0C3E").isEmpty())
    }

    @Test
    fun `an empty text or a text of signs marks nothing`() {
        assertTrue(SearchMatch.ranges("Raga", "").isEmpty())
        assertTrue(SearchMatch.ranges("Raga", " !! ").isEmpty())
        assertTrue(SearchMatch.ranges("", "raga").isEmpty())
    }
}
