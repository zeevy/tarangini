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
import com.siliconcircuits.tarangini.core.domain.playback.PlayCountTime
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
class DefaultPlayCountSettingsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun TestScope.store(): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.newFile("settings.preferences_pb") }

    @Test
    fun `a song counts after 30 seconds at first, and a new pick is read back by a new store reader`() = runTest {
        val store = store()
        val first = DefaultPlayCountSettings(store).playCountTime().first()

        DefaultPlayCountSettings(store).setPlayCountTime(PlayCountTime.FULL)

        assertEquals(PlayCountTime.SECONDS_30, first)
        assertEquals(PlayCountTime.FULL, DefaultPlayCountSettings(store).playCountTime().first())
    }

    @Test
    fun `a saved name that is not known counts as 30 seconds`() = runTest {
        val store = store()
        store.edit { it[SettingsKeys.PLAY_COUNT_TIME] = "HOURS_2" }

        assertEquals(PlayCountTime.SECONDS_30, DefaultPlayCountSettings(store).playCountTime().first())
    }
}
