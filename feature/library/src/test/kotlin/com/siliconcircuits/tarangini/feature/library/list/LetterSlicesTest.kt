/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library.list

import com.siliconcircuits.tarangini.core.domain.model.LetterCount
import com.siliconcircuits.tarangini.core.domain.model.LetterIndex
import com.siliconcircuits.tarangini.core.domain.model.toLetterIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LetterSlicesTest {
    private val letters = listOf(LetterCount("a", 3), LetterCount("b", 2), LetterCount("c", 4)).toLetterIndex()

    @Test
    fun `the rows are cut where each letter starts`() {
        val slices = letterSlices(size = 9, letters = letters)

        assertEquals(listOf("A", "B", "C"), slices.map { it.span?.label })
        assertEquals(listOf(0 to 3, 3 to 5, 5 to 9), slices.map { it.from to it.to })
    }

    @Test
    fun `a letter whose rows are not read yet has no slice`() {
        val slices = letterSlices(size = 4, letters = letters)

        assertEquals(listOf("A", "B"), slices.map { it.span?.label })
        assertEquals(3 to 4, slices.last().from to slices.last().to)
    }

    @Test
    fun `rows past the letters stay in the list under no heading`() {
        val slices = letterSlices(size = 12, letters = letters)

        assertNull(slices.last().span)
        assertEquals(9 to 12, slices.last().from to slices.last().to)
    }

    @Test
    fun `a list with no letters is one slice with no heading`() {
        assertNull(letterSlices(size = 4, letters = LetterIndex.None).single().span)
    }
}
