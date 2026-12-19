/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

// The file holds the lists of the tabs; the one class in it is the set of slots they take.
@file:Suppress("MatchingDeclarationName")

package com.siliconcircuits.tarangini.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.siliconcircuits.tarangini.core.domain.model.Album
import com.siliconcircuits.tarangini.core.domain.model.Artist
import com.siliconcircuits.tarangini.core.domain.model.Folder
import com.siliconcircuits.tarangini.core.domain.model.LetterIndex
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.core.ui.component.AlbumTile
import com.siliconcircuits.tarangini.core.ui.component.ArtistCard
import com.siliconcircuits.tarangini.core.ui.component.FolderRow
import com.siliconcircuits.tarangini.core.ui.component.MessageAction
import com.siliconcircuits.tarangini.core.ui.component.MessageState
import com.siliconcircuits.tarangini.core.ui.component.SongRow
import com.siliconcircuits.tarangini.core.ui.component.SongRowActions
import com.siliconcircuits.tarangini.core.ui.component.SongTableHeader
import com.siliconcircuits.tarangini.core.ui.extension.LocalCloudSetup
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.feature.library.component.CountLine
import com.siliconcircuits.tarangini.feature.library.component.CountedCard
import com.siliconcircuits.tarangini.feature.library.component.ListBody
import com.siliconcircuits.tarangini.feature.library.component.PagedColumn
import com.siliconcircuits.tarangini.feature.library.component.PagedGrid
import com.siliconcircuits.tarangini.feature.library.history.HistoryList
import com.siliconcircuits.tarangini.feature.library.list.PagedItems

/** The lists of the Library tab that have their own state and view model. */
internal class LibrarySlots(
    val genres: @Composable (Modifier) -> Unit,
    val playlists: @Composable (Modifier) -> Unit,
    val history: @Composable (HistoryList, Modifier) -> Unit,
)

@Composable
internal fun LibraryList(
    tab: LibraryTab,
    lists: LibraryState,
    songActions: SongRowActions,
    actions: LibraryActions,
    slots: LibrarySlots,
    modifier: Modifier = Modifier,
) {
    when (tab) {
        LibraryTab.SONGS -> SongsList(lists, songActions, actions, modifier)

        LibraryTab.ALBUMS -> AlbumsList(lists, actions, modifier)

        LibraryTab.ARTISTS -> ArtistsList(lists, actions, modifier)

        LibraryTab.FOLDERS -> FoldersList(lists.folders, actions, modifier)

        // The playlists and the genres have their own state, so a test of the other lists needs none of it.
        LibraryTab.PLAYLISTS -> slots.playlists(modifier)

        LibraryTab.GENRES -> slots.genres(modifier)

        LibraryTab.RECENT -> slots.history(HistoryList.RECENT, modifier)

        LibraryTab.MOST_PLAYED -> slots.history(HistoryList.MOST_PLAYED, modifier)

        LibraryTab.NEVER_PLAYED -> slots.history(HistoryList.NEVER_PLAYED, modifier)
    }
}

@Composable
private fun SongsList(
    lists: LibraryState,
    songActions: SongRowActions,
    actions: LibraryActions,
    modifier: Modifier = Modifier,
) {
    // One scroll place per list, kept here, so a list comes back where it was left.
    val scroll = rememberLazyListState()
    val letters = lists.letters.songs
    BoxWithConstraints(modifier) {
        // A wide card, as on a tablet, has room for the songs as a table.
        val inTable = maxWidth >= TableWidth
        ListCard(
            list = lists.songs,
            actions = actions,
            count = countText(R.plurals.library_count_songs, lists.counts?.songs, lists.songs),
            tools = { SongSortMenu(lists.sort, actions.onSort) },
            header = { if (inTable && lists.songs.items.isNotEmpty()) SongTableHeader() },
        ) { rowModifier ->
            PagedColumn(
                list = lists.songs,
                key = Song::id,
                onLoadMore = actions.onMoreSongs,
                modifier = rowModifier,
                state = scroll,
                letters = letters,
                // The last row stays clear of the Shuffle all button.
                contentPadding = PaddingValues(bottom = ShuffleClearance),
            ) { SongRow(it, songActions, inTable = inTable) }
        }
        if (lists.songs.items.isNotEmpty()) {
            FloatingActionButton(
                onClick = actions.onShuffleAll,
                modifier = Modifier.align(Alignment.BottomEnd).padding(
                    start = Spacing.medium,
                    top = Spacing.medium,
                    end = Spacing.medium,
                    bottom = Spacing.medium,
                ),
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            ) {
                Icon(painterResource(CoreUiR.drawable.ic_shuffle), stringResource(R.string.library_shuffle_all))
            }
        }
    }
}

