/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import com.siliconcircuits.tarangini.core.domain.model.SongSort
import com.siliconcircuits.tarangini.feature.library.list.PagedItems

/** The size of a list that is read in one go, for its top line. It is blank until the list is read. */
@Composable
internal fun sizeText(plural: Int, list: List<*>?): String =
    list?.let { pluralStringResource(plural, it.size, it.size.toString()) }.orEmpty()

/**
 * The size of a paged list for its top line. Until the size is read, the rows read so far stand
 * in, with a plus when there are more.
 */
@Composable
internal fun countText(plural: Int, total: Int?, list: PagedItems<*>): String {
    val count = total ?: list.items.size
    val shown = if (total == null && list.hasMore) "$count+" else count.toString()
    return pluralStringResource(plural, count, shown)
}

/** The string resource that gives the short label of this sort order, such as "A-Z". */
internal fun SongSort.order(): Int = when (this) {
    SongSort.TITLE -> R.string.library_order_title
    SongSort.ARTIST -> R.string.library_order_artist
    SongSort.ALBUM -> R.string.library_order_album
    SongSort.DATE_ADDED -> R.string.library_sort_date_added_lower
    SongSort.DURATION -> R.string.library_sort_duration_lower
}
