/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.local

import java.text.Normalizer

/**
 * The text of a name as the search table stores it.
 *
 * Names with initials are common in Indian music: "S.P. Balasubrahmanyam", "K. J. Yesudas",
 * "A.R. Rahman". The search table cuts them into the single letters "s", "p", so a person who
 * types "sp" or "ar rahman" would find nothing, and the short forms "spb" and "arr" that people use
 * for these names would not be found either. Two kinds of word are therefore stored after the
 * name: each run of initials joined ("SP"), and the first letters of all the words ("SPB").
 * A search for "s p", "sp", "s.p." or "spb" then finds the name.
 */
internal object SearchText {
    /** Two or more single letters, with dots or spaces between them, that are not the start of a longer word. */
    private val initials = Regex("""(?<![\p{L}\p{N}\p{M}])\p{L}(?:[.\s]+\p{L})+(?![\p{L}\p{N}\p{M}])""")
    private val notLetters = Regex("""[^\p{L}]""")
    private val notWords = Regex("""[^\p{L}\p{N}\p{M}]+""")

    /**
     * [text] in compatibility composed form, so that two ways to write the same letter (a Hindi
     * letter with a dot, a wide letter) are one, followed by the joined initials and the short form
     * of [text] when it has an initial.
     */
    fun indexed(text: String): String {
        val normal = normalize(text)
        val words = normal.split(notWords).filter { it.isNotEmpty() }
        if (words.size < 2 || words.none { it.length == 1 && it.first().isLetter() }) return normal
        val joined = initials.findAll(normal).map { it.value.replace(notLetters, "") }
        val shortForm = words.take(MAX_SHORT_FORM).map { it.first() }.joinToString("")
        return (listOf(normal) + joined + shortForm).distinct().joinToString(" ")
    }

    /** The compatibility composed form of [text]. A search text gets the same form before it is cut into words. */
    fun normalize(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFKC)

    // A name with more words than this has no short form that a person would type.
    private const val MAX_SHORT_FORM = 6
}
