/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.controller

import androidx.media3.common.Player
import com.siliconcircuits.tarangini.core.domain.model.PlaybackItem
import com.siliconcircuits.tarangini.core.playback.mapper.QueueView
import com.siliconcircuits.tarangini.core.playback.mapper.toPlaybackItem
import com.siliconcircuits.tarangini.core.playback.queue.QueueWindow
import com.siliconcircuits.tarangini.core.playback.queue.playOrder

/**
 * Reads the whole queue of the session for a screen. A long queue is costly to read, so it is read whole
 * only after the queue changed; after a song change or new tags only the old and the new current songs
 * are read again.
 */
internal class QueueReader {
    private var window: QueueWindow? = null
    private var version = -1
    private var order: List<Int>? = null

    /**
     * The queue of [window] as a screen shows it, with the tags [player] read for the song that plays.
     *
     * @param old the queue shown last time
     * @param songChanged false when the song that plays and its tags are known to be the same as last time
     */
    fun read(window: QueueWindow, player: Player, old: QueueView, songChanged: Boolean = true): QueueView {
        val index = window.currentIndex()
        val list = window.entries.list
        val tags = player.mediaMetadata
        val items: List<PlaybackItem> = when {
            // A screen opened again starts from an empty queue, for the same queue of the service.
            window !== this.window || window.version != version || old.items.size != list.size -> {
                this.window = window
                version = window.version
                order = window.entries.playOrder()
                list.mapIndexed { at, entry -> entry.item.toPlaybackItem(tags.takeIf { at == index }) }
            }

            !songChanged && index == old.currentIndex -> old.items

            else -> old.items.toMutableList().apply {
                setOfNotNull(old.currentIndex, index).filter { it in indices && it in list.indices }.forEach { at ->
                    set(at, list[at].item.toPlaybackItem(tags.takeIf { at == index }))
                }
            }
        }
        return QueueView(items, index, order)
    }
}
