/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library.favourites

import com.siliconcircuits.tarangini.core.domain.model.FavouriteSort
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/** What the Favourites screen can do. [added] says how many songs "Add to queue" put in the queue. */
internal class FavouritesActions(
    val onMoreSongs: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onShuffle: () -> Unit = {},
    val onPlay: () -> Unit = {},
    val onSearch: () -> Unit = {},
    val onSettings: () -> Unit = {},
    val sort: FavouriteSort = FavouriteSort.RECENT,
    val onSort: (FavouriteSort) -> Unit = {},
    val onAddToQueue: () -> Unit = {},
    val added: Flow<Int> = emptyFlow(),
)
