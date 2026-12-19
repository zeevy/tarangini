/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.model

/**
 * The rows of a list by name that start with one letter.
 *
 * @property label the letter in upper case, or [LetterIndex.OTHER] for names before the first letter
 * @property offset the place of its first row in the whole list
 * @property count how many rows it has
 */
data class LetterSpan(val label: String, val offset: Int, val count: Int)

/**
 * Where each first letter starts in a long list by name. A screen shows a heading at each start and
 * a rail of the letters, and a tap on a letter reads the list from that place, so no page before it
 * is read.
 */
class LetterIndex(val spans: List<LetterSpan>) {
    /** How many rows the list has. */
    val total: Int = spans.sumOf { it.count }

    /** True when there are no letters, as for a list that is not sorted by name. */
    val isEmpty: Boolean get() = spans.isEmpty()

    /**
     * The place where the rows of [label] start, or null for a letter the list does not have. A label
     * can come twice (see [toLetterIndex]); the first place is given.
     */
    fun offsetOf(label: String): Int? = spans.firstOrNull { it.label == label }?.offset

    companion object {
        /** The label of the names that sort before the first letter: digits, signs and empty names. */
        const val OTHER = "#"

        /** No letters. */
        val None = LetterIndex(emptyList())
    }
}

/**
 * Turns the counts of the first letters, in list order, into a [LetterIndex]. The names before the
 * first letter (digits, signs, an empty name) share one span [LetterIndex.OTHER], so the rail does
 * not start with a letter for every digit and sign. Letters that stand for one name in two cases
 * are joined by the lower case form the data gives. A sign or digit that sorts after the letters
 * also gets [LetterIndex.OTHER]. A label can still come twice, as for "ı" that sorts after "z" and
 * is "I" in upper case, so a screen keys a heading by its offset, never by its label.
 */
fun List<LetterCount>.toLetterIndex(): LetterIndex {
    val firstLetter = indexOfFirst { it.isLetter() }.let { if (it < 0) size else it }
    val before = take(firstLetter).sumOf { it.count }
    val spans = mutableListOf<LetterSpan>()
    if (before > 0) spans += LetterSpan(LetterIndex.OTHER, offset = 0, count = before)
    var offset = before
    for (letter in drop(firstLetter)) {
        val label = if (letter.isLetter()) letter.letter.uppercase() else LetterIndex.OTHER
        val last = spans.lastOrNull()
        if (last != null && last.label == label) {
            spans[spans.lastIndex] = last.copy(count = last.count + letter.count)
        } else {
            spans += LetterSpan(label, offset, letter.count)
        }
        offset += letter.count
    }
    return LetterIndex(spans)
}

private fun LetterCount.isLetter(): Boolean = letter.isNotEmpty() && Character.isLetter(letter.codePointAt(0))
