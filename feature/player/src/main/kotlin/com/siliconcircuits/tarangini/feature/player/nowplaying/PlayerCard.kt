/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.player.nowplaying

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.core.ui.component.AlbumArt
import com.siliconcircuits.tarangini.core.ui.component.ContentCard
import com.siliconcircuits.tarangini.core.ui.theme.Touch
import com.siliconcircuits.tarangini.feature.player.R

/**
 * The player card: the cover, the album line with the place in the queue, the title, the artist and
 * the heart, then the seek slider and the keys. A tap on the cover or the texts opens the full player.
 * With nothing loaded ([state] null) it says so and offers the two ways to start.
 *
 * @param coverSize the side of the cover; a tablet uses a bigger one
 * @param onOpenFull opens the full player
 * @param onRetry plays the item again after an error
 * @param extra more under the keys, such as the format tiles of a tablet
 */
@Composable
internal fun PlayerCard(
    state: NowPlayingUiState?,
    actions: NowPlayingActions,
    start: StartActions,
    onOpenFull: () -> Unit,
    modifier: Modifier = Modifier,
    coverSize: Dp = COVER,
    onRetry: () -> Unit = {},
    extra: @Composable () -> Unit = {},
) {
    ContentCard(modifier) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SongChange(
                    target = state,
                    song = { shown -> shown?.let { listOf(it.title, it.artist, it.album) } },
                    step = { it?.step ?: 0 },
                    size = { it?.queueSize ?: 0 },
                    modifier = Modifier.weight(1f),
                ) { SongHead(it, onOpenFull, coverSize, Modifier.fillMaxWidth()) }
                state?.isFavourite?.let { HeartButton(it, actions.onToggleFavourite) }
            }
            if (state == null) {
                StartButtons(start)
                return@Column
            }
            state.error?.let { ErrorLine(it, onRetry) }
            SeekRow(state, actions)
            ControlRow(state, actions)
            extra()
        }
    }
}

// The cover and the texts as one button that opens the full player. A screen reader reads the song, the artist
// and the chips as one sentence.
@Composable
private fun SongHead(state: NowPlayingUiState?, onOpenFull: () -> Unit, coverSize: Dp, modifier: Modifier = Modifier) {
    val title = state?.title ?: stringResource(CoreUiR.string.unknown_title)
    val artist = state?.artist ?: stringResource(CoreUiR.string.unknown_artist)
    val tags = state?.let { statusTagsOf(it) }.orEmpty()
    val spoken = if (state == null) {
        stringResource(R.string.player_nothing)
    } else {
        (listOf(stringResource(R.string.player_song_by, title, artist)) + tags.map { it.second }).joinToString(". ")
    }
    Row(
        modifier = modifier
            .clickable(
                role = Role.Button,
                onClickLabel = stringResource(R.string.player_open_full),
                enabled = state != null,
                onClick = onOpenFull,
            )
            .clearAndSetSemantics {
                contentDescription = spoken
                if (state != null) role = Role.Button
            },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AlbumArt(artworkUri = state?.artworkUri, size = coverSize)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val colours = MaterialTheme.colorScheme
            if (state != null) {
                Text(
                    text = albumLineOf(state),
                    style = MaterialTheme.typography.labelMedium,
                    color = colours.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = if (state == null) stringResource(R.string.player_nothing) else title,
                style = MaterialTheme.typography.titleLarge,
                color = colours.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (state == null) stringResource(R.string.player_empty_text) else artist,
                style = MaterialTheme.typography.bodyMedium,
                color = colours.onSurfaceVariant,
                maxLines = if (state == null) 3 else 1,
                overflow = TextOverflow.Ellipsis,
            )
            StatusChips(tags, Modifier.padding(top = 2.dp))
        }
    }
}

/** The album and the place of the song in the queue, such as "Morning Ragas · 2 of 6"; for a live item the word. */
@Composable
internal fun albumLineOf(state: NowPlayingUiState): String {
    val place = if (state.queueSize >
        1
    ) {
        stringResource(R.string.player_place_of, state.place, state.queueSize)
    } else {
        null
    }
    val first = if (state.isLive) {
        stringResource(R.string.now_playing_live)
    } else {
        state.album?.takeIf { it.isNotBlank() }
    }
    return listOfNotNull(first, place).joinToString(" · ")
}

/** With nothing loaded: Shuffle all songs, or open the library to pick. */
@Composable
private fun StartButtons(start: StartActions) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = start.onShuffleAll,
            modifier = Modifier.weight(1f).heightIn(min = Touch.target),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            ),
        ) {
            Text(stringResource(R.string.player_shuffle_all), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        OutlinedButton(onClick = start.onOpenLibrary, modifier = Modifier.weight(1f).heightIn(min = Touch.target)) {
            Text(stringResource(R.string.player_open_library), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

private val COVER = 72.dp
