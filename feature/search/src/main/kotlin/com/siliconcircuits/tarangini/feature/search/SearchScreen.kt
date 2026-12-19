/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.siliconcircuits.tarangini.core.domain.model.Album
import com.siliconcircuits.tarangini.core.domain.model.Artist
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.core.ui.component.ContentCard
import com.siliconcircuits.tarangini.core.ui.component.MessageState
import com.siliconcircuits.tarangini.core.ui.component.SongRowActions
import com.siliconcircuits.tarangini.core.ui.theme.Spacing

/** The search screen: one field, and under it the songs, albums and artists that were found. */
@Composable
internal fun SearchScreen(
    onBack: () -> Unit,
    onOpenAlbum: (Album) -> Unit,
    onOpenArtist: (Artist) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val place by viewModel.place.collectAsStateWithLifecycle()
    val kind by viewModel.kind.collectAsStateWithLifecycle()
    SearchContent(
        text = viewModel.text,
        // The chips light at once, before the results of the new choice are in.
        state = state.copy(place = place, kind = kind),
        songActions = viewModel.songActions,
        actions = SearchActions(
            onTextChange = viewModel::onTextChange,
            onOpenAlbum = {
                viewModel.remember()
                onOpenAlbum(it)
            },
            onOpenArtist = {
                viewModel.remember()
                onOpenArtist(it)
            },
            onBack = onBack,
            onKindChange = viewModel::onKindChange,
            onPlaceChange = if (viewModel.canPickPlace) viewModel::onPlaceChange else null,
            onRecent = viewModel::onRecent,
            onClearRecent = viewModel::onClearRecent,
            onSearchKey = viewModel::remember,
        ),
        modifier = modifier,
    )
}

/**
 * The search screen: the field in a pill with a back button, the chips that pick the group, and the
 * results in cards. With a cloud storage, a second row of chips narrows the songs to the phone, the
 * cloud or the downloads; `actions.onPlaceChange` is null when there is none.
 */
@Composable
internal fun SearchContent(
    text: String,
    state: SearchUiState,
    songActions: SongRowActions,
    actions: SearchActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = Spacing.screenMargin),
    ) {
        Spacer(Modifier.height(Spacing.small))
        SearchField(text, actions.onTextChange, actions.onSearchKey, actions.onBack, Modifier.fillMaxWidth())
        KindChips(state.kind, actions.onKindChange)
        actions.onPlaceChange?.let { PlaceChips(state.place, it) }
        Column(Modifier.weight(1f).fillMaxWidth().padding(bottom = Spacing.small)) {
            SearchBody(state, songActions, actions)
        }
    }
}

@Composable
private fun SearchBody(state: SearchUiState, songActions: SongRowActions, actions: SearchActions) {
    val results = state.results
    when {
        state.failed -> ContentCard(Modifier.fillMaxSize()) {
            MessageState(
                title = stringResource(R.string.search_error_title),
                text = stringResource(R.string.search_error_text),
                icon = painterResource(CoreUiR.drawable.ic_search),
            )
        }

        results == null -> StartPanel(state.recent, actions)

        results.isEmpty -> NoMatchesPanel(state, actions)

        else -> ResultList(results, state, songActions, actions)
    }
}
