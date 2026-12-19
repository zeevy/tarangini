/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.siliconcircuits.tarangini.core.domain.model.SearchResults
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.core.ui.component.AlbumRow
import com.siliconcircuits.tarangini.core.ui.component.ArtistRow
import com.siliconcircuits.tarangini.core.ui.component.SongRow
import com.siliconcircuits.tarangini.core.ui.component.SongRowActions
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.core.ui.theme.Touch
import kotlinx.coroutines.flow.filter

/**
 * The groups of the results, each under a heading with its count. A group with more rows than the
 * overview shows says so with a plus and has a "See all", which shows only that group.
 */
@Composable
internal fun ResultList(
    results: SearchResults,
    state: SearchUiState,
    songActions: SongRowActions,
    actions: SearchActions,
    modifier: Modifier = Modifier,
) {
    val list = rememberLazyListState()
    val keyboard = LocalSoftwareKeyboardController.current
    // The keyboard covers half of the results. It goes away when the person starts to scroll them.
    LaunchedEffect(list, keyboard) {
        snapshotFlow { list.isScrollInProgress }.filter { it }.collect { keyboard?.hide() }
    }
    LazyColumn(
        state = list,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = Spacing.small),
    ) {
        // A song, an album and an artist can have the same number, so every key gets the kind in front.
        if (results.songs.isNotEmpty()) {
            item(key = "songs") {
                GroupHeading(SearchKind.SONGS, results.songs.size, state, actions.onKindChange)
            }
            itemsIndexed(items = results.songs, key = { _, row -> "song-${row.id}" }) { index, song ->
                CardPart(first = index == 0, last = index == results.songs.lastIndex) {
                    SongRow(
                        song,
                        songActions,
                        titleMatch = state.matches.of(song).title,
                        artistMatch = state.matches.of(song).artist,
                    )
                }
            }
        }
        if (results.albums.isNotEmpty()) {
            item(key = "albums") {
                GroupHeading(SearchKind.ALBUMS, results.albums.size, state, actions.onKindChange)
            }
            itemsIndexed(items = results.albums, key = { _, row -> "album-${row.id}" }) { index, album ->
                CardPart(first = index == 0, last = index == results.albums.lastIndex) {
                    AlbumRow(
                        album,
                        onClick = { actions.onOpenAlbum(album) },
                        titleMatch = state.matches.of(album).title,
                        artistMatch = state.matches.of(album).artist,
                    )
                }
            }
        }
        if (results.artists.isNotEmpty()) {
            item(key = "artists") {
                GroupHeading(SearchKind.ARTISTS, results.artists.size, state, actions.onKindChange)
            }
            itemsIndexed(items = results.artists, key = { _, row -> "artist-${row.id}" }) { index, artist ->
                CardPart(first = index == 0, last = index == results.artists.lastIndex) {
                    ArtistRow(
                        artist,
                        onClick = { actions.onOpenArtist(artist) },
                        nameMatch = state.matches.of(artist).title,
                    )
                }
            }
        }
    }
}

/**
 * One row of a group card. The rows of a lazy list are separate items, so each one paints its own
 * part of the card: the first the top corners, the last the bottom corners, and the gap under the card.
 */
@Composable
private fun CardPart(first: Boolean, last: Boolean, content: @Composable () -> Unit) {
    val large = MaterialTheme.shapes.large
    val shape = large.copy(
        topStart = if (first) large.topStart else ZeroCornerSize,
        topEnd = if (first) large.topEnd else ZeroCornerSize,
        bottomStart = if (last) large.bottomStart else ZeroCornerSize,
        bottomEnd = if (last) large.bottomEnd else ZeroCornerSize,
    )
    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow, shape)
                .padding(
                    top = if (first) Spacing.small else Spacing.none,
                    bottom = if (last) Spacing.small else Spacing.none,
                ),
        ) { content() }
        if (last) Spacer(Modifier.height(Spacing.gap))
    }
}

/** "Songs · 4", or "Songs · 8+" with a "See all" button when the group has more rows than are shown. */
@Composable
private fun GroupHeading(
    group: SearchKind,
    count: Int,
    state: SearchUiState,
    onSeeAll: (SearchKind) -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = stringResource(nameOf(group))
    val more = group in state.more
    val title = stringResource(if (more) R.string.search_group_count_more else R.string.search_group_count, name, count)
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = Touch.target).padding(start = Spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f).semantics { heading() },
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleSmall,
        )
        if (more) {
            val label = stringResource(R.string.search_see_all_group, name)
            TextButton(
                onClick = { onSeeAll(group) },
                modifier = Modifier.heightIn(min = Touch.target).semantics { contentDescription = label },
            ) { Text(stringResource(R.string.search_see_all)) }
        }
    }
}

private fun nameOf(group: SearchKind): Int = when (group) {
    SearchKind.SONGS -> CoreUiR.string.section_songs
    SearchKind.ALBUMS -> CoreUiR.string.section_albums
    else -> CoreUiR.string.section_artists
}
