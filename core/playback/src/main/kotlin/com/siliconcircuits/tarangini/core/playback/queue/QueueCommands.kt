/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.queue

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import com.siliconcircuits.tarangini.core.domain.model.QueueSource
import com.siliconcircuits.tarangini.core.playback.mapper.playableItem
import com.siliconcircuits.tarangini.core.playback.mapper.toPlaylistMetadata
import com.siliconcircuits.tarangini.core.playback.mapper.toQueueSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * The queue commands of the phone, in places of the whole queue. A list from the phone comes as media
 * addresses only: the texts of the songs the player gets first are read before they go in, the others
 * in parts after the first song plays.
 *
 * A new list gives up every load that still runs; songs added wait for the loads asked for before them,
 * so they come in the order they were asked for. Everything here runs on the main thread.
 *
 * @param scope a scope on the main thread
 * @param readTexts gives items their title, artist and album from the library
 */
internal class QueueCommands(
    val window: QueueWindow,
    private val scope: CoroutineScope,
    readTexts: suspend (List<MediaItem>) -> List<MediaItem>,
) {
    private val player: Player = window.plain

    /** The loads that were asked for and have not ended, oldest first. */
    private val loads = mutableListOf<Job>()

    private val texts = QueueTexts(window, scope, readTexts)

    /**
     * Replaces the queue with the files and plays from [startIndex]. [source] goes into the playlist
     * metadata of the player, where every controller can read it. When the queue already is this list
     * from this source, nothing is loaded: the player goes to the song.
     *
     * @param shuffle the shuffle mode to set, or null to leave it as it is. True makes a new play order
     *   that starts at the song asked for, also when shuffle was on.
     */
    fun replace(mediaUris: List<String>, startIndex: Int, source: QueueSource?, shuffle: Boolean?) {
        if (mediaUris.isEmpty()) return
        val start = startIndex.coerceIn(mediaUris.indices)
        if (loads.isEmpty() && window.holds(mediaUris, source)) {
            jumpTo(start, shuffle)
            return
        }
        cancel()
        scope.launchInOrder(loads) {
            val all = mediaUris.map { QueueEntry(playableItem(it), textsRead = false) }
            val on = shuffle ?: player.shuffleModeEnabled
            val next = window.newEntries(all, start, on)
            texts.read(next.window(all[start], player.repeatMode == Player.REPEAT_MODE_ALL))
            // The name goes in with the songs, in one step: a load given up before that leaves the old queue
            // with its old name.
            player.playlistMetadata = source.toPlaylistMetadata()
            window.install(next, all[start], 0)
            if (shuffle != null && player.shuffleModeEnabled != shuffle) player.shuffleModeEnabled = shuffle
            player.prepare()
            player.play()
            texts.readMissing(afterSound = true)
        }
    }

    /**
     * Adds the files to the queue, right after the song that plays ([next]) or at the end, after the loads
     * asked for before. With shuffle on, songs added at the end get random places after the song that
     * plays. With an empty queue they start to play.
     */
    fun add(mediaUris: List<String>, next: Boolean) {
        if (mediaUris.isEmpty()) return
        val before = loads.lastOrNull()
        scope.launchInOrder(loads) {
            before?.join()
            val added = mediaUris.map { QueueEntry(playableItem(it), textsRead = false) }
            texts.read(added.take(QueueEntries.SIZE))
            // Songs added by hand make the queue something else than the list it came from.
            player.playlistMetadata = MediaMetadata.EMPTY
            val current = window.currentEntry()
            if (current == null) {
                window.install(window.newEntries(added), added[0], C.TIME_UNSET)
                player.prepare()
                player.play()
            } else {
                window.change { entries ->
                    if (next) {
                        entries.insert(entries.indexInList(current) + 1, entries.indexInSequence(current) + 1, added)
                    } else {
                        entries.addAfter(current, added)
                    }
                }
            }
            texts.readMissing(afterSound = false)
        }
    }

    /**
     * Moves the song at [from] of the list to where the song at [to] is, in the order they play. With shuffle
     * on the list stays as it is. A place that does not exist is ignored.
     */
    fun move(from: Int, to: Int) {
        val places = window.entries.list.indices
        if (from in places && to in places && from != to) window.change { it.move(from, to) }
    }

    /** Takes the song at [index] of the list out of the queue. A place that does not exist is ignored. */
    fun remove(index: Int) {
        val entry = window.entries.list.getOrNull(index) ?: return
        val shownAt = window.windowPlaceOf(entry)
        if (shownAt >= 0) player.removeMediaItem(shownAt) else window.change { it.remove(listOf(entry)) }
    }

    /** Plays the song at [index] of the list from its start. A place that does not exist is ignored. */
    fun playAt(index: Int) {
        val entry = window.entries.list.getOrNull(index) ?: return
        if (entry.textsRead) return start(entry)
        // A song far from the one that plays may not have its texts yet: the car and the notification show them.
        scope.launch {
            texts.read(listOf(entry))
            if (window.entries.indexInList(entry) >= 0) start(entry)
        }
    }

    /** Empties the queue and gives up every load. */
    fun clear() {
        cancel()
        player.clearMediaItems()
    }

    /** Keeps only the song that plays, which goes on playing, and gives up every load. */
    fun keepOnlyCurrent() {
        cancel()
        val current = window.currentEntry() ?: return
        window.change { it.set(listOf(current), 0, it.shuffled) }
    }

    /** Gives up every load that still runs or waits. Songs already in the queue stay there. */
    fun cancel() {
        val running = loads.toList()
        loads.clear()
        running.forEach(Job::cancel)
        texts.cancel()
    }

    private fun jumpTo(index: Int, shuffle: Boolean?) {
        val target = window.entries.list[index]
        if (shuffle == true) {
            window.change { it.shuffle(target) }
            player.shuffleModeEnabled = true
        } else if (shuffle == false) {
            player.shuffleModeEnabled = false
        }
        start(target)
    }

    private fun start(entry: QueueEntry) {
        window.play(entry)
        // After an error or a stop the player is idle and must be prepared again before it can play.
        if (player.playbackState == Player.STATE_IDLE) player.prepare()
        player.play()
    }
}

/** Starts [load] and keeps it in [loads] until it ends. */
private fun CoroutineScope.launchInOrder(loads: MutableList<Job>, load: suspend () -> Unit) {
    val job = launch(start = CoroutineStart.LAZY) { load() }
    loads += job
    job.invokeOnCompletion { loads -= job }
    job.start()
}

/** True when the queue is [mediaUris] in this order, from [source]. */
private fun QueueWindow.holds(mediaUris: List<String>, source: QueueSource?): Boolean {
    val list = entries.list
    return list.size == mediaUris.size &&
        plain.playlistMetadata.toQueueSource() == source &&
        mediaUris.indices.all { list[it].item.mediaId == mediaUris[it] }
}
