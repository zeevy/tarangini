/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.player.carmode

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.siliconcircuits.tarangini.feature.player.nowplaying.NowPlayingActions
import com.siliconcircuits.tarangini.feature.player.nowplaying.NowPlayingUiState
import com.siliconcircuits.tarangini.feature.player.nowplaying.NowPlayingViewModel

/**
 * Car mode: the song, big keys and nothing else, for a phone on a mount. It keeps the screen on and
 * hides the system bars while it shows. Back and the Exit button call [onClose].
 */
@Composable
internal fun CarModeScreen(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NowPlayingViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CarModeContent(
        state = state,
        actions = NowPlayingActions(
            onTogglePlay = viewModel::togglePlay,
            onNext = viewModel::next,
            onPrevious = viewModel::previous,
            onSeek = viewModel::seekTo,
            onToggleShuffle = viewModel::toggleShuffle,
            onCycleRepeat = viewModel::cycleRepeat,
            onToggleFavourite = viewModel::toggleFavourite,
        ),
        onClose = onClose,
        modifier = modifier,
    )
}

/**
 * Car mode as it is drawn, with no view model, so tests can show every state. In a window wider than
 * high the song is on the left and the keys are on the right.
 */
@Composable
internal fun CarModeContent(
    state: NowPlayingUiState?,
    actions: NowPlayingActions,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CarModeWindow()
    BackHandler(onBack = onClose)
    val ground = MaterialTheme.colorScheme.surfaceContainer
    // Car mode is read at a glance, so its text does not grow past 1.3 times; the column scrolls instead.
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(MAX_FONT_SCALE)),
    ) {
        CarModeBody(state, actions, onClose, ground, modifier)
    }
}

@Composable
private fun CarModeBody(
    state: NowPlayingUiState?,
    actions: NowPlayingActions,
    onClose: () -> Unit,
    ground: Color,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ground)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        if (maxWidth > maxHeight) {
            SideBySide(state, actions, onClose)
        } else {
            Stacked(state, actions, onClose, maxHeight)
        }
    }
}

/** The song on the left and the keys on the right, for a phone on its side. */
@Composable
private fun SideBySide(state: NowPlayingUiState?, actions: NowPlayingActions, onClose: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = EDGE, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CarHeader(onClose)
            CarSong(state, actions.onSeek)
        }
        Column(
            modifier = Modifier.weight(1f).fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        ) {
            CarKeys(state, actions)
            CarOptions(state, actions)
        }
    }
}

/** The song on top and the keys under it, for a phone held upright. It scrolls when the font is large. */
@Composable
private fun Stacked(
    state: NowPlayingUiState?,
    actions: NowPlayingActions,
    onClose: () -> Unit,
    height: androidx.compose.ui.unit.Dp,
) {
    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .fillMaxWidth()
            .heightIn(min = height)
            .padding(horizontal = EDGE, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CarHeader(onClose)
        CarSong(state, actions.onSeek)
        // The keys and the Like and Shuffle row stay together in the room under the card, as one group.
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        ) {
            CarKeys(state, actions)
            CarOptions(state, actions)
        }
    }
}

private val EDGE = 12.dp
private const val MAX_FONT_SCALE = 1.3f
