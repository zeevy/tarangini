/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.queue

/** The queue of the running service, open to the phone UI through [link] from now until [end]. */
internal class SharedQueue(private val link: QueueWindowLink, private val commands: QueueCommands) {
    init {
        link.queue = commands
    }

    /** The player that holds a window of the queue. */
    val window get() = commands.window

    /** Ends the work of the queue and takes it from the link, unless a newer service put its own there. */
    fun end() {
        commands.cancel()
        if (link.queue === commands) link.queue = null
    }
}
