/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Test

class RowMarksTest {
    private val style = SpanStyle()

    private fun mark(text: String, vararg ranges: IntRange): AnnotatedString = buildAnnotatedString {
        append(text)
        ranges.forEach { markRange(it, text.length, style) }
    }

    @Test
    fun `a range inside the text is marked`() {
        val marked = mark("Bhairavi", 0..2)

        assertEquals(listOf(0 to 3), marked.spanStyles.map { it.start to it.end })
    }

    @Test
    fun `a range outside the text or an empty range is ignored`() {
        val marked = mark("Yaman", 3..9, -1..2, IntRange.EMPTY)

        assertEquals(emptyList<Pair<Int, Int>>(), marked.spanStyles.map { it.start to it.end })
    }
}
