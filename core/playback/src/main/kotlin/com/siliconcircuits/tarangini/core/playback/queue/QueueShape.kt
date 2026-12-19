/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.queue

import java.util.IdentityHashMap
import kotlin.math.max
import kotlin.math.min

/** The play order as places of the list, or null while shuffle is off. */
internal fun QueueEntries.playOrder(): List<Int>? {
    if (!shuffled) return null
    val places = IdentityHashMap<QueueEntry, Int>(size)
    list.forEachIndexed { index, entry -> places[entry] = index }
    return sequence.map { places.getValue(it) }
}

/**
 * The places the player holds around [current]: the whole queue when it is short, else up to
 * [QueueEntries.BEFORE] places before it and [QueueEntries.AFTER] after it in the play order. With [wraps]
 * (repeat all) the window goes on past the end with the first places and before the start with the last ones.
 */
internal fun QueueEntries.window(current: QueueEntry, wraps: Boolean): List<QueueEntry> {
    val played = sequence
    val count = played.size
    if (count <= QueueEntries.SIZE) return played.toList()
    val at = indexInSequence(current).coerceAtLeast(0)
    var from = at - QueueEntries.BEFORE
    var to = at + QueueEntries.AFTER + 1
    if (!wraps) {
        from = max(0, from)
        to = min(count, to)
    }
    return (from until to).map { played[Math.floorMod(it, count)] }
}

/**
 * True when [shown] is the window the player should hold, as it is or close enough: a run of the play
 * order with no gap, the whole queue when it is short, and the current place at [current] not within
 * [QueueEntries.EDGE] places of an edge that has more places behind it.
 */
internal fun QueueEntries.fits(shown: List<QueueEntry>, current: Int, wraps: Boolean): Boolean {
    val start = shown.firstOrNull()?.let(::indexInSequence)
    return when {
        start == null -> size == 0

        !isRun(shown, start, wraps) -> false

        size <= QueueEntries.SIZE -> shown.size == size

        else -> {
            val roomBefore = current >= QueueEntries.EDGE || (!wraps && start == 0)
            val roomAfter = shown.size - 1 - current >= QueueEntries.EDGE || (!wraps && start + shown.size == size)
            roomBefore && roomAfter
        }
    }
}

/** True when [shown] is the run of the play order from [start], with no gap. */
private fun QueueEntries.isRun(shown: List<QueueEntry>, start: Int, wraps: Boolean): Boolean {
    val played = sequence
    val count = played.size
    val inRange = wraps || start + shown.size <= count
    val fitsIn = start >= 0 && shown.size <= count && inRange
    return fitsIn && shown.indices.all { shown[it] === played[(start + it) % count] }
}
