/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.player.nowplaying

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.siliconcircuits.tarangini.core.domain.model.SleepState
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.core.ui.component.AddToPlaylistDialog
import com.siliconcircuits.tarangini.core.ui.component.ChoiceDialog
import com.siliconcircuits.tarangini.core.ui.component.ChoiceOption
import com.siliconcircuits.tarangini.core.ui.component.PlaylistPick
import com.siliconcircuits.tarangini.core.ui.component.WideDialog
import com.siliconcircuits.tarangini.core.ui.component.dialogWidth
import com.siliconcircuits.tarangini.core.ui.component.formatDuration
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.feature.player.R
import com.siliconcircuits.tarangini.feature.player.lyrics.LyricsDialog

/** One line to pick in a dialog. */
private class Choice(val label: String, val isPicked: Boolean = false, val onPick: () -> Unit)

/**
 * The More menu of the full player: the lyrics, add the song to a playlist, the speed, the sleep timer
 * and Car mode. The lines of the speed and the timer say what is set. A live stream has no speed
 * to set, and an item that is no song of the library cannot go into a playlist. With nothing
 * loaded only Car mode is there. [anchor] draws the button that opens the menu.
 */
@Composable
internal fun PlaybackOptionsMenu(
    state: NowPlayingUiState?,
    actions: PlaybackOptionActions,
    playlists: PlaylistPick?,
    modifier: Modifier = Modifier,
    lyrics: String? = null,
    anchor: @Composable (open: () -> Unit) -> Unit,
) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    var asking by rememberSaveable { mutableStateOf<String?>(null) }
    // A new song takes the lyrics away. The open lyrics then close for good, and do not come back
    // by themselves when a later song has lyrics.
    LaunchedEffect(lyrics == null) { if (lyrics == null && asking == LYRICS) asking = null }
    Box(modifier) {
        anchor { isOpen = true }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            if (state != null) {
                PlaybackLines(state, playlists, lyrics) { line ->
                    isOpen = false
                    asking = line
                }
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.player_car_mode)) },
                onClick = {
                    isOpen = false
                    actions.onOpenCarMode()
                },
            )
        }
        // The dialogs open in a window of their own; they sit in the box so the menu emits one thing.
        if (state != null) PlaybackDialog(asking, state, actions, playlists, lyrics) { asking = null }
    }
}

/** The lines of the menu that belong to the item that plays. A pick closes the menu and opens [onAsk]. */
@Composable
private fun ColumnScope.PlaybackLines(
    state: NowPlayingUiState,
    playlists: PlaylistPick?,
    lyrics: String?,
    onAsk: (String) -> Unit,
) {
    // Only a song with lyrics in its tags has this line.
    if (lyrics != null) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.now_playing_lyrics)) },
            onClick = { onAsk(LYRICS) },
        )
    }
    if (state.songId != null && playlists != null) {
        DropdownMenuItem(
            text = { Text(stringResource(CoreUiR.string.song_add_to_playlist)) },
            onClick = { onAsk(PLAYLIST) },
        )
    }
    if (!state.isLive) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.now_playing_speed, speedText(state.speed))) },
            onClick = { onAsk(SPEED) },
        )
    }
    DropdownMenuItem(
        text = { Text(sleepText(state.sleep)) },
        onClick = { onAsk(SLEEP) },
    )
}

/** The dialog the menu opened, if any. */
@Composable
private fun PlaybackDialog(
    asking: String?,
    state: NowPlayingUiState,
    actions: PlaybackOptionActions,
    playlists: PlaylistPick?,
    lyrics: String?,
    onDone: () -> Unit,
) {
    when (asking) {
        LYRICS -> if (lyrics != null) LyricsDialog(lyrics, state.title, onDone)

        PLAYLIST -> if (state.songId != null && playlists != null) {
            AddToPlaylistDialog(playlists, state.songId, onDone)
        }

        SPEED -> ChoicesDialog(
            stringResource(R.string.now_playing_speed_title),
            speedChoices(state.speed, actions),
            onDone,
        )

        SLEEP -> ChoicesDialog(stringResource(R.string.now_playing_sleep), sleepChoices(state.sleep, actions), onDone)
    }
}

@Composable
private fun speedChoices(now: Float, actions: PlaybackOptionActions): List<Choice> = SPEEDS.map { speed ->
    Choice(speedText(speed), isPicked = speed == now) { actions.onSetSpeed(speed) }
}

@Composable
private fun sleepChoices(now: SleepState, actions: PlaybackOptionActions): List<Choice> {
    val times = SLEEP_MINUTES.map { minutes ->
        Choice(stringResource(R.string.now_playing_sleep_minutes, minutes)) { actions.onSleepAfter(minutes) }
    }
    val atEnd =
        Choice(stringResource(R.string.now_playing_sleep_end), now == SleepState.EndOfTrack, actions.onSleepAtEnd)
    val off = Choice(stringResource(R.string.now_playing_sleep_off), onPick = actions.onCancelSleep)
    return times + atEnd + listOfNotNull(off.takeIf { now != SleepState.Off })
}

@Composable
private fun speedText(speed: Float): String =
    stringResource(R.string.now_playing_speed_value, speed.toString().removeSuffix(".0"))

@Composable
private fun sleepText(sleep: SleepState): String = when (sleep) {
    SleepState.Off -> stringResource(R.string.now_playing_sleep)
    is SleepState.Timed -> stringResource(R.string.now_playing_sleep_in, formatDuration(sleep.leftMs))
    SleepState.EndOfTrack -> stringResource(R.string.now_playing_sleep_at_end)
}

/** A short list to pick one line from, in the shared choice dialog. A pick closes the dialog. */
@Composable
private fun ChoicesDialog(title: String, choices: List<Choice>, onDismiss: () -> Unit) {
    ChoiceDialog(
        title = title,
        options = choices.mapIndexed { index, choice -> ChoiceOption(index, choice.label) },
        selected = choices.indexOfFirst { it.isPicked }.takeIf { it >= 0 },
        onPick = { choices[it].onPick() },
        onDismiss = onDismiss,
    )
}

private const val LYRICS = "lyrics"
private const val PLAYLIST = "playlist"
private const val SPEED = "speed"
private const val SLEEP = "sleep"
private val SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)
private val SLEEP_MINUTES = listOf(15, 30, 45, 60)
