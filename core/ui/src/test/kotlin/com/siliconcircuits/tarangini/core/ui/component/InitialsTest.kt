/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import org.junit.Assert.assertEquals
import org.junit.Test

class InitialsTest {
    @Test
    fun `the first letters of the first two words`() {
        assertEquals("MR", initialsOf("Morning Ragas"))
        assertEquals("HC", initialsOf("Hariprasad Chaurasia Flute"))
    }

    @Test
    fun `signs before a letter are skipped`() {
        assertEquals("B", initialsOf("'Baava'Boys"))
        assertEquals("IA", initialsOf("*ing : Arya"))
    }

    @Test
    fun `a name of signs only shows its first sign`() {
        assertEquals("+", initialsOf("+"))
        assertEquals("", initialsOf("  "))
    }
}
