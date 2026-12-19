/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.kept

/**
 * The keys that loads of the player have open now, each counted, as two loads can read one file.
 * The loads run on their own threads, so every call is one step.
 */
internal class OpenCopies {
    private val readers = HashMap<String, Int>()
    private val waiting = HashMap<String, () -> Unit>()

    @Synchronized
    fun opened(key: String) {
        readers.merge(key, 1, Int::plus)
    }

    @Synchronized
    fun closed(key: String) {
        val left = (readers[key] ?: return) - 1
        if (left > 0) {
            readers[key] = left
        } else {
            // Before the key counts as closed, so nobody sees it closed and not yet dealt with.
            waiting.remove(key)?.invoke()
            readers.remove(key)
        }
    }

    /** Runs [action] once no load has [key] open: now, or at the last close, on the thread of that load. */
    @Synchronized
    fun onceClosed(key: String, action: () -> Unit) {
        if (key in readers) waiting[key] = action else action()
    }

    @Synchronized
    operator fun contains(key: String): Boolean = key in readers
}
