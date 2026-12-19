/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.siliconcircuits.tarangini.core.domain.model.SearchPlace
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.core.ui.component.ContentCard
import com.siliconcircuits.tarangini.core.ui.component.MessageState
import com.siliconcircuits.tarangini.core.ui.theme.IconSize
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.core.ui.theme.Touch

/** Before anything is typed: the recent searches, or a short line that says what to do. */
@Composable
internal fun StartPanel(recent: List<String>, actions: SearchActions, modifier: Modifier = Modifier) {
    if (recent.isEmpty()) {
        ContentCard(modifier.fillMaxSize()) {
            MessageState(
                title = stringResource(R.string.search_start_title),
                text = stringResource(R.string.search_start_text),
                icon = painterResource(CoreUiR.drawable.ic_search),
            )
        }
    } else {
        Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Text(
                text = stringResource(R.string.search_start_text),
                modifier = Modifier.padding(horizontal = Spacing.small, vertical = Spacing.small),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            RecentCard(recent, actions)
        }
    }
}

/** Nothing matched: a round icon, what was searched, a few tips, and the recent searches to try instead. */
@Composable
internal fun NoMatchesPanel(state: SearchUiState, actions: SearchActions, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Spacing.gap),
    ) {
        ContentCard(Modifier.fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().padding(Spacing.medium),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.medium),
            ) {
                NoMatchesHeader(state.searched)
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
                    tipsOf(state, actions.onPlaceChange != null).forEach { Tip(it) }
                }
            }
        }
        if (state.recent.isNotEmpty()) RecentCard(state.recent, actions)
    }
}

/** The round icon and the words "No matches for" with the text that was searched. */
@Composable
private fun NoMatchesHeader(searched: String) {
    val description = stringResource(R.string.search_none_description, searched)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.medium),
    ) {
        Box(
            Modifier.size(ICON_TILE).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_search_off),
                contentDescription = null,
                modifier = Modifier.size(IconSize.emptyState),
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        Text(
            text = stringResource(R.string.search_none_headline, searched),
            // What was searched for may be long; the line wraps and shows all of it.
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = description },
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.headlineSmall,
        )
    }
}

/** One tip: a small icon and a line. */
private class TipLine(val icon: Int, val text: Int)

@Composable
private fun Tip(tip: TipLine) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.medium), verticalAlignment = Alignment.Top) {
        Icon(
            painter = painterResource(tip.icon),
            contentDescription = null,
            modifier = Modifier.size(IconSize.inline),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(tip.text),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** The tips that fit what was searched: the general ones, and one for each narrowing that is on. */
private fun tipsOf(state: SearchUiState, hasCloud: Boolean): List<TipLine> = buildList {
    add(TipLine(R.drawable.ic_spelling, R.string.search_tip_spelling))
    add(TipLine(R.drawable.ic_tip_search, R.string.search_tip_fields))
    when (state.kind) {
        SearchKind.SONGS -> add(TipLine(R.drawable.ic_tip_search, R.string.search_tip_songs))
        SearchKind.ALBUMS -> add(TipLine(R.drawable.ic_tip_search, R.string.search_tip_albums))
        SearchKind.ARTISTS -> add(TipLine(R.drawable.ic_tip_search, R.string.search_tip_artists))
        SearchKind.ALL -> Unit
    }
    when (state.place) {
        SearchPlace.PHONE -> add(TipLine(R.drawable.ic_tip_search, R.string.search_tip_phone))
        SearchPlace.CLOUD -> add(TipLine(R.drawable.ic_tip_search, R.string.search_tip_cloud))
        SearchPlace.DOWNLOADED -> add(TipLine(R.drawable.ic_tip_search, R.string.search_tip_downloaded))
        SearchPlace.ALL -> if (hasCloud) add(TipLine(R.drawable.ic_refresh, R.string.search_tip_scanning))
    }
}

/** The last searches as rows: a tap puts the text back into the field. A button clears them. */
@Composable
internal fun RecentCard(recent: List<String>, actions: SearchActions, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = Touch.target).padding(start = Spacing.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.search_recent_title),
                modifier = Modifier.weight(1f).semantics { heading() },
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleSmall,
            )
            val clear = stringResource(R.string.search_recent_clear_description)
            TextButton(
                onClick = actions.onClearRecent,
                modifier = Modifier.heightIn(min = Touch.target).semantics { contentDescription = clear },
            ) { Text(stringResource(R.string.search_recent_clear)) }
        }
        ContentCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(vertical = Spacing.small)) {
                recent.forEach { saved -> RecentRow(saved, onClick = { actions.onRecent(saved) }) }
            }
        }
    }
}

/** One recent search: a clock, the text and an arrow that says the text goes into the field. */
@Composable
private fun RecentRow(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = RECENT_ROW)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.medium),
        horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_history),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = text,
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            style = MaterialTheme.typography.bodyLarge,
        )
        Icon(
            painter = painterResource(R.drawable.ic_use_text),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private val ICON_TILE = 56.dp
private val RECENT_ROW = 56.dp
