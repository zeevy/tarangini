/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.scan

import com.siliconcircuits.tarangini.core.data.local.sortKey

/**
 * The single artists an artist tag names, so a song of "Shaan, Sunidhi Chauhan" is listed under both.
 * The tag is divided at ",", ";", the zero character of the newer tag format, and the words "feat.",
 * "ft." and "featuring", also inside brackets ("A (feat. B)"). "/" divides only when every part has at
 * least [MIN_SLASH_PART] letters, so
 * "AC/DC" stays one name. "&" and "and" never divide: "Simon & Garfunkel" is one band.
 *
 * Each name is trimmed and cut to [MAX_ARTIST_NAME] characters, a name is kept once by its sort key,
 * and a tag gives at most [MAX_ARTISTS_PER_SONG] names. A tag with no name gives the one artist with
 * the empty name, which the screens show as "Unknown artist", so every song has an artist.
 */
internal fun artistNames(tag: String?): List<String> = tag.orEmpty()
    .replace(FEATURING_IN_BRACKETS, ", $1")
    .split(';', ',', '\u0000')
    .flatMap { it.split(FEATURING) }
    .flatMap(::splitAtSlash)
    .map { it.trim().take(MAX_ARTIST_NAME) }
    .filter { it.isNotEmpty() }
    .distinctBy(::sortKey)
    .take(MAX_ARTISTS_PER_SONG)
    .ifEmpty { listOf("") }

private fun splitAtSlash(name: String): List<String> {
    val parts = name.split('/')
    return if (parts.size > 1 && parts.all { it.trim().length >= MIN_SLASH_PART }) parts else listOf(name)
}

private val FEATURING_IN_BRACKETS =
    Regex("""\s*[(\[]\s*(?:feat\.?|ft\.|featuring)\s+([^)\]]+)[)\]]""", RegexOption.IGNORE_CASE)

private val FEATURING = Regex("""\s+(?:feat\.?|ft\.|featuring)\s+""", RegexOption.IGNORE_CASE)

private const val MIN_SLASH_PART = 3
private const val MAX_ARTIST_NAME = 100
private const val MAX_ARTISTS_PER_SONG = 10
