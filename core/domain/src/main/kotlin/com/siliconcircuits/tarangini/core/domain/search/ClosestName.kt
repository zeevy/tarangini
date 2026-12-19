/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.search

import java.util.Locale

/**
 * Finds the name nearest to a spoken text, for a request the search did not find.
 *
 * The assistant writes a name the way it heard it, and Indian names have many spellings: "Bairavi"
 * for "Bhairavi", "Ilayaraja" for "Ilaiyaraaja". Each word is first turned into a spoken key that
 * drops the usual differences, then the keys are compared by edit distance.
 */
object ClosestName {
    /** The lowest score a name needs. Below it nothing is found, as wrong music is worse than none. */
    const val MIN_SCORE = 0.7

    /** At least one spoken word must be this close to a word of the name. */
    const val NEAR_WORD = 0.75

    /** Taken off the score for each word of the name that was not spoken, so a shorter name wins a tie. */
    private const val EXTRA_WORD = 0.02

    /** A spoken key shorter than this must be the same to count. */
    private const val MIN_FUZZY_LENGTH = 5

    /** Only the first words of a long name are compared, which keeps the work small. */
    private const val MAX_NAME_WORDS = 8

    /**
     * The name of [names] nearest to [text], or null when none is close enough. A tie goes to the
     * name that came first.
     *
     * The assistant often hears one name as two words ("ab hogi" for "Abhogi"), so the spoken words
     * are also tried joined into one.
     */
    fun pick(text: String, names: Iterable<String>): String? {
        val words = text.words()
        if (words.isEmpty()) return null
        val spoken = words.map(::spokenKey)
        val joined = listOf(spokenKey(words.joinToString(""))).takeIf { words.size > 1 }
        var best: String? = null
        var bestScore = MIN_SCORE
        for (name in names) {
            val keys = name.words().take(MAX_NAME_WORDS).map(::spokenKey)
            val score = maxOf(score(spoken, keys), joined?.let { score(it, keys) } ?: 0.0)
            if (score > bestScore || (best == null && score >= bestScore)) {
                best = name
                bestScore = score
            }
        }
        return best
    }

    /**
     * How well the [name] words fit the [spoken] words, from 0 to 1: the average of the best
     * similarity of each spoken word, less a little for each extra word in the name. Zero when no
     * spoken word is near a word of the name.
     */
    internal fun score(spoken: List<String>, name: List<String>): Double {
        val best = spoken.map { word -> name.maxOfOrNull { similarity(word, it) } ?: 0.0 }
        val extra = (name.size - spoken.size).coerceAtLeast(0)
        return if (best.none { it >= NEAR_WORD }) 0.0 else best.average() - extra * EXTRA_WORD
    }

    /**
     * 1 for the same word, 0 for nothing in common: 1 less the edit distance over the longer length.
     * A word shorter than [MIN_FUZZY_LENGTH] counts only when it is the same, as one letter changes
     * a short word into another ("rain" and "main").
     */
    internal fun similarity(a: String, b: String): Double {
        val longer = maxOf(a.length, b.length)
        return when {
            a == b -> 1.0
            minOf(a.length, b.length) < MIN_FUZZY_LENGTH -> 0.0
            else -> 1.0 - distance(a, b).toDouble() / longer
        }
    }

    /**
     * The word as it sounds, so spellings of one spoken name meet: lower case, a long vowel written
     * twice as one, the "h" after a consonant dropped, "w" as "v", "z" as "j", doubled letters as one.
     * A word of another script only goes to lower case.
     */
    internal fun spokenKey(word: String): String {
        var key = word.lowercase(Locale.ROOT)
        for ((from, to) in SOUNDS) key = key.replace(from, to)
        return key.replace(doubled, "$1")
    }

    /** Levenshtein distance: the fewest letters to add, remove or change to make [a] into [b]. */
    private fun distance(a: String, b: String): Int {
        var previous = IntArray(b.length + 1) { it }
        var current = IntArray(b.length + 1)
        for (i in 1..a.length) {
            current[0] = i
            for (j in 1..b.length) {
                val change = if (a[i - 1] == b[j - 1]) 0 else 1
                current[j] = minOf(previous[j] + 1, current[j - 1] + 1, previous[j - 1] + change)
            }
            previous = current.also { current = previous }
        }
        return previous[b.length]
    }

    private val SOUNDS = listOf(
        "ght" to "t", "aa" to "a", "ee" to "i", "oo" to "u",
        "bh" to "b", "dh" to "d", "th" to "t", "kh" to "k", "gh" to "g", "jh" to "j", "ph" to "f",
        "sh" to "s", "ch" to "c",
        "w" to "v", "z" to "j",
    )

    private val doubled = Regex("(\\p{L})\\1+")

    // Marks belong to a word: the vowel signs of Telugu and Hindi are marks, not letters.
    private val notLetterOrDigit = Regex("[^\\p{L}\\p{N}\\p{M}]+")

    private fun String.words(): List<String> = lowercase(Locale.ROOT).split(notLetterOrDigit).filter { it.isNotEmpty() }
}
