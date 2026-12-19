/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.controller

import com.siliconcircuits.tarangini.core.domain.model.RepeatMode
import com.siliconcircuits.tarangini.core.domain.playback.PlaybackQueue
import com.siliconcircuits.tarangini.core.playback.di.PlaybackCoroutineScope
import com.siliconcircuits.tarangini.core.playback.mapper.toPlayerMode
import com.siliconcircuits.tarangini.core.playback.queue.QueueCommands
import com.siliconcircuits.tarangini.core.playback.queue.QueueWindowLink
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The queue commands of the phone UI, in places of the whole queue. Each one goes to the queue of the
 * playback service ([QueueWindowLink]), once the media controller of the app is connected and so the
 * service runs. The player of the session holds only a window of a long queue.
 *
 * The scope it is given must run on the main thread, the thread of the player.
 */
@Singleton
internal class SessionPlaybackQueue @Inject constructor(
    private val link: PlayerLink,
    private val windows: QueueWindowLink,
    @param:PlaybackCoroutineScope private val scope: CoroutineScope,
) : PlaybackQueue {
    override fun playNext(mediaUris: List<String>) = send { it.add(mediaUris, next = true) }

    override fun addToEnd(mediaUris: List<String>) = send { it.add(mediaUris, next = false) }

    override fun move(from: Int, to: Int) = send { it.move(from, to) }

    override fun remove(index: Int) = send { it.remove(index) }

    override fun playAt(index: Int) = send { it.playAt(index) }

    override fun clear() = send(QueueCommands::clear)

    override fun keepOnlyCurrent() = send(QueueCommands::keepOnlyCurrent)

    override fun setShuffle(on: Boolean) = send { it.window.shuffleModeEnabled = on }

    override fun setRepeat(mode: RepeatMode) = send { it.window.repeatMode = mode.toPlayerMode() }

    private fun send(command: (QueueCommands) -> Unit) {
        scope.launch { link.send { windows.queue?.let(command) } }
    }
}
