/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.settings.licences

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.siliconcircuits.tarangini.core.domain.model.OpenSourceLibrary
import com.siliconcircuits.tarangini.core.ui.component.ContentCard
import com.siliconcircuits.tarangini.core.ui.component.ScreenHeader
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.feature.settings.R

/** The open source licences: the notice of the app, then every library with its licence. */
@Composable
internal fun LicencesScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LicencesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LicencesContent(state, onOpen = viewModel::open, onClose = viewModel::close, onBack = onBack, modifier = modifier)
}

/**
 * The list, or the licence text that is open, on one card under the header of the app. Back from a
 * text returns to the list.
 */
@Composable
internal fun LicencesContent(
    state: LicencesUiState,
    onOpen: (OpenSourceLibrary) -> Unit,
    onClose: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val opened = state.opened
    // Kept here, so the list is at the same place after a licence text was read.
    val listState = rememberLazyListState()
    BackHandler(enabled = opened != null, onBack = onClose)
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding()
            .padding(horizontal = Spacing.screenMargin),
    ) {
        ScreenHeader(
            title = opened?.title ?: stringResource(R.string.licences_title),
            onBack = if (opened != null) onClose else onBack,
        )
        ContentCard(Modifier.weight(1f).fillMaxWidth().padding(top = Spacing.gap, bottom = Spacing.small)) {
            if (opened != null) {
                LicenceText(opened)
            } else {
                LibraryList(state.libraries.orEmpty(), listState, onOpen)
            }
        }
    }
}

@Composable
private fun ColumnScope.LicenceText(opened: OpenedLicence) {
    Column(
        modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(Spacing.medium),
    ) {
        // The licence asks that the notice of a library goes with the app, so it comes first.
        opened.notice?.let { notice ->
            Text(
                stringResource(R.string.licences_notice_title),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            Text(notice, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodySmall)
            Text(
                opened.title,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = Spacing.large).semantics { heading() },
            )
        }
        Text(
            opened.text ?: stringResource(R.string.licences_no_text),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun ColumnScope.LibraryList(
    libraries: List<OpenSourceLibrary>,
    listState: LazyListState,
    onOpen: (OpenSourceLibrary) -> Unit,
) {
    LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth()) {
        item(key = "own") {
            Column(
                modifier = Modifier.padding(Spacing.medium),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    stringResource(R.string.licences_own_title),
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    stringResource(R.string.licences_own_text),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        // Two libraries can have the same name, so the rows have no key of their own.
        items(libraries) { library ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Spacing.extraLarge)
                    .clickable(role = Role.Button) { onOpen(library) }
                    .padding(horizontal = Spacing.medium, vertical = Spacing.small),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    library.name,
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOf(library.version, library.licence.name).filter { it.isNotEmpty() }.joinToString(" · "),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
