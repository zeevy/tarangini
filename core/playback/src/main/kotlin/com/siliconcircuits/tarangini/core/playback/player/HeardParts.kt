/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.player

/** The parts of a song that were heard, by their places in it. A part heard twice counts once. */
internal class HeardParts {
    // Sorted by start, and no two touch each other.
    private val parts = mutableListOf<LongRange>()

    /** The sound from [fromMs] to [toMs] was heard. */
    fun add(fromMs: Long, toMs: Long) {
        if (toMs <= fromMs) return
        val joined = parts.filter { it.first <= toMs && it.last >= fromMs }
        val whole = minOf(
            fromMs,
            joined.minOfOrNull {
                it.first
            } ?: fromMs,
        )..maxOf(toMs, joined.maxOfOrNull { it.last } ?: toMs)
        parts.removeAll(joined)
        parts.add(whole)
        parts.sortBy { it.first }
    }

    /** How much of the song was heard, in milliseconds. */
    fun totalMs(): Long = parts.sumOf { it.last - it.first }

    fun clear() = parts.clear()
}
