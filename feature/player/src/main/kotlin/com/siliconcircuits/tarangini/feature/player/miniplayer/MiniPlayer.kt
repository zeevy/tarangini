/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.player.miniplayer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.core.ui.component.AlbumArt
import com.siliconcircuits.tarangini.core.ui.theme.IconSize
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.core.ui.theme.Touch
import com.siliconcircuits.tarangini.feature.player.R
import com.siliconcircuits.tarangini.feature.player.nowplaying.CompactSong

/**
 * The mini player: a card with the item that plays or is paused, play or pause and a thin line of the
 * place in the song. It shows nothing while the player has nothing loaded.
 *
 * @param onOpen opens the player tab
 */
@Composable
fun MiniPlayer(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    WatchedMiniPlayer(onOpen = onOpen, modifier = modifier)
}

@Composable
private fun WatchedMiniPlayer(
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MiniPlayerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    state?.let { MiniPlayerBar(it, viewModel::togglePlay, onOpen, modifier) }
}

/**
 * The card of the mini player, with space around it: the cover, the title with the artist and the album
 * under it, the play button and a thin line of the place in the song at the foot. A tap anywhere else
 * opens the player.
 */
@Composable
internal fun MiniPlayerBar(
    state: CompactSong,
    onTogglePlay: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = state.title ?: stringResource(CoreUiR.string.unknown_title)
    val artist =
        state.artist ?: stringResource(if (state.isStream) R.string.now_playing_live else CoreUiR.string.unknown_artist)
    // After an error the place is 0, as in the player.
    val part = state.durationMs?.takeIf { it > 0 && !state.hasError }
        ?.let { (state.positionMs.toFloat() / it).coerceIn(0f, 1f) } ?: 0f
    val open = stringResource(R.string.mini_player_open_song, title, artist)
    val line = listOfNotNull(artist, state.album?.takeIf { it.isNotBlank() }).joinToString(" \u00B7 ")
    val colours = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = Spacing.screenMargin).padding(bottom = 8.dp),
        shape = MaterialTheme.shapes.large,
        color = colours.surfaceContainerHighest,
        contentColor = colours.onSurface,
    ) {
        Box {
            Row(
                modifier = Modifier.heightIn(min = CARD_HEIGHT).padding(start = 8.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = CARD_HEIGHT)
                        .clickable(role = Role.Button, onClick = onOpen)
                        .clearAndSetSemantics {
                            contentDescription = open
                            role = Role.Button
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.gap),
                ) {
                    AlbumArt(state.artworkUri, size = COVER)
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodySmall,
                            color = colours.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(onClick = onTogglePlay, modifier = Modifier.size(Touch.target)) {
                    Icon(
                        painter = painterResource(
                            if (state.showPause) CoreUiR.drawable.ic_pause_filled else CoreUiR.drawable.ic_play_filled,
                        ),
                        contentDescription = stringResource(
                            if (state.showPause) CoreUiR.string.action_pause else CoreUiR.string.action_play,
                        ),
                        modifier = Modifier.size(IconSize.action),
                    )
                }
            }
            ProgressLine(part, state.isBuffering, Modifier.align(Alignment.BottomStart))
        }
    }
}

/** The line at the foot of the card: how far the song is. It only shows, it does not seek. */
@Composable
private fun ProgressLine(part: Float, buffering: Boolean, modifier: Modifier = Modifier) {
    val colours = MaterialTheme.colorScheme
    // While the player waits for data the line runs, so the card does not look stuck.
    if (buffering && LocalBufferPulse.current) {
        LinearProgressIndicator(
            modifier = modifier.fillMaxWidth().height(LINE).clearAndSetSemantics {},
            color = colours.primary,
            trackColor = colours.surfaceContainerHighest,
        )
    } else {
        Box(modifier.fillMaxWidth(part).height(LINE).background(colours.primary).clearAndSetSemantics {})
    }
}

/**
 * Whether the line runs while buffering. A picture test turns it off, as an animation that never ends keeps
 * a Compose test from going idle.
 */
@Suppress("CompositionLocalAllowlist")
internal val LocalBufferPulse = staticCompositionLocalOf { true }

private val CARD_HEIGHT = 64.dp
private val COVER = 48.dp
private val LINE = 2.dp
