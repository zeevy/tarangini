/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.siliconcircuits.tarangini.core.data.settings.SettingsKeys
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DefaultThemeSettingsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun TestScope.store(): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.newFile("settings.preferences_pb") }

    @Test
    fun `wallpaper colours are off at first, also when the old unused key says on`() = runTest {
        val store = store()
        store.edit { it[SettingsKeys.DYNAMIC_COLOR] = true }
        val first = DefaultThemeSettings(store).dynamicColour().first()

        DefaultThemeSettings(store).setDynamicColour(true)

        assertEquals(false, first)
        assertEquals(true, DefaultThemeSettings(store).dynamicColour().first())
    }

    @Test
    fun `full screen is off at first and a saved value is read back`() = runTest {
        val store = store()
        val first = DefaultThemeSettings(store).fullScreen().first()

        DefaultThemeSettings(store).setFullScreen(true)

        assertEquals(false, first)
        assertEquals(true, DefaultThemeSettings(store).fullScreen().first())
    }

    @Test
    fun `the saved names of the keys never change`() {
        assertEquals("display_colour", SettingsKeys.DISPLAY_COLOUR.name)
        assertEquals("dynamic_colour_on", SettingsKeys.DYNAMIC_COLOUR_ON.name)
        assertEquals("full_screen", SettingsKeys.FULL_SCREEN.name)
    }
}
