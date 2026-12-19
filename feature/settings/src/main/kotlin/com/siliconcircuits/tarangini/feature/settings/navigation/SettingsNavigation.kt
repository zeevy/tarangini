/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.settings.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.siliconcircuits.tarangini.feature.settings.R
import com.siliconcircuits.tarangini.feature.settings.SettingsPage
import com.siliconcircuits.tarangini.feature.settings.SettingsScreen

/** Opens the home of Settings. */
fun NavController.navigateToSettings() {
    navigate(SettingsRoute) { launchSingleTop = true }
}

/** Opens one page of Settings on top of the home. */
fun NavController.navigateToSettingsPage(page: SettingsPage) {
    navigate(SettingsPageRoute(page.name)) { launchSingleTop = true }
}

/**
 * The home of Settings and its pages. [content] gets the page to show, or null for the home.
 */
fun NavGraphBuilder.settingsScreen(onBackClick: () -> Unit, content: @Composable (SettingsPage?) -> Unit) {
    composable<SettingsRoute> {
        SettingsScreen(stringResource(R.string.settings_title), onBackClick) { content(null) }
    }
    composable<SettingsPageRoute> { entry ->
        val page = SettingsPage.valueOf(entry.toRoute<SettingsPageRoute>().page)
        SettingsScreen(stringResource(page.title), onBackClick) { content(page) }
    }
}
