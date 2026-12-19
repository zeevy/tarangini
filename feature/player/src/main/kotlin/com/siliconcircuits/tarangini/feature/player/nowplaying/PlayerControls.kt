/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.player.nowplaying

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.siliconcircuits.tarangini.core.domain.model.RepeatMode
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.core.ui.component.SeekSlider
import com.siliconcircuits.tarangini.core.ui.component.formatDuration
import com.siliconcircuits.tarangini.core.ui.theme.IconSize
import com.siliconcircuits.tarangini.core.ui.theme.Radii
import com.siliconcircuits.tarangini.core.ui.theme.Touch
import com.siliconcircuits.tarangini.feature.player.R

/**
 * The seek slider with the time played and the length under it. A live stream has no length, so it
 * shows nothing.
 */
@Composable
internal fun SeekRow(state: NowPlayingUiState, actions: NowPlayingActions, modifier: Modifier = Modifier) {
    val length = state.durationMs
    // A live item has no length and nothing to seek: the word "Live" over the title says so.
    if (length == null) return
    val colour = MaterialTheme.colorScheme.onSurfaceVariant
    // After an error the place is not trusted: it shows 0:00, as the start of the song.
    val position = if (state.error != null) 0L else state.positionMs
    val played = formatDuration(position).ifEmpty { ZERO }
    val total = formatDuration(length).ifEmpty { ZERO }
    Column(modifier.fillMaxWidth()) {
        SeekSlider(
            positionMs = position,
            durationMs = length,
            onSeek = actions.onSeek,
            label = stringResource(R.string.now_playing_position),
            placeText = stringResource(R.string.now_playing_position_state, played, total),
            modifier = Modifier.fillMaxWidth(),
            song = state.songId to state.place,
            bufferedMs = state.bufferedMs,
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(played, style = MaterialTheme.typography.labelMedium, color = colour, maxLines = 1, softWrap = false)
            Text(total, style = MaterialTheme.typography.labelMedium, color = colour, maxLines = 1, softWrap = false)
        }
    }
}

/**
 * Shuffle, Previous, Play or Pause, Next and Repeat. Play is a filled square with round corners, 56 dp,
 * or 80 dp when [large]. A live stream has no order and no end, so Shuffle and Repeat are left out
 * and keep only their room.
 */
@Composable
internal fun ControlRow(
    state: NowPlayingUiState,
    actions: NowPlayingActions,
    modifier: Modifier = Modifier,
    large: Boolean = false,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (state.isLive) {
            Box(Modifier.size(Touch.target))
        } else {
            ModeKey(
                icon = CoreUiR.drawable.ic_shuffle,
                label = stringResource(R.string.now_playing_shuffle),
                on = state.shuffle,
                onToggle = actions.onToggleShuffle,
            )
        }
        StepKey(CoreUiR.drawable.ic_prev_filled, stringResource(R.string.player_previous), actions.onPrevious)
        PlayKey(
            showPause = state.showPause,
            onToggle = actions.onTogglePlay,
            size = if (large) LARGE_PLAY else PLAY,
            shape = RoundedCornerShape(if (large) Radii.bigPlay else Radii.panel),
        )
        StepKey(CoreUiR.drawable.ic_next_filled, stringResource(CoreUiR.string.action_next), actions.onNext)
        if (state.isLive) {
            Box(Modifier.size(Touch.target))
        } else {
            val one = state.repeat == RepeatMode.ONE
            ModeKey(
                icon = if (one) CoreUiR.drawable.ic_repeat_one else CoreUiR.drawable.ic_repeat,
                label = stringResource(
                    when (state.repeat) {
                        RepeatMode.OFF -> R.string.now_playing_repeat_off
                        RepeatMode.ALL -> R.string.now_playing_repeat_all
                        RepeatMode.ONE -> R.string.now_playing_repeat_one
                    },
                ),
                on = state.repeat != RepeatMode.OFF,
                onToggle = actions.onCycleRepeat,
            )
        }
    }
}

// Shuffle and Repeat: a switch. When it is on, a round ground of the secondary container sits behind the icon,
// as behind the current tab, so the state does not rest on a colour change alone.
@Composable
private fun ModeKey(icon: Int, label: String, on: Boolean, onToggle: () -> Unit) {
    val colours = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(Touch.target)
            .clip(CircleShape)
            .background(modeKeyGround(on, colours))
            .toggleable(value = on, role = Role.Switch, onValueChange = { onToggle() })
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(IconSize.action),
            tint = modeKeyIcon(on, colours),
        )
    }
}

/** The round ground of a Shuffle or Repeat key: the secondary container when it is on, else none. */
internal fun modeKeyGround(on: Boolean, colours: ColorScheme): Color =
    if (on) colours.secondaryContainer else Color.Transparent

/** The icon of a Shuffle or Repeat key: it reads on the ground when on. */
internal fun modeKeyIcon(on: Boolean, colours: ColorScheme): Color =
    if (on) colours.onSecondaryContainer else colours.onSurfaceVariant

@Composable
private fun StepKey(icon: Int, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(Touch.target)) {
        Icon(painterResource(icon), contentDescription = label, modifier = Modifier.size(IconSize.action))
    }
}

/** The play or pause button: filled with the main colour, with round corners of [shape]. */
@Composable
internal fun PlayKey(
    showPause: Boolean,
    onToggle: () -> Unit,
    size: Dp,
    shape: androidx.compose.ui.graphics.Shape,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(if (showPause) CoreUiR.string.action_pause else CoreUiR.string.action_play)
    Surface(
        onClick = onToggle,
        modifier = modifier.size(size).semantics {
            contentDescription = label
            role = Role.Button
        },
        shape = shape,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(
                    if (showPause) CoreUiR.drawable.ic_pause_filled else CoreUiR.drawable.ic_play_filled,
                ),
                contentDescription = null,
                modifier = Modifier.size(IconSize.action),
            )
        }
    }
}

/** The heart of a song, filled when it is liked. Its name says what a tap does. */
@Composable
internal fun HeartButton(on: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val label = stringResource(if (on) CoreUiR.string.song_remove_favourite else CoreUiR.string.song_add_favourite)
    val colours = MaterialTheme.colorScheme
    IconButton(onClick = onToggle, modifier = modifier.size(Touch.target)) {
        Icon(
            painter = painterResource(if (on) CoreUiR.drawable.ic_favourite_filled else CoreUiR.drawable.ic_favourite),
            contentDescription = label,
            modifier = Modifier.size(IconSize.action),
            tint = if (on) colours.primary else colours.onSurfaceVariant,
        )
    }
}

private val PLAY = 56.dp
private val LARGE_PLAY = 80.dp

// The shared format leaves a zero out, which is right for a length that is not known. A place is never unknown.
internal const val ZERO = "0:00"
