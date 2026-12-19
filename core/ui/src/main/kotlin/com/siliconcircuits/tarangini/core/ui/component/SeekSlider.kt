/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp

/**
 * The seek bar of a song: a line with a round handle. A touch anywhere jumps there and a drag
 * follows the finger; the player is told only when the finger lifts, as a seek for every step of a
 * drag would make the sound stutter. After the lift the handle stays at the place that was set until
 * the player reports a new place.
 *
 * @param song what song the bar is for. A new value starts the bar afresh, so a next song of the same
 *   length does not keep the handle of the one before
 * @param label the name of the bar for a screen reader
 * @param placeText what a screen reader says for the place, such as "1:05 of 3:05"
 * @param onSeek jumps to a place in the item, in milliseconds
 * @param thick true for car mode: a thicker line and a touch area of 96 dp
 * @param bufferedMs how far into the song the player has loaded. The line shows it as a lighter part between
 *   the handle and the loaded end, so a person sees how far a song can play before it has to wait
 */
@OptIn(ExperimentalMaterial3Api::class) // The slider with its own handle and line is still marked experimental.
@Composable
fun SeekSlider(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    label: String,
    placeText: String,
    modifier: Modifier = Modifier,
    thick: Boolean = false,
    song: Any? = null,
    bufferedMs: Long = 0,
) {
    val length = durationMs.coerceAtLeast(1L).toFloat()
    val place = positionMs.toFloat().coerceIn(0f, length)
    val state = remember(song, length) { SliderState(place, trackRange = 0f..length) }
    // The handle follows the place of the player only when that place changes. A seek takes a moment, and
    // until the player reports the new place the handle stays where the finger let go.
    val reported = remember(song, length) { Reported(place) }
    // A place reported during a drag is noted and not shown, or the lift would pull the handle to it.
    SideEffect {
        if (place != reported.place) {
            reported.place = place
            if (!state.isDragging) state.value = place
        }
    }
    val seek by rememberUpdatedState(onSeek)
    val handle = if (thick) THICK_HANDLE else HANDLE
    val line = if (thick) THICK_LINE else LINE
    val touch = if (thick) THICK_TOUCH else TOUCH
    val colours = MaterialTheme.colorScheme
    Slider(
        state = state,
        onValueChange = { state.value = it },
        // A tap moves the state without a call to onValueChange, so the place is read from the state.
        onValueChangeFinished = { seek(state.value.toLong()) },
        modifier = modifier.semantics {
            contentDescription = label
            stateDescription = placeText
        },
        thumb = {
            // The box is as high as the touch area, so the whole slider is that high.
            Box(Modifier.size(width = handle, height = touch), contentAlignment = Alignment.Center) {
                Box(Modifier.size(handle).background(colours.primary, CircleShape))
            }
        },
        track = { slider ->
            Box(Modifier.fillMaxWidth().height(line).clip(CircleShape).background(colours.primaryContainer)) {
                val loaded = (bufferedMs.toFloat() / length).coerceIn(0f, 1f)
                Box(
                    Modifier.fillMaxWidth(
                        loaded,
                    ).fillMaxHeight().background(colours.primary.copy(alpha = LOADED_ALPHA)),
                )
                Box(Modifier.fillMaxWidth(slider.coercedValueAsFraction).fillMaxHeight().background(colours.primary))
            }
        },
    )
}

/** The last place of the player that the handle followed. */
private class Reported(var place: Float)

// The loaded part is the accent at this strength: clear against the plain line, and below the played part.
private const val LOADED_ALPHA = 0.35f
private val HANDLE = 20.dp
private val LINE = 4.dp
private val TOUCH = 48.dp
private val THICK_HANDLE = 24.dp
private val THICK_LINE = 8.dp
private val THICK_TOUCH = 96.dp
