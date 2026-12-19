/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.siliconcircuits.tarangini.core.domain.model.Album
import com.siliconcircuits.tarangini.core.domain.model.Artist
import com.siliconcircuits.tarangini.core.domain.model.Folder
import com.siliconcircuits.tarangini.core.domain.model.Genre
import com.siliconcircuits.tarangini.core.domain.model.Playlist
import com.siliconcircuits.tarangini.core.ui.component.OfflineBanner
import com.siliconcircuits.tarangini.core.ui.component.SearchPillBar
import com.siliconcircuits.tarangini.core.ui.component.SongRowActions
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.feature.library.genre.GenresTab
import com.siliconcircuits.tarangini.feature.library.history.HistoryList
import com.siliconcircuits.tarangini.feature.library.history.HistoryTab
import com.siliconcircuits.tarangini.feature.library.permission.AudioPermissionGate
import com.siliconcircuits.tarangini.feature.library.playlist.PlaylistsTab
import kotlinx.coroutines.launch

/** The Library tab. It shows the lists once the audio permission is there, and asks for it before. */
@Composable
internal fun LibraryScreen(
    onOpenAlbum: (Album) -> Unit,
    onOpenArtist: (Artist) -> Unit,
    onOpenGenre: (Genre) -> Unit,
    onOpenFolder: (Folder) -> Unit,
    onOpenPlaylist: (Playlist) -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
    onSettings: () -> Unit = {},
) {
    // The lists are their own function, so the ViewModel is made only once the permission is there.
    // Nothing is read or scanned before.
    AudioPermissionGate(modifier = modifier) {
        LibraryLists(
            onOpenAlbum,
            onOpenArtist,
            onOpenGenre,
            onOpenFolder,
            onOpenPlaylist,
            onSearch,
            onSettings,
        )
    }
}

@Composable
private fun LibraryLists(
    onOpenAlbum: (Album) -> Unit,
    onOpenArtist: (Artist) -> Unit,
    onOpenGenre: (Genre) -> Unit,
    onOpenFolder: (Folder) -> Unit,
    onOpenPlaylist: (Playlist) -> Unit,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    viewModel: LibraryViewModel = hiltViewModel(),
    network: OfflineViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val offline by network.offline.collectAsStateWithLifecycle()
    // The actions are kept, so a new page of rows does not draw every row on screen again.
    val actions = remember(viewModel, onOpenAlbum, onOpenArtist, onOpenFolder, onSearch, onSettings) {
        LibraryActions(
            onSort = viewModel::setSort,
            onAlbumSort = viewModel::setAlbumSort,
            onMoreSongs = viewModel.songs::loadMore,
            onMoreAlbums = viewModel.albums::loadMore,
            onMoreArtists = viewModel.artists::loadMore,
            onOpenAlbum = onOpenAlbum,
            onOpenArtist = onOpenArtist,
            onOpenFolder = onOpenFolder,
            onRescan = viewModel::rescan,
            onRetry = viewModel::retry,
            onSearch = onSearch,
            onSettings = onSettings,
            onShuffleAll = viewModel::shuffleAll,
        )
    }
    LibraryContent(
        lists = state,
        songActions = viewModel.songActions,
        actions = actions,
        offline = offline,
        playlists = { PlaylistsTab(onOpenPlaylist, it) },
        genres = { GenresTab(onOpenGenre, it) },
        history = { list, modifier -> HistoryTab(list, modifier) },
    )
}

/**
 * The lists of the library: the search pill with Settings and Car mode, the scrolling tabs, and the
 * list of the tab with its count and tools above it.
 *
 * @param offline true when the phone has no network; a card says so
 * @param genres the Genres list; it is given the modifier that sizes it
 * @param playlists the Playlists list, the same way
 * @param history the Recent, Most played or Never played list, the same way
 */
@Composable
internal fun LibraryContent(
    lists: LibraryState,
    songActions: SongRowActions,
    actions: LibraryActions,
    modifier: Modifier = Modifier,
    firstTab: LibraryTab = LibraryTab.SONGS,
    offline: Boolean = false,
    genres: @Composable (Modifier) -> Unit = {},
    playlists: @Composable (Modifier) -> Unit = {},
    history: @Composable (HistoryList, Modifier) -> Unit = { _, _ -> },
) {
    val pager = rememberPagerState(initialPage = firstTab.ordinal) { LibraryTab.entries.size }
    val scope = rememberCoroutineScope()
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
        LibraryTabs(
            tab = LibraryTab.entries[pager.currentPage],
            onPick = { scope.launch { pager.scrollToPage(it.ordinal) } },
            modifier = Modifier.padding(top = Spacing.small),
        )
        if (offline) OfflineBanner(Modifier.padding(top = Spacing.small))
        val list = Modifier.weight(1f).fillMaxWidth().padding(bottom = Spacing.small)
        val slots = LibrarySlots(genres, playlists, history)
        // A swipe to the side opens the list next to this one.
        HorizontalPager(pager, list, pageSpacing = Spacing.small) { page ->
            LibraryList(LibraryTab.entries[page], lists, songActions, actions, slots, Modifier.fillMaxSize())
        }
    }
}
