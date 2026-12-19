/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.queue

import androidx.media3.common.MediaItem
import java.util.IdentityHashMap
import kotlin.random.Random

/**
 * One place of the queue. The same song can be in the queue twice, so a place is told apart by the
 * object itself, never by its song.
 *
 * @property item what the player gets for this place
 * @property textsRead true once the title, artist and album of the library were looked up for it
 */
internal class QueueEntry(var item: MediaItem, var textsRead: Boolean)

/**
 * The whole queue: every place in list order, and the order they play in while shuffle is on.
 * It knows nothing of the player. Everything here runs on the main thread.
 *
 * @param random picks the shuffle order
 */
internal class QueueEntries(private val random: Random = Random.Default) {
    private val entries = mutableListOf<QueueEntry>()

    /** The play order while shuffle is on, or null while it is off and the list order is the play order. */
    private var order: MutableList<QueueEntry>? = null

    /** Every place in list order. */
    val list: List<QueueEntry> get() = entries

    /** Every place in the order they play. */
    val sequence: List<QueueEntry> get() = order ?: entries

    /** The number of places. */
    val size: Int get() = entries.size

    /** True while shuffle is on and the play order is its own. */
    val shuffled: Boolean get() = order != null

    /**
     * Makes [list] the queue. With [shuffle] the play order starts at the place [start] and has the
     * others in a random order after it.
     */
    fun set(list: List<QueueEntry>, start: Int, shuffle: Boolean) {
        entries.clear()
        entries.addAll(list)
        order = null
        if (shuffle) shuffle(entries.getOrNull(start))
    }

    /**
     * Turns shuffle on with a new play order that starts at [first] (when it is in the queue), or off.
     * The first place stays first, so every song comes once from the one that plays.
     */
    fun shuffle(first: QueueEntry?) {
        val head = first?.takeIf { indexInList(it) >= 0 }
        order = (listOfNotNull(head) + entries.filter { it !== head }.shuffled(random)).toMutableList()
    }

    /** Turns shuffle off: the list order is the play order again. */
    fun unshuffle() {
        order = null
    }

    /** Puts [added] at [listIndex] of the list and, while shuffle is on, at [sequenceIndex] of the play order. */
    fun insert(listIndex: Int, sequenceIndex: Int, added: List<QueueEntry>) {
        entries.addAll(listIndex.coerceIn(0, entries.size), added)
        order?.let { it.addAll(sequenceIndex.coerceIn(0, it.size), added) }
    }

    /**
     * Puts [added] at the end of the list. While shuffle is on each one gets a random place in the play
     * order after [after], so none of them lands among the songs already played.
     */
    fun addAfter(after: QueueEntry?, added: List<QueueEntry>) {
        val shuffled = order
        entries.addAll(added)
        if (shuffled == null) return
        val first = after?.let { indexInSequence(it) + 1 } ?: 0
        // Each new place gets a random gap of the old order; the gaps are sorted so one pass merges them.
        val gaps = IntArray(added.size) { first + random.nextInt(shuffled.size - first + 1) }.apply { sort() }
        val merged = ArrayList<QueueEntry>(shuffled.size + added.size)
        val news = added.shuffled(random)
        var next = 0
        shuffled.forEachIndexed { place, entry ->
            while (next < gaps.size && gaps[next] == place) merged += news[next++]
            merged += entry
        }
        while (next < news.size) merged += news[next++]
        order = merged
    }

    /** Takes [gone] out of the list and the play order. */
    fun remove(gone: Collection<QueueEntry>) {
        if (gone.isEmpty()) return
        val set = identitySet(gone)
        entries.removeAll { it in set }
        order?.removeAll { it in set }
    }

    /**
     * Moves the place at [from] of the list to where the place at [to] is. While shuffle is on the move is
     * in the play order only, and the list stays as it is.
     */
    fun move(from: Int, to: Int) {
        val shuffled = order
        if (shuffled == null) {
            entries.add(to, entries.removeAt(from))
        } else {
            val target = indexInSequence(entries[to])
            shuffled.add(target, shuffled.removeAt(indexInSequence(entries[from])))
        }
    }

    /**
     * Moves [block] in the play order so that it comes right before [before], or right after [after]
     * when there is no place before which it goes.
     */
    fun moveInSequence(block: List<QueueEntry>, before: QueueEntry?, after: QueueEntry?) {
        val target = order ?: entries
        val set = identitySet(block)
        target.removeAll { it in set }
        val at = before?.let { target.indexOfFirst { e -> e === it } }?.takeIf { it >= 0 }
            ?: after?.let { target.indexOfFirst { e -> e === it } + 1 }
            ?: target.size
        target.addAll(at, block)
    }

    /** The place of [entry] in the list, or -1. */
    fun indexInList(entry: QueueEntry): Int = entries.indexOfFirst { it === entry }

    /** The place of [entry] in the play order, or -1. */
    fun indexInSequence(entry: QueueEntry): Int = sequence.indexOfFirst { it === entry }

    /** The sizes of the window. */
    companion object {
        /** A queue of this many places or fewer is in the player whole. */
        const val SIZE = 500

        /** The places before the current one that the player holds of a longer queue. */
        const val BEFORE = 200

        /** The places after the current one that the player holds of a longer queue. */
        const val AFTER = SIZE - BEFORE - 1

        /** The window moves when the current place comes this close to one of its edges. */
        const val EDGE = 50

        private fun identitySet(entries: Collection<QueueEntry>): MutableSet<QueueEntry> =
            java.util.Collections.newSetFromMap(IdentityHashMap<QueueEntry, Boolean>()).apply { addAll(entries) }
    }
}
