/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library.list

import com.siliconcircuits.tarangini.core.domain.model.LetterIndex
import com.siliconcircuits.tarangini.core.domain.model.LetterSpan

/**
 * The rows of a list that sit under one letter heading.
 *
 * @property span the letter, or null for rows that no letter of the index holds; they have no heading
 * @property from the first row, as a place in the rows read
 * @property to the place after the last row
 */
internal class LetterSlice(val span: LetterSpan?, val from: Int, val to: Int)

/**
 * Cuts the [size] rows read from the top of a list at the starts of the letters in [letters]. With no
 * letters the rows are one slice with no heading.
 */
internal fun letterSlices(size: Int, letters: LetterIndex): List<LetterSlice> {
    if (size == 0) return emptyList()
    val slices = letters.spans.mapNotNull { span ->
        val to = minOf(span.offset + span.count, size)
        if (span.offset < to) LetterSlice(span, span.offset, to) else null
    }
    val covered = slices.lastOrNull()?.to ?: 0
    // Rows the index does not know, as when the list grew since the letters were read, stay in the list.
    return if (covered < size) slices + LetterSlice(null, covered, size) else slices
}
