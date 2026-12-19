/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library.playlist

/**
 * What the person can do on the edit screen of a playlist.
 *
 * @property onTick ticks a place, or takes its tick away
 * @property onMove moves the row at one place of the list to another
 * @property onRemove takes the ticked places out of the list on screen
 * @property onSave writes the changes to the playlist
 * @property onRetry reads the playlist again after a failed read
 */
internal class PlaylistEditActions(
    val onTick: (Long) -> Unit = {},
    val onMove: (from: Int, to: Int) -> Unit = { _, _ -> },
    val onRemove: () -> Unit = {},
    val onSave: () -> Unit = {},
    val onRetry: () -> Unit = {},
)