@Composable
private fun AlbumsList(lists: LibraryState, actions: LibraryActions, modifier: Modifier = Modifier) {
    val scroll = rememberLazyGridState()
    ListCard(
        list = lists.albums,
        actions = actions,
        count = countText(R.plurals.library_count_albums, lists.counts?.albums, lists.albums),
        modifier = modifier,
        tools = { AlbumSortMenu(lists.albumSort, actions.onAlbumSort) },
        framed = false,
    ) { gridModifier ->
        PagedGrid(
            list = lists.albums,
            key = Album::id,
            onLoadMore = actions.onMoreAlbums,
            modifier = gridModifier,
            state = scroll,
        ) { album -> AlbumTile(album, onClick = { actions.onOpenAlbum(album) }) }
    }
}

@Composable
private fun ArtistsList(lists: LibraryState, actions: LibraryActions, modifier: Modifier = Modifier) {
    val scroll = rememberLazyListState()
    val letters = lists.letters.artists
    ListCard(
        list = lists.artists,
        actions = actions,
        count = countText(R.plurals.library_count_artists, lists.counts?.artists, lists.artists),
        modifier = modifier,
        // Each artist is a card of its own, so there is no card around the list.
        framed = false,
    ) { rowModifier ->
        PagedColumn(
            list = lists.artists,
            key = Artist::id,
            onLoadMore = actions.onMoreArtists,
            modifier = rowModifier,
            state = scroll,
            letters = letters,
        ) { artist -> ArtistCard(artist, onClick = { actions.onOpenArtist(artist) }) }
    }
}

@Composable
private fun FoldersList(folders: List<Folder>?, actions: LibraryActions, modifier: Modifier = Modifier) {
    val scroll = rememberLazyListState()
    CountedCard(
        sizeText(R.plurals.library_count_folders, folders),
        modifier,
        top = folders == null || folders.isNotEmpty(),
    ) {
        TabBody(PagedItems(folders.orEmpty(), folders == null), actions) {
            LazyColumn(state = scroll, modifier = Modifier.fillMaxSize()) {
                items(items = folders.orEmpty(), key = Folder::id) { folder ->
                    FolderRow(folder, onClick = { actions.onOpenFolder(folder) })
                }
            }
        }
    }
}

/**
 * One list of the Library: the count and tools above, then the rows on a card. With [framed] false
 * the rows stand on the ground with no card, as the tiles of the albums do.
 */
@Composable
private fun ListCard(
    list: PagedItems<*>,
    actions: LibraryActions,
    count: String,
    modifier: Modifier = Modifier,
    tools: @Composable RowScope.() -> Unit = {},
    framed: Boolean = true,
    header: @Composable () -> Unit = {},
    rows: @Composable (Modifier) -> Unit,
) {
    Column(modifier) {
        // An empty list shows no count and no tools. While it is read, the line stays so the card does not jump.
        if (list.hasRows()) CountLine(count, tools = tools)
        // The same surface in both cases, with no colour when the tiles bring their own cards.
        Surface(
            modifier = Modifier.weight(1f).fillMaxWidth().fillMaxHeight(),
            shape = MaterialTheme.shapes.large,
            color = if (framed) MaterialTheme.colorScheme.surfaceContainerLow else Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Column {
                header()
                TabBody(list, actions) { rows(Modifier.fillMaxSize()) }
            }
        }
    }
}

private fun PagedItems<*>.hasRows(): Boolean = items.isNotEmpty() || isLoading

/** The body of one list: the rows, or what stands in for them while there is nothing to list. */
@Composable
private fun ColumnScope.TabBody(list: PagedItems<*>, actions: LibraryActions, content: @Composable () -> Unit) {
    Box(Modifier.weight(1f, fill = false)) {
        ListBody(list.isLoading, failed = list.failed && list.items.isEmpty(), onRetry = actions.onRetry) {
            if (list.items.isEmpty()) {
                val clouds = LocalCloudSetup.current
                val context = LocalContext.current
                MessageState(
                    title = stringResource(R.string.library_empty_title),
                    text = stringResource(R.string.library_empty_text),
                    icon = painterResource(CoreUiR.drawable.ic_library),
                    actionLabel = stringResource(R.string.library_empty_scan),
                    onAction = actions.onRescan,
                    secondary = clouds.map { cloud ->
                        MessageAction(stringResource(R.string.library_empty_cloud, cloud.name)) { cloud.open(context) }
                    },
                )
            } else {
                content()
            }
        }
    }
}

// From this width of the card the songs show as a table with a column each for the artist and album.
private val TableWidth = 640.dp

// The room under the last row of the songs, for the Shuffle all button.
private val ShuffleClearance = 88.dp
