/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.settings.navigation

import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import com.siliconcircuits.tarangini.feature.settings.SettingsPage
import kotlinx.serialization.Serializable

/** The Settings screen. It opens on top of a tab and has no tab of its own. */
@Serializable
data object SettingsRoute

/** A page of Settings, such as Library or Appearance. It opens from a row of the Settings home. */
@Serializable
data class SettingsPageRoute(val page: String)

/** True on Settings, its pages and the screens it opens, where the mini player is not shown. */
fun NavDestination.isSettingsScreen(): Boolean =
    hasRoute<SettingsRoute>() || hasRoute<SettingsPageRoute>() || hasRoute<LicencesRoute>()
