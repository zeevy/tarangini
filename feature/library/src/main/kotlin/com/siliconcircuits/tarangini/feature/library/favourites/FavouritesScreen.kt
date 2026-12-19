/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library.favourites

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.siliconcircuits.tarangini.core.domain.model.FavouriteSort
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.core.ui.component.MessageState
import com.siliconcircuits.tarangini.core.ui.component.SearchPillBar
import com.siliconcircuits.tarangini.core.ui.component.SongRow
import com.siliconcircuits.tarangini.core.ui.component.SongRowActions
import com.siliconcircuits.tarangini.core.ui.component.rowTextLines
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.core.ui.theme.Touch
import com.siliconcircuits.tarangini.feature.library.FavouriteSortMenu
import com.siliconcircuits.tarangini.feature.library.R
import com.siliconcircuits.tarangini.feature.library.component.AddedToQueueMessage
import com.siliconcircuits.tarangini.feature.library.component.CountedCard
import com.siliconcircuits.tarangini.feature.library.component.ListBody
import com.siliconcircuits.tarangini.feature.library.component.PagedColumn
import com.siliconcircuits.tarangini.feature.library.component.lengthText
import com.siliconcircuits.tarangini.feature.library.list.PagedItems
import com.siliconcircuits.tarangini.feature.library.permission.AudioPermissionGate

/** The Favourites tab. It lists files of the phone, so it sits behind the audio permission like the library. */
@Composable
internal fun FavouritesScreen(modifier: Modifier = Modifier, onSearch: () -> Unit = {}, onSettings: () -> Unit = {}) {
    AudioPermissionGate(modifier = modifier, title = stringResource(R.string.favourites_title)) {
        LoadedFavourites(onSearch, onSettings)
    }
}

@Composable
private fun LoadedFavourites(
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    viewModel: FavouritesViewModel = hiltViewModel(),
) {
    val songs by viewModel.songs.state.collectAsStateWithLifecycle()
    val actions = FavouritesActions(
        onMoreSongs = viewModel.songs::loadMore,
        onRetry = viewModel.songs::refresh,
        onShuffle = viewModel::shuffle,
        onPlay = viewModel::play,
        onSearch = onSearch,
        onSettings = onSettings,
        sort = viewModel.sort,
        onSort = viewModel::sortBy,
        onAddToQueue = viewModel::addToQueue,
        added = viewModel.added,
    )
    FavouritesContent(songs, viewModel.songActions, actions)
}

/**
 * The Favourites screen: the search pill, a card with how many songs are liked and their length with
 * Shuffle and Play, then the liked songs on a card under their heading. With none, a message says how to
 * like one.
 */
@Composable
internal fun FavouritesContent(
    songs: PagedItems<Song>,
    songActions: SongRowActions,
    actions: FavouritesActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = Spacing.screenMargin),
    ) {
        SearchPillBar(
            onSearch = actions.onSearch,
            onSettings = actions.onSettings,
            modifier = Modifier.padding(top = Spacing.small),
        )
        if (songs.items.isNotEmpty()) LikedSummary(songs, actions, Modifier.padding(top = Spacing.small))
        AddedToQueueMessage(actions.added)
        CountedCard(
            count = stringResource(
                if (actions.sort ==
                    FavouriteSort.TITLE
                ) {
                    R.string.favourites_liked_songs
                } else {
                    R.string.favourites_recent
                },
            ),
            modifier = Modifier.weight(1f).fillMaxWidth().padding(top = Spacing.small, bottom = Spacing.small),
            // An empty list shows no heading.
            top = songs.items.isNotEmpty(),
            tools = { FavouriteSortMenu(actions.sort, actions.onSort) },
        ) {
            ListBody(songs.isLoading, failed = songs.failed && songs.items.isEmpty(), onRetry = actions.onRetry) {
                if (songs.items.isEmpty()) {
                    MessageState(
                        title = stringResource(R.string.favourites_empty_title),
                        text = stringResource(R.string.favourites_empty_text),
                        icon = painterResource(CoreUiR.drawable.ic_favourite),
                        actionLabel = stringResource(R.string.favourites_empty_action),
                        onAction = actions.onSearch,
                    )
                } else {
                    PagedColumn(list = songs, key = Song::id, onLoadMore = actions.onMoreSongs) {
                        SongRow(it, songActions)
                    }
                }
            }
        }
    }
}

/** "Favourites", "5 liked songs · 39 min" and the Shuffle, Play and More buttons, on the primary container. */
@Composable
private fun LikedSummary(songs: PagedItems<Song>, actions: FavouritesActions, modifier: Modifier = Modifier) {
    val count = songs.items.size
    // The whole length is known only once every liked song is read.
    val counted = pluralStringResource(R.plurals.favourites_count, count, if (songs.hasMore) "$count+" else "$count")
    val length = if (songs.hasMore) "" else lengthText(songs.items.sumOf { it.durationMs })
    val facts = if (length.isEmpty()) counted else stringResource(R.string.favourites_facts, counted, length)
    val colours = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = colours.primaryContainer,
        contentColor = colours.onPrimaryContainer,
    ) {
        if (rowTextLines() == 1) {
            Row(
                modifier = Modifier.padding(Spacing.medium),
                horizontalArrangement = Arrangement.spacedBy(Spacing.small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SummaryText(facts, Modifier.weight(1f))
                SummaryButtons(actions)
            }
        } else {
            // With a large font the buttons go under the words, so neither is cut.
            Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                SummaryText(facts)
                SummaryButtons(actions)
            }
        }
    }
}

@Composable
private fun SummaryText(facts: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            text = stringResource(R.string.favourites_title),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(text = facts, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun SummaryButtons(actions: FavouritesActions) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.small), verticalAlignment = Alignment.CenterVertically) {
        Box {
            IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(Touch.target)) {
                Icon(painterResource(CoreUiR.drawable.ic_more), stringResource(CoreUiR.string.list_header_more))
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.list_add_to_queue)) },
                    onClick = {
                        menuOpen = false
                        actions.onAddToQueue()
                    },
                )
            }
        }
        FilledTonalIconButton(onClick = actions.onShuffle, modifier = Modifier.size(Touch.target)) {
            Icon(painterResource(CoreUiR.drawable.ic_shuffle), stringResource(R.string.favourites_shuffle))
        }
        FilledIconButton(
            onClick = actions.onPlay,
            modifier = Modifier.size(PLAY_SIZE),
            shape = MaterialTheme.shapes.large,
        ) {
            Icon(painterResource(CoreUiR.drawable.ic_play_filled), stringResource(R.string.favourites_play))
        }
    }
}

private val PLAY_SIZE = 56.dp
