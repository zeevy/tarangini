/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.local

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchTextTest {
    @Test
    fun `a name with initials gets the joined initials and the short form after it`() {
        assertEquals("S.P. Balasubrahmanyam SP SPB", SearchText.indexed("S.P. Balasubrahmanyam"))
        assertEquals("K. J. Yesudas KJ KJY", SearchText.indexed("K. J. Yesudas"))
        assertEquals("A.R. Rahman AR ARR", SearchText.indexed("A.R. Rahman"))
    }

    @Test
    fun `one initial gives the short form only`() {
        assertEquals("S. Janaki SJ", SearchText.indexed("S. Janaki"))
    }

    @Test
    fun `a name with no initial is kept as it is`() {
        assertEquals("Lata Mangeshkar", SearchText.indexed("Lata Mangeshkar"))
        assertEquals("Raga", SearchText.indexed("Raga"))
        assertEquals("", SearchText.indexed(""))
        assertEquals(
            "\u0C24\u0C4D\u0C2F\u0C3E\u0C17\u0C30\u0C3E\u0C1C\u0C41",
            SearchText.indexed("\u0C24\u0C4D\u0C2F\u0C3E\u0C17\u0C30\u0C3E\u0C1C\u0C41"),
        )
    }

    @Test
    fun `a letter that starts a longer word is not an initial`() {
        assertEquals("Ek Pyar", SearchText.indexed("Ek Pyar"))
    }

    @Test
    fun `a long name has a short form of at most six words`() {
        assertEquals("A b c d e f g h Abcdefgh Abcdef", SearchText.indexed("A b c d e f g h"))
    }

    @Test
    fun `two ways to write the same letter become one`() {
        // The Hindi letter za in one piece, and ja with a dot.
        assertEquals("\u091C\u093C", SearchText.normalize("\u095B"))
        // Wide letters.
        assertEquals("Raga", SearchText.normalize("\uFF32\uFF41\uFF47\uFF41"))
    }
}
