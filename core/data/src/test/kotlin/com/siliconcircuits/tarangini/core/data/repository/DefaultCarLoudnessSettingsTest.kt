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
import com.siliconcircuits.tarangini.core.domain.audio.CarLoudness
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
class DefaultCarLoudnessSettingsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun TestScope.store(): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.newFile("settings.preferences_pb") }

    @Test
    fun `the car is at Normal at first, and a new pick is read back by a new store reader`() = runTest {
        val store = store()
        val first = DefaultCarLoudnessSettings(store).carLoudness().first()

        DefaultCarLoudnessSettings(store).setCarLoudness(CarLoudness.LOUDEST)

        assertEquals(CarLoudness.NORMAL, first)
        assertEquals(CarLoudness.LOUDEST, DefaultCarLoudnessSettings(store).carLoudness().first())
    }

    @Test
    fun `a saved name that is not known counts as Normal`() = runTest {
        val store = store()
        store.edit { it[SettingsKeys.CAR_LOUDNESS] = "DEAFENING" }

        assertEquals(CarLoudness.NORMAL, DefaultCarLoudnessSettings(store).carLoudness().first())
    }
}
