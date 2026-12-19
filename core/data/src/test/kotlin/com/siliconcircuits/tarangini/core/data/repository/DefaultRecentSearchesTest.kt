/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.siliconcircuits.tarangini.core.data.settings.SettingsKeys
import com.siliconcircuits.tarangini.core.domain.search.RecentSearches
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
class DefaultRecentSearchesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun TestScope.store(): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.newFile("settings.preferences_pb") }

    @Test
    fun `the list is empty at first, and the newest search is first`() = runTest {
        val recent = DefaultRecentSearches(store())
        assertEquals(emptyList<String>(), recent.texts().first())

        recent.add("bhairavi")
        recent.add("Zakir Hussain")

        assertEquals(listOf("Zakir Hussain", "bhairavi"), recent.texts().first())
    }

    @Test
    fun `the same text in another case is kept once and moves to the front`() = runTest {
        val recent = DefaultRecentSearches(store())
        recent.add("thumri")
        recent.add("bhairavi")
        recent.add("THUMRI ")

        assertEquals(listOf("THUMRI", "bhairavi"), recent.texts().first())
    }

    @Test
    fun `at most ten are kept, and the oldest goes first`() = runTest {
        val recent = DefaultRecentSearches(store())
        (1..12).forEach { recent.add("song $it") }

        val saved = recent.texts().first()

        assertEquals(RecentSearches.MAX_SAVED, saved.size)
        assertEquals("song 12", saved.first())
        assertEquals("song 3", saved.last())
    }

    @Test
    fun `a text with no letter or digit is not saved, and spaces and line breaks are squeezed`() = runTest {
        val recent = DefaultRecentSearches(store())
        recent.add("   ")
        recent.add("!!")
        recent.add("  dil \n se  ")
        recent.add("x".repeat(500))

        val saved = recent.texts().first()

        assertEquals(listOf("x".repeat(RecentSearches.MAX_LENGTH), "dil se"), saved)
    }

    @Test
    fun `names in Indian scripts are saved as they are, and clear forgets everything`() = runTest {
        val store = store()
        DefaultRecentSearches(store).add("త్యాగరాజు")

        assertEquals(listOf("త్యాగరాజు"), DefaultRecentSearches(store).texts().first())

        DefaultRecentSearches(store).clear()

        assertEquals(emptyList<String>(), DefaultRecentSearches(store).texts().first())
    }

    @Test
    fun `the saved key name does not change`() {
        assertEquals("recent_searches", SettingsKeys.RECENT_SEARCHES.name)
    }
}
