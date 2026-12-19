/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.navigation

import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph
import androidx.navigation.NavGraph.Companion.findStartDestination

/**
 * Switches to the tab [destination]. The tab that is left keeps its screens
 * and their state, and gets them back when the user returns to it. Only one
 * tab is on the back stack at a time, so Back from the first screen of any
 * tab leaves the app. Choosing the tab that is already open goes back to the
 * first screen of that tab, from any screen inside it.
 */
internal fun NavController.navigateToTopLevel(destination: TopLevelDestination) {
    val open = currentDestination?.hierarchy?.firstOrNull { it.hasRoute(destination.route::class) }
    if (open != null) {
        if (open is NavGraph) popBackStack(open.findStartDestination().id, inclusive = false)
        return
    }
    navigate(destination.route) {
        popUpTo(graph.id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** The tab this destination belongs to, or null when it is not inside a tab. */
internal fun NavDestination.topLevelDestination(): TopLevelDestination? =
    TopLevelDestination.entries.firstOrNull { tab -> hierarchy.any { it.hasRoute(tab.route::class) } }
