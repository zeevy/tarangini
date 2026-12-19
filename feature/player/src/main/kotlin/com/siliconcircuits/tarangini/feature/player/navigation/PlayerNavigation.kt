/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.player.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.siliconcircuits.tarangini.feature.player.carmode.CarModeScreen
import com.siliconcircuits.tarangini.feature.player.nowplaying.FullPlayerScreen
import com.siliconcircuits.tarangini.feature.player.nowplaying.NowPlayingScreen
import com.siliconcircuits.tarangini.feature.player.nowplaying.PlayerTargets

/**
 * True on the player tab, on the full player and in car mode. They show the current item with its
 * controls, so the mini player would be a second copy there.
 */
fun NavDestination.isPlayerScreen(): Boolean =
    hasRoute<NowPlayingRoute>() || hasRoute<FullPlayerRoute>() || hasRoute<CarModeRoute>()

/**
 * The player tab. The app hands in [player], which shows [PlayerTab], and [fullPlayer], which shows
 * [FullPlayer]; [carMode] shows [CarMode]. A test of the app shell hands in a stand-in, as the real
 * screens need Hilt.
 * [targets] lead to the screens of other features.
 */
fun NavGraphBuilder.playerScreen(
    targets: PlayerTargets,
    fullPlayer: @Composable (PlayerTargets) -> Unit = {},
    carMode: @Composable () -> Unit = {},
    player: @Composable (PlayerTargets) -> Unit,
) {
    composable<NowPlayingRoute> { player(targets) }
    composable<FullPlayerRoute> { fullPlayer(targets) }
    composable<CarModeRoute> { carMode() }
}

/** Car mode, a screen of big keys for a phone on a mount. [onClose] leaves it. */
@Composable
fun CarMode(onClose: () -> Unit, modifier: Modifier = Modifier) {
    CarModeScreen(onClose, modifier)
}

/** Opens car mode on top of the full player or the player tab. */
fun NavController.navigateToCarMode() {
    navigate(CarModeRoute) { launchSingleTop = true }
}

/** The full player. [onClose] leaves it, back to where it was opened. */
@Composable
fun FullPlayer(targets: PlayerTargets, onClose: () -> Unit, modifier: Modifier = Modifier) {
    FullPlayerScreen(onClose, targets, modifier)
}

/** Opens the full player. */
fun NavController.navigateToFullPlayer() {
    navigate(FullPlayerRoute) { launchSingleTop = true }
}

/** The player: the tab itself, and the pane beside the other tabs on a wide window. */
@Composable
fun PlayerTab(targets: PlayerTargets, modifier: Modifier = Modifier) {
    NowPlayingScreen(targets, modifier)
}
