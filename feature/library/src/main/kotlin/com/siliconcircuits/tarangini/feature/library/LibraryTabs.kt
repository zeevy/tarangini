/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.siliconcircuits.tarangini.core.domain.model.AlbumSort
import com.siliconcircuits.tarangini.core.domain.model.FavouriteSort
import com.siliconcircuits.tarangini.core.domain.model.SongSort
import com.siliconcircuits.tarangini.feature.library.component.SortChip

/**
 * The tabs of the Library: one row that scrolls, with all nine lists. The tab that is picked is
 * brought into view.
 */
@Composable
internal fun LibraryTabs(tab: LibraryTab, onPick: (LibraryTab) -> Unit, modifier: Modifier = Modifier) {
    val groupLabel = stringResource(R.string.library_lists)
    PrimaryScrollableTabRow(
        selectedTabIndex = tab.ordinal,
        modifier = modifier.semantics { contentDescription = groupLabel },
        containerColor = Color.Transparent,
        edgePadding = 0.dp,
    ) {
        LibraryTab.entries.forEach { entry ->
            Tab(
                selected = entry == tab,
                onClick = { onPick(entry) },
                text = { Text(stringResource(entry.title), maxLines = 1) },
                selectedContentColor = MaterialTheme.colorScheme.primary,
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The chip that shows the order of the songs and opens the choice. */
@Composable
internal fun SongSortMenu(sort: SongSort, onSort: (SongSort) -> Unit) {
    SortMenu(sort, SongSort.entries, R.string.library_sort, sort.order(), onSort) {
        when (it) {
            SongSort.TITLE -> R.string.library_sort_title
            SongSort.ARTIST -> R.string.library_sort_artist
            SongSort.ALBUM -> R.string.library_sort_album
            SongSort.DATE_ADDED -> R.string.library_sort_date_added
            SongSort.DURATION -> R.string.library_sort_duration
        }
    }
}

/** The chip that shows the order of the albums and opens the choice. */
@Composable
internal fun AlbumSortMenu(sort: AlbumSort, onSort: (AlbumSort) -> Unit) {
    SortMenu(sort, AlbumSort.entries, R.string.library_sort_albums, sort.chipText(), onSort) {
        when (it) {
            AlbumSort.TITLE -> R.string.library_sort_title
            AlbumSort.RECENTLY_ADDED -> R.string.library_sort_recently_added
        }
    }
}

/** The chip that shows the order of the favourite songs and opens the choice. */
@Composable
internal fun FavouriteSortMenu(sort: FavouriteSort, onSort: (FavouriteSort) -> Unit) {
    // The heading above the list already says "Recently liked", so the chip is shorter.
    val current = when (sort) {
        FavouriteSort.RECENT -> R.string.favourites_sort_recent_chip
        FavouriteSort.TITLE -> R.string.favourites_sort_title
    }
    SortMenu(sort, FavouriteSort.entries, R.string.favourites_sort, current, onSort) {
        when (it) {
            FavouriteSort.RECENT -> R.string.favourites_sort_recent
            FavouriteSort.TITLE -> R.string.favourites_sort_title
        }
    }
}

private fun AlbumSort.chipText(): Int = when (this) {
    AlbumSort.TITLE -> R.string.library_order_title
    AlbumSort.RECENTLY_ADDED -> R.string.library_sort_recently_added
}

@Composable
private fun <T> SortMenu(
    selected: T,
    options: List<T>,
    @StringRes description: Int,
    @StringRes current: Int,
    onSelect: (T) -> Unit,
    label: (T) -> Int,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        SortChip(stringResource(current), stringResource(description), { open = true })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { entry ->
                DropdownMenuItem(
                    text = { Text(stringResource(label(entry))) },
                    // The whole row is the button. The circle only shows which order is on.
                    leadingIcon = { RadioButton(selected = entry == selected, onClick = null) },
                    onClick = {
                        open = false
                        onSelect(entry)
                    },
                )
            }
        }
    }
}
