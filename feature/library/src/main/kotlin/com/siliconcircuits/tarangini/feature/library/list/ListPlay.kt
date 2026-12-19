/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library.list

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * What the buttons above a list of songs do: play the whole list, play it in a random order, or add
 * it to the end of the queue. Made by [SongActions.listPlay].
 *
 * @property added tells, once per Add to queue, how many songs were added (0 when none could be read)
 */
internal class ListPlay(
    val onPlay: () -> Unit = {},
    val onShuffle: () -> Unit = {},
    val onAddToQueue: () -> Unit = {},
    val added: Flow<Int> = emptyFlow(),
)
