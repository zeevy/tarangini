/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.queue

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ShuffleOrder
import kotlin.random.Random

/**
 * The player of the session: it holds the whole queue and gives the player under it only a window of at
 * most [QueueEntries.SIZE] places around the song that plays. Each place of the player costs memory in
 * the player and in every controller, so a queue of a whole large library would cost tens of megabytes.
 *
 * The window is moved when the song that plays comes close to one of its edges: the far end goes and the
 * near end is filled, straight in [direct], so no fade starts. Places that stay are not touched, so the
 * next song keeps its buffer. Shuffle is kept here over the whole queue: the window holds the songs in
 * the order they play, and the player under it plays them in the order it holds them.
 *
 * Queue commands of the session (the car, a Bluetooth device, Media3 itself) come in places of the
 * window and change the whole queue from them. The phone reaches the whole queue through [QueueCommands].
 * Everything here runs on the main thread, the thread of the player.
 *
 * @param player the player the commands of a person go to, with their fade
 * @param direct the player that plays, below the fade, for the moves of the window
 */
// ForwardingPlayer and the shuffle order of ExoPlayer are API that Media3 may still change.
@OptIn(UnstableApi::class)
@Suppress("TooManyFunctions") // One override for each queue command of the player.
internal class QueueWindow(player: Player, private val direct: Player, private val random: Random = Random.Default) :
    ForwardingPlayer(player) {
    /** The whole queue. */
    var entries = QueueEntries(random)
        private set

    /** The places the player holds, in its order. */
    private val shown = mutableListOf<QueueEntry>()

    /** True while this class itself changes the player, so its own events move nothing. */
    private var busy = false

    /** True while a jump to a place outside the window waits for its fade. */
    private var jumping = false

    /** Where the song of that jump waits in the window. */
    private var jumpPlace = -1

    private val queueListeners = mutableListOf<() -> Unit>()

    /** Counts the changes of the whole queue: its places, their order and their texts. */
    var version = 0
        private set

    private val follow = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            jumping = false
            fit()
        }
    }

    init {
        // The window is in the order it plays, so the player must not shuffle it again.
        (direct as? ExoPlayer)?.setShuffleOrder(ShuffleOrder.UnshuffledShuffleOrder(direct.mediaItemCount))
        direct.addListener(follow)
    }

    /** The same window as a plain player, whose calls need no opt-in to unstable API. */
    val plain: Player get() = this

    /** An empty whole queue, or [list] with its play order from [start], shuffled as [shuffle] says. */
    fun newEntries(list: List<QueueEntry> = emptyList(), start: Int = 0, shuffle: Boolean = shuffleModeEnabled) =
        QueueEntries(random).apply { set(list, start, shuffle) }

    /** Calls [listener] after every change of the whole queue, also one the player does not see. */
    fun addQueueListener(listener: () -> Unit) {
        queueListeners += listener
    }

    /** Stops calling [listener]. */
    fun removeQueueListener(listener: () -> Unit) {
        queueListeners -= listener
    }

    /** The place that plays now, or null with an empty queue. */
    fun currentEntry(): QueueEntry? = shown.getOrNull(direct.currentMediaItemIndex)

    /** The places the player holds, in its order. */
    fun windowEntries(): List<QueueEntry> = shown.toList()

    /** The place of [entry] in the window, or -1 when the player does not hold it. */
    fun windowPlaceOf(entry: QueueEntry): Int = shown.indexOfFirst { it === entry }

    /** The place in the whole list of the song that plays now, or null with an empty queue. */
    fun currentIndex(): Int? = currentEntry()?.let(entries::indexInList)?.takeIf { it >= 0 }

    override fun setMediaItem(mediaItem: MediaItem) = setAll(listOf(mediaItem), 0, C.TIME_UNSET)

    override fun setMediaItem(mediaItem: MediaItem, startPositionMs: Long) =
        setAll(listOf(mediaItem), 0, startPositionMs)

    override fun setMediaItem(mediaItem: MediaItem, resetPosition: Boolean) =
        setMediaItems(listOf(mediaItem), resetPosition)

    override fun setMediaItems(mediaItems: List<MediaItem>) = setAll(mediaItems, 0, C.TIME_UNSET)

    override fun setMediaItems(mediaItems: List<MediaItem>, resetPosition: Boolean) = if (resetPosition) {
        setAll(mediaItems, 0, C.TIME_UNSET)
    } else {
        setAll(mediaItems, currentIndex() ?: 0, currentPosition)
    }

    override fun setMediaItems(mediaItems: List<MediaItem>, startIndex: Int, startPositionMs: Long) =
        setAll(mediaItems, startIndex, startPositionMs)

    override fun addMediaItem(mediaItem: MediaItem) = addMediaItems(shown.size, listOf(mediaItem))

    override fun addMediaItem(index: Int, mediaItem: MediaItem) = addMediaItems(index, listOf(mediaItem))

    override fun addMediaItems(mediaItems: List<MediaItem>) = addMediaItems(shown.size, mediaItems)

    override fun addMediaItems(index: Int, mediaItems: List<MediaItem>) {
        if (mediaItems.isEmpty()) return
        val at = index.coerceIn(0, shown.size)
        val added = mediaItems.map { QueueEntry(it, textsRead = true) }
        // The new places go into the play order before the place they are put in front of. Without shuffle
        // that is the list order too; with shuffle they go to the end of the list.
        val next = shown.getOrNull(at)
        val last = shown.lastOrNull()
        val playAt = next?.let(entries::indexInSequence)
            ?: last?.let { entries.indexInSequence(it) + 1 }
            ?: entries.size
        changing {
            entries.insert(if (entries.shuffled) entries.size else playAt, playAt, added)
            shown.addAll(at, added)
            super.addMediaItems(at, mediaItems)
        }
        changed()
    }

    override fun removeMediaItem(index: Int) = removeMediaItems(index, index + 1)

    override fun removeMediaItems(fromIndex: Int, toIndex: Int) {
        val from = fromIndex.coerceIn(0, shown.size)
        val to = toIndex.coerceIn(from, shown.size)
        if (from == to) return
        if (to - from == shown.size) return removeWindow()
        val gone = shown.subList(from, to).toList()
        changing {
            shown.subList(from, to).clear()
            entries.remove(gone)
            super.removeMediaItems(from, to)
        }
        changed()
    }

    override fun moveMediaItem(currentIndex: Int, newIndex: Int) =
        moveMediaItems(currentIndex, currentIndex + 1, newIndex)

    override fun moveMediaItems(fromIndex: Int, toIndex: Int, newIndex: Int) {
        val from = fromIndex.coerceIn(0, shown.size)
        val to = toIndex.coerceIn(from, shown.size)
        if (from == to) return
        val block = shown.subList(from, to).toList()
        val at = newIndex.coerceIn(0, shown.size - block.size)
        changing {
            shown.subList(from, to).clear()
            shown.addAll(at, block)
            entries.moveInSequence(block, before = shown.getOrNull(at + block.size), after = shown.getOrNull(at - 1))
            super.moveMediaItems(from, to, at)
        }
        changed()
    }

    override fun replaceMediaItem(index: Int, mediaItem: MediaItem) =
        replaceMediaItems(index, index + 1, listOf(mediaItem))

    override fun replaceMediaItems(fromIndex: Int, toIndex: Int, mediaItems: List<MediaItem>) {
        val from = fromIndex.coerceIn(0, shown.size)
        val to = toIndex.coerceIn(from, shown.size)
        if (to - from != mediaItems.size) {
            removeMediaItems(from, to)
            addMediaItems(from, mediaItems)
            return
        }
        changing {
            shown.subList(from, to).forEachIndexed { place, entry ->
                entry.item = mediaItems[place]
                entry.textsRead = true
            }
            super.replaceMediaItems(from, to, mediaItems)
        }
        changed()
    }

    override fun clearMediaItems() {
        jumping = false
        changing {
            entries = newEntries()
            shown.clear()
            super.clearMediaItems()
        }
        changed()
    }

    override fun setShuffleModeEnabled(shuffleModeEnabled: Boolean) {
        if (shuffleModeEnabled != entries.shuffled) {
            if (shuffleModeEnabled) entries.shuffle(currentEntry()) else entries.unshuffle()
            changed()
        }
        changing { super.setShuffleModeEnabled(shuffleModeEnabled) }
    }

    override fun setRepeatMode(repeatMode: Int) = changing { super.setRepeatMode(repeatMode) }

    override fun release() {
        direct.removeListener(follow)
        queueListeners.clear()
        super.release()
    }

    /**
     * Makes [next] the whole queue and gives the player its window around [start], at [positionMs].
     * The shuffle mode of the player stays as it is.
     */
    fun install(next: QueueEntries, start: QueueEntry?, positionMs: Long) {
        jumping = false
        val window = start?.let { next.window(it, wraps()) }.orEmpty()
        val at = window.indexOfFirst { it === start }.coerceAtLeast(0)
        changing {
            entries = next
            shown.clear()
            shown.addAll(window)
            super.setMediaItems(window.map(QueueEntry::item), at, positionMs)
        }
        changed()
    }

    /** Changes the whole queue with [change], then puts the window the player holds right. */
    fun change(change: (QueueEntries) -> Unit) {
        changing { change(entries) }
        changed()
    }

    /**
     * Plays [entry] from its start. A place outside the window first goes into the player right after
     * the song that plays, so the change to it fades like any other; the window follows it after the change.
     */
    fun play(entry: QueueEntry) {
        val at = shown.indexOfFirst { it === entry }
        if (at >= 0) return super.seekToDefaultPosition(at)
        busy = true
        try {
            if (jumping && jumpPlace in shown.indices && jumpPlace != direct.currentMediaItemIndex) {
                // A jump still waits for its fade: its song is swapped, and the waiting change goes to this one.
                shown[jumpPlace] = entry
                direct.replaceMediaItem(jumpPlace, entry.item)
                return
            }
            jumpPlace = (direct.currentMediaItemIndex + 1).coerceAtMost(shown.size)
            shown.add(jumpPlace, entry)
            direct.addMediaItem(jumpPlace, entry.item)
        } finally {
            busy = false
        }
        jumping = true
        super.seekToDefaultPosition(jumpPlace)
    }

    /**
     * Gives the player the new texts of [updated], for the places it holds. The song that plays keeps its own.
     * The listeners are not told: [textsChanged] does that once for many parts.
     */
    fun showTexts(updated: Set<QueueEntry>) {
        val current = direct.currentMediaItemIndex
        busy = true
        try {
            var place = 0
            while (place < shown.size) {
                if (place == current || shown[place] !in updated) {
                    place++
                    continue
                }
                val start = place
                while (place < shown.size && place != current && shown[place] in updated) place++
                direct.replaceMediaItems(start, place, shown.subList(start, place).map(QueueEntry::item))
            }
        } finally {
            busy = false
        }
    }

    /** Tells the listeners that the whole queue changed in a way they cannot see, such as new texts. */
    fun textsChanged() = changed()

    private fun setAll(mediaItems: List<MediaItem>, startIndex: Int, positionMs: Long) {
        val all = mediaItems.map { QueueEntry(it, textsRead = true) }
        val known = startIndex in all.indices
        val start = if (known) startIndex else 0
        install(newEntries(all, start), all.getOrNull(start), if (known) positionMs else C.TIME_UNSET)
    }

    /**
     * The whole window was taken out. The queue goes on from the first song after it in the play order,
     * or is empty when nothing is left.
     */
    private fun removeWindow() {
        val gone = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<QueueEntry, Boolean>())
        gone.addAll(shown)
        val played = entries.sequence
        val after = entries.indexInSequence(shown.last()) + 1
        val next = played.drop(after).firstOrNull { it !in gone } ?: played.firstOrNull { it !in gone }
        if (next == null) return clearMediaItems()
        entries.remove(gone)
        install(entries, next, C.TIME_UNSET)
    }

    private fun wraps(): Boolean = repeatMode == Player.REPEAT_MODE_ALL

    /** Runs [change] with the moves of the window held back, and moves the window once after it. */
    private inline fun changing(change: () -> Unit) {
        val wasBusy = busy
        busy = true
        try {
            change()
        } finally {
            busy = wasBusy
        }
        fit()
    }

    private fun changed() {
        version++
        queueListeners.toList().forEach { it() }
    }

    /** Moves the window when it is not the one the player should hold. */
    private fun fit() {
        if (busy || jumping) return
        if (!entries.fits(shown, direct.currentMediaItemIndex, wraps())) sync()
    }

    /**
     * Gives the player the window it should hold around the song that plays, which stays where it is.
     * The places before it and after it are compared apart: what both have at their start and at their
     * end stays, only the part between is changed.
     */
    private fun sync() {
        val at = direct.currentMediaItemIndex
        val current = shown.getOrNull(at) ?: return
        if (entries.indexInSequence(current) < 0) return
        val wanted = entries.window(current, wraps())
        val wantedAt = wanted.indexOfFirst { it === current }
        busy = true
        try {
            patch(at + 1, shown.subList(at + 1, shown.size).toList(), wanted.subList(wantedAt + 1, wanted.size))
            patch(0, shown.subList(0, at).toList(), wanted.subList(0, wantedAt))
        } finally {
            busy = false
        }
    }

    private fun patch(offset: Int, old: List<QueueEntry>, new: List<QueueEntry>) {
        var same = 0
        while (same < old.size && same < new.size && old[same] === new[same]) same++
        var tail = 0
        while (tail < old.size - same && tail < new.size - same &&
            old[old.size - 1 - tail] === new[new.size - 1 - tail]
        ) {
            tail++
        }
        val from = offset + same
        val to = offset + old.size - tail
        val put = new.subList(same, new.size - tail)
        if (from == to && put.isEmpty()) return
        shown.subList(from, to).clear()
        shown.addAll(from, put)
        val items = put.map(QueueEntry::item)
        when {
            put.isEmpty() -> direct.removeMediaItems(from, to)
            from == to -> direct.addMediaItems(from, items)
            else -> direct.replaceMediaItems(from, to, items)
        }
    }
}
