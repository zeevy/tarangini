/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry

/*
 * Screen changes follow the Material 3 motion patterns. A move between two tabs is a fade through:
 * the old tab fades out quickly, then the new one fades in while it grows from 92 %. A move deeper
 * (an album, Search, Settings) is a shared axis on X: both screens slide 30 dp the same way while one
 * fades out and the other in, and Back runs it the other way. While a back gesture is held, the screen
 * that leaves shrinks to 90 % and fades, so the gesture shows where it leads before it is let go.
 */

/** The motion of the screen that comes in, as [TaranginiNavHost] hands it to the nav host. */
internal fun ScreenMotion.enter(scope: AnimatedContentTransitionScope<NavBackStackEntry>): EnterTransition =
    if (scope.isTabSwitch()) fadeThroughIn() else axisIn(forward = true)

/** The motion of the screen that goes away when a screen opens. */
internal fun ScreenMotion.exit(scope: AnimatedContentTransitionScope<NavBackStackEntry>): ExitTransition =
    if (scope.isTabSwitch()) fadeThroughOut() else axisOut(forward = true)

/** The motion of the screen that Back returns to. */
internal fun ScreenMotion.popEnter(scope: AnimatedContentTransitionScope<NavBackStackEntry>): EnterTransition =
    if (scope.isTabSwitch()) fadeThroughIn() else axisIn(forward = false)

/** The motion of the screen that Back closes: it shrinks and fades, which a back gesture follows. */
internal fun ScreenMotion.popExit(scope: AnimatedContentTransitionScope<NavBackStackEntry>): ExitTransition =
    if (scope.isTabSwitch()) {
        fadeThroughOut()
    } else {
        scaleOut(tween(AXIS_MS, easing = Accelerate), targetScale = BACK_SCALE) +
            fadeOut(tween(AXIS_MS, easing = Accelerate))
    }

/** The sizes of the motion, worked out once for the density of the screen. */
internal class ScreenMotion(density: Density) {
    private val shift = with(density) { 30.dp.roundToPx() }

    fun axisIn(forward: Boolean): EnterTransition =
        slideInHorizontally(tween(AXIS_MS, easing = Decelerate)) { if (forward) shift else -shift } +
            fadeIn(tween(AXIS_FADE_MS, delayMillis = AXIS_MS - AXIS_FADE_MS, easing = Decelerate))

    fun axisOut(forward: Boolean): ExitTransition =
        slideOutHorizontally(tween(AXIS_MS, easing = Accelerate)) { if (forward) -shift else shift } +
            fadeOut(tween(AXIS_FADE_MS, easing = Accelerate))

    fun fadeThroughIn(): EnterTransition = fadeIn(tween(FADE_IN_MS, delayMillis = FADE_OUT_MS, easing = Decelerate)) +
        scaleIn(tween(FADE_IN_MS, delayMillis = FADE_OUT_MS, easing = Decelerate), initialScale = THROUGH_SCALE)

    fun fadeThroughOut(): ExitTransition = fadeOut(tween(FADE_OUT_MS, easing = Accelerate))
}

/** True when the move is between two tabs; a screen inside a tab, or one outside all tabs, is not. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.isTabSwitch(): Boolean {
    val from = initialState.destination.topLevelDestination()
    val to = targetState.destination.topLevelDestination()
    return from != null && to != null && from != to
}

// Material 3 emphasized easing: a fast start that settles slowly for what comes in, the other way for what goes.
private val Decelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
private val Accelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
private const val AXIS_MS = 300
private const val AXIS_FADE_MS = 210
private const val FADE_OUT_MS = 90
private const val FADE_IN_MS = 210
private const val THROUGH_SCALE = 0.92f
private const val BACK_SCALE = 0.9f
