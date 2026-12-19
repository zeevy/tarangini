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
class DefaultFadeSettingsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun TestScope.store(): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.newFile("settings.preferences_pb") }

    @Test
    fun `the fade is 2 seconds at first, and a new time is read back by a new store reader`() = runTest {
        val store = store()
        val first = DefaultFadeSettings(store).fadeMs().first()

        DefaultFadeSettings(store).setFadeMs(500)

        assertEquals(2_000, first)
        assertEquals(500, DefaultFadeSettings(store).fadeMs().first())
    }

    @Test
    fun `a time out of range is kept between off and 10 seconds`() = runTest {
        val store = store()
        store.edit { it[SettingsKeys.FADE_MS] = -5 }
        val below = DefaultFadeSettings(store).fadeMs().first()

        DefaultFadeSettings(store).setFadeMs(60_000)

        assertEquals(0, below)
        assertEquals(10_000, DefaultFadeSettings(store).fadeMs().first())
    }
}
