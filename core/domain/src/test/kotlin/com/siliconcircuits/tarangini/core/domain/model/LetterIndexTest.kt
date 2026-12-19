/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LetterIndexTest {
    @Test
    fun `each letter starts where the letters before it end`() {
        val index = listOf(LetterCount("a", 3), LetterCount("b", 1), LetterCount("e", 2)).toLetterIndex()

        assertEquals(listOf("A", "B", "E"), index.spans.map { it.label })
        assertEquals(listOf(0, 3, 4), index.spans.map { it.offset })
        assertEquals(6, index.total)
        assertEquals(4, index.offsetOf("E"))
        assertNull(index.offsetOf("Z"))
    }

    @Test
    fun `digits and signs share one span before the first letter`() {
        val index = listOf(
            LetterCount("", 1),
            LetterCount("1", 2),
            LetterCount("(", 1),
            LetterCount("a", 5),
        ).toLetterIndex()

        assertEquals(listOf(LetterIndex.OTHER, "A"), index.spans.map { it.label })
        assertEquals(4, index.spans.first().count)
        assertEquals(4, index.offsetOf("A"))
    }

    @Test
    fun `a letter of an Indian script is a letter of its own after the Latin ones`() {
        val index = listOf(LetterCount("z", 1), LetterCount("త", 2)).toLetterIndex()

        assertEquals(listOf("Z", "త"), index.spans.map { it.label })
        assertEquals(1, index.offsetOf("త"))
    }

    @Test
    fun `a sign after the letters gets the other label`() {
        val index = listOf(LetterCount("a", 2), LetterCount("~", 1)).toLetterIndex()

        assertEquals(listOf("A", LetterIndex.OTHER), index.spans.map { it.label })
        assertEquals(listOf(0, 2), index.spans.map { it.offset })
    }

    @Test
    fun `a letter that sorts after z and has the label of an earlier one keeps its own place`() {
        // "ı" sorts after "z" in binary order and is "I" in upper case.
        val index = listOf(LetterCount("i", 2), LetterCount("z", 1), LetterCount("ı", 1)).toLetterIndex()

        assertEquals(listOf("I", "Z", "I"), index.spans.map { it.label })
        assertEquals(listOf(0, 2, 3), index.spans.map { it.offset })
        assertEquals(0, index.offsetOf("I"))
    }

    @Test
    fun `no letters make an empty index`() {
        assertTrue(emptyList<LetterCount>().toLetterIndex().isEmpty)
        assertTrue(LetterIndex.None.isEmpty)
    }
}
