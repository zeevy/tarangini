/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.queue

import androidx.media3.common.MediaItem
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

/**
 * Reads the title, artist and album of the songs of the queue from the library. A list from the phone
 * comes as media addresses only: the songs the player gets first are read before they go in, the others
 * in parts later. Everything here runs on the main thread.
 *
 * @param scope a scope on the main thread
 * @param texts gives items their texts from the library
 */
internal class QueueTexts(
    private val window: QueueWindow,
    private val scope: CoroutineScope,
    private val texts: suspend (List<MediaItem>) -> List<MediaItem>,
) {
    private var reader: Job? = null

    /** Reads the texts of [entries] that do not have them yet. */
    suspend fun read(entries: List<QueueEntry>) {
        val missing = entries.filter { !it.textsRead }
        if (missing.isEmpty()) return
        val read = texts(missing.map(QueueEntry::item))
        missing.forEachIndexed { place, entry ->
            entry.item = read.getOrElse(place) { entry.item }
            entry.textsRead = true
        }
    }

    /**
     * Reads the texts that are missing, in parts: the places the player holds first, then the others in
     * list order. [afterSound] waits until the first song is heard, so the reads do not hold it back.
     */
    fun readMissing(afterSound: Boolean) {
        if (reader?.isActive == true) return
        reader = scope.launch {
            if (afterSound) waitForSound()
            var parts = 0
            while (true) {
                val part = (window.windowEntries().asSequence() + window.entries.list.asSequence())
                    .filter { !it.textsRead }
                    .distinct()
                    .take(PART)
                    .toList()
                if (part.isEmpty()) break
                read(part)
                window.showTexts(part.toSet())
                // Up next shows the first part at once; the others are told once at the end, as each notice
                // makes every screen read the whole queue again.
                if (++parts == 1) window.textsChanged()
                yield()
            }
            if (parts > 1) window.textsChanged()
        }
    }

    /** Stops the reading of the missing texts. */
    fun cancel() {
        reader?.cancel()
        reader = null
    }

    /**
     * Waits until the first song is heard. It gives up after a short time: the player may be held back
     * for another reason, such as a call.
     */
    private suspend fun waitForSound() {
        var waited = Duration.ZERO
        while (!window.plain.isPlaying && waited < LONGEST_WAIT) {
            delay(WAIT_STEP)
            waited += WAIT_STEP
        }
    }

    private companion object {
        /** The texts of this many songs are read in one go. */
        const val PART = 500

        val WAIT_STEP = 50.milliseconds
        val LONGEST_WAIT = 3.seconds
    }
}
