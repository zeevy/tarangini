/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.player.carmode

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.core.ui.component.AlbumArt
import com.siliconcircuits.tarangini.core.ui.component.SeekSlider
import com.siliconcircuits.tarangini.core.ui.component.formatDuration
import com.siliconcircuits.tarangini.core.ui.theme.IconSize
import com.siliconcircuits.tarangini.core.ui.theme.Radii
import com.siliconcircuits.tarangini.feature.player.R
import com.siliconcircuits.tarangini.feature.player.nowplaying.NowPlayingActions
import com.siliconcircuits.tarangini.feature.player.nowplaying.NowPlayingUiState
import com.siliconcircuits.tarangini.feature.player.nowplaying.ZERO

/** The top line: the Exit button and the name of the screen. */
@Composable
internal fun CarHeader(onClose: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // Every button of car mode is 96 dp or more, so it can be hit while the car moves.
        IconButton(onClick = onClose, modifier = Modifier.size(CLOSE_TARGET)) {
            Icon(
                painter = painterResource(CoreUiR.drawable.ic_close),
                contentDescription = stringResource(R.string.car_mode_exit),
                modifier = Modifier.size(IconSize.emptyState),
            )
        }
        Text(
            text = stringResource(R.string.player_car_mode),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The cover with the title, the artist and the album in big type, then the thick slider with the times. */
@Composable
internal fun CarSong(state: NowPlayingUiState?, onSeek: (Long) -> Unit, modifier: Modifier = Modifier) {
    val colours = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            AlbumArt(
                artworkUri = state?.artworkUri,
                size = COVER,
                modifier = Modifier.clip(MaterialTheme.shapes.large),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = state?.title ?: stringResource(R.string.player_nothing),
                    style = MaterialTheme.typography.displaySmall,
                    color = colours.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                state?.artist?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.titleLarge,
                        color = colours.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                state?.album?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colours.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        val length = state?.durationMs
        if (state != null && length != null) {
            val played = formatDuration(state.positionMs).ifEmpty { ZERO }
            val total = formatDuration(length).ifEmpty { ZERO }
            SeekSlider(
                positionMs = state.positionMs,
                durationMs = length,
                onSeek = onSeek,
                label = stringResource(R.string.now_playing_position),
                placeText = stringResource(R.string.now_playing_position_state, played, total),
                modifier = Modifier.fillMaxWidth(),
                thick = true,
                song = state.songId to state.place,
                bufferedMs = state.bufferedMs,
            )
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    played,
                    style = MaterialTheme.typography.titleSmall,
                    color = colours.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    total,
                    style = MaterialTheme.typography.titleSmall,
                    color = colours.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/**
 * Previous, Play or Pause, Next. Previous and Next are 96 dp round keys; Play fills the room that is
 * left, from 96 to 112 dp, so the row always fits the width.
 */
@Composable
internal fun CarKeys(state: NowPlayingUiState?, actions: NowPlayingActions, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val play = (maxWidth - SIDE_KEY * 2 - MIN_GAP * 2).coerceIn(SIDE_KEY, PLAY_KEY)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CarKey(CoreUiR.drawable.ic_prev_filled, stringResource(R.string.player_previous), actions.onPrevious)
            CarPlayKey(state?.showPause == true, actions.onTogglePlay, play)
            CarKey(CoreUiR.drawable.ic_next_filled, stringResource(CoreUiR.string.action_next), actions.onNext)
        }
    }
}

@Composable
private fun CarKey(icon: Int, label: String, onClick: () -> Unit) {
    KeyBox(onClick, label, SIDE_KEY, CircleShape, MaterialTheme.colorScheme.surfaceContainerHighest, 0.dp) {
        Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(KEY_ICON))
    }
}

@Composable
private fun CarPlayKey(showPause: Boolean, onToggle: () -> Unit, size: Dp) {
    val label = stringResource(if (showPause) CoreUiR.string.action_pause else CoreUiR.string.action_play)
    KeyBox(
        onClick = onToggle,
        label = label,
        size = size,
        shape = RoundedCornerShape(Radii.sheet),
        colour = MaterialTheme.colorScheme.primaryContainer,
        elevation = 6.dp,
    ) {
        Icon(
            painter = painterResource(
                if (showPause) CoreUiR.drawable.ic_pause_filled else CoreUiR.drawable.ic_play_filled,
            ),
            contentDescription = null,
            modifier = Modifier.size(PLAY_ICON),
        )
    }
}

@Composable
private fun KeyBox(
    onClick: () -> Unit,
    label: String,
    size: Dp,
    shape: Shape,
    colour: Color,
    elevation: Dp,
    icon: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(size).semantics {
            contentDescription = label
            role = Role.Button
        },
        shape = shape,
        color = colour,
        contentColor = MaterialTheme.colorScheme.contentColorFor(colour),
        shadowElevation = elevation,
    ) {
        Box(contentAlignment = Alignment.Center) { icon() }
    }
}

/**
 * The Like and Shuffle buttons, 96 dp high. A song that is not in the library cannot be liked, so
 * Shuffle then has the row to itself.
 */
@Composable
internal fun CarOptions(state: NowPlayingUiState?, actions: NowPlayingActions, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        state?.isFavourite?.let { liked ->
            OptionButton(
                text = stringResource(if (liked) R.string.car_mode_liked else R.string.car_mode_like),
                icon = if (liked) CoreUiR.drawable.ic_favourite_filled else CoreUiR.drawable.ic_favourite,
                on = liked,
                onToggle = actions.onToggleFavourite,
                modifier = Modifier.weight(1f),
            )
        }
        OptionButton(
            text = stringResource(R.string.car_mode_shuffle),
            icon = CoreUiR.drawable.ic_shuffle,
            on = state?.shuffle == true,
            onToggle = actions.onToggleShuffle,
            modifier = Modifier.weight(1f),
        )
    }
}

// A button that is on has the quiet fill of the selection; one that is off has only an edge.
@Composable
private fun OptionButton(text: String, icon: Int, on: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val colours = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .height(OPTION_HEIGHT)
            .toggleable(value = on, role = Role.Switch, onValueChange = { onToggle() }),
        shape = CircleShape,
        color = if (on) colours.secondaryContainer else Color.Transparent,
        contentColor = if (on) colours.onSecondaryContainer else colours.onSurface,
        border = if (on) null else BorderStroke(1.dp, colours.outline),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(IconSize.action))
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private val CLOSE_TARGET = 96.dp
private val COVER = 120.dp
private val SIDE_KEY = 96.dp
private val PLAY_KEY = 112.dp
private val MIN_GAP = 4.dp
private val OPTION_HEIGHT = 96.dp
private val KEY_ICON = 40.dp
private val PLAY_ICON = 48.dp
