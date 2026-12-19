/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.artwork

/** Tells whether the phone has a network that reaches the internet, so a cover is not asked for in vain. */
internal fun interface Online {
    /** True when a network with internet is up, or when this cannot be told. */
    fun isOnline(): Boolean
}
