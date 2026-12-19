/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.search

import java.text.Normalizer
import java.util.Locale

/**
 * Where the words of a search text are in a name, so a row can mark them.
 *
 * A word of the text matches a word of the name that starts with it, in any case and with no
 * regard to accents of Latin letters, as the search itself does. Letters of an Indian script are
 * compared as they are written, because there a vowel sign makes another word.
 */
object SearchMatch {
    private const val MAX_WORDS = 8
    private val separators = Regex("""[^\p{L}\p{N}\p{M}]+""")

    /**
     * The character ranges of [name] that match a word of [query], in order, with no overlap.
     * Empty when no word matches. A range is the start of a word of the name, as long as the
     * word of the query.
     */
    fun ranges(name: String, query: String): List<IntRange> {
        val wanted = wordsOf(query)
        if (wanted.isEmpty() || name.isEmpty()) return emptyList()
        val found = mutableListOf<IntRange>()
        var start = -1
        for (index in 0..name.length) {
            val inWord = index < name.length && !separators.matches(name[index].toString())
            if (inWord && start < 0) start = index
            if (!inWord && start >= 0) {
                matchWord(name, start, index, wanted)?.let(found::add)
                start = -1
            }
        }
        return found
    }

    /** The first range of the word [from] until [to] of [name] that starts with one of [wanted]. */
    private fun matchWord(name: String, from: Int, to: Int, wanted: List<String>): IntRange? {
        val word = name.substring(from, to)
        // The longest word of the query that the word starts with, so "bhai" marks all four letters.
        val length = wanted.maxOfOrNull { prefixLength(word, it) } ?: 0
        return if (length > 0) from until from + length else null
    }

    /** How many characters of [word] match [wanted] as a start, or 0 when [word] does not start with it. */
    private fun prefixLength(word: String, wanted: String): Int {
        val kept = StringBuilder()
        for (index in word.indices) {
            kept.append(fold(word[index].toString()))
            if (kept.length >= wanted.length) {
                return if (kept.startsWith(wanted)) index + 1 + marksAfter(word, index + 1) else 0
            }
        }
        return 0
    }

    /** Accent marks that follow a letter belong to it, so a range does not end between them. */
    private fun marksAfter(word: String, from: Int): Int {
        var count = 0
        while (from + count < word.length && word[from + count] in COMBINING_ACCENTS) count++
        return count
    }

    private fun wordsOf(query: String): List<String> = Normalizer.normalize(query, Normalizer.Form.NFKC)
        .split(separators)
        .filter { piece -> piece.any(Char::isLetterOrDigit) }
        .take(MAX_WORDS)
        .map { fold(it) }

    /** Lower case, and for Latin letters without accents. Other scripts keep every mark. */
    private fun fold(text: String): String {
        val lower = text.lowercase(Locale.ROOT)
        val plain = Normalizer.normalize(lower, Normalizer.Form.NFD)
        return buildString {
            plain.forEach { char -> if (char !in COMBINING_ACCENTS) append(char) }
        }
    }

    private val COMBINING_ACCENTS = '̀'..'ͯ'
}
