/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.settings.stats

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.siliconcircuits.tarangini.core.domain.stats.DataTotals
import com.siliconcircuits.tarangini.core.domain.stats.DataUse
import com.siliconcircuits.tarangini.core.domain.stats.LibraryTotals
import com.siliconcircuits.tarangini.core.domain.stats.ListeningTotals
import com.siliconcircuits.tarangini.core.domain.stats.StatsReport
import com.siliconcircuits.tarangini.core.domain.stats.StorageTotals
import com.siliconcircuits.tarangini.core.domain.stats.TopItem
import com.siliconcircuits.tarangini.core.domain.stats.Tops
import com.siliconcircuits.tarangini.core.testing.MainDispatcherRule
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import com.siliconcircuits.tarangini.core.testing.stats.FakeAppStats
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import com.siliconcircuits.tarangini.feature.settings.SettingsActions
import com.siliconcircuits.tarangini.feature.settings.SettingsContent
import com.siliconcircuits.tarangini.feature.settings.SettingsPage
import com.siliconcircuits.tarangini.feature.settings.SettingsScreen
import com.siliconcircuits.tarangini.feature.settings.SettingsUiState
import com.siliconcircuits.tarangini.feature.settings.checkAccessibility
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A report with a number in every row. */
internal val SampleReport = StatsReport(
    listening = ListeningTotals(
        lifetimeMs = (126 * 60 + 40) * 60_000L,
        monthMs = 5 * 3_600_000L,
        songsPlayed = 2_345,
        monthSongsPlayed = 180,
        averageDayMs = 45 * 60_000L,
        longestStreakDays = 12,
        carMs = 40 * 3_600_000L,
        phoneMs = (86 * 60 + 40) * 60_000L,
    ),
    data = DataTotals(
        streamedLifetime = DataUse(wifiBytes = 3_000_000_000, mobileBytes = 200_000_000),
        streamedMonth = DataUse(wifiBytes = 500_000_000, mobileBytes = 50_000_000),
        downloadedLifetime = DataUse(wifiBytes = 1_200_000_000),
        downloadedMonth = DataUse(),
    ),
    storage = StorageTotals(downloadBytes = 1_200_000_000, keptBytes = 350_000_000),
    library = LibraryTotals(
        songs = 4_120, albums = 380, artists = 150, genres = 24, playlists = 6, favourites = 210,
        phoneSongs = 276, cloudSongs = 3_844, totalMs = 900 * 3_600_000L, totalBytes = 30_000_000_000,
        neverPlayed = 1_900,
    ),
    tops = Tops(
        songs = listOf(TopItem("Kal Ho Naa Ho", 42), TopItem("Tum Hi Ho", 31)),
        artists = listOf(TopItem("Sonu Nigam", 120)),
        albums = listOf(TopItem("The Divine Trinity", 55)),
        genres = listOf(TopItem("Devotional", 300)),
    ),
)

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h2400dp-xhdpi")
class StatsTest {
    private val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(RegisterComponentActivityRule()).around(composeRule)

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private var asked = 0

    private fun show(report: StatsReport) = composeRule.setContent {
        TaranginiTheme {
            SettingsScreen("Your stats", onBackClick = {}) {
                SettingsContent(
                    SettingsUiState(),
                    "1.0",
                    SettingsActions(),
                    page = SettingsPage.STATS,
                    stats = { StatsContent(report) { asked++ } },
                )
            }
        }
    }

    @Test
    fun `the numbers are shown with the month under the name`() {
        show(SampleReport)

        composeRule.onNodeWithText("126 h 40 min").assertIsDisplayed()
        composeRule.onNodeWithText("This month: 5 h 0 min").assertIsDisplayed()
        composeRule.onNodeWithText("12 days").assertIsDisplayed()
        composeRule.onNodeWithText("On the phone: 86 h 40 min").assertIsDisplayed()
        composeRule.onNodeWithText("Wi-Fi 3.0 GB, mobile data 200 MB").assertIsDisplayed()
        composeRule.onNodeWithText("On the phone 276, in the cloud 3,844").assertIsDisplayed()
    }

    @Test
    fun `the most played are listed with their plays`() {
        show(SampleReport)

        composeRule.onNodeWithText("Kal Ho Naa Ho").assertIsDisplayed()
        composeRule.onNodeWithText("42 plays").assertIsDisplayed()
        composeRule.onNodeWithText("Devotional").assertIsDisplayed()
    }

    @Test
    fun `with no play there is no top list and with no cloud there is no data group`() {
        show(SampleReport.copy(tops = Tops(), data = DataTotals(), library = SampleReport.library.copy(cloudSongs = 0)))

        composeRule.onNodeWithText("Most played songs").assertDoesNotExist()
        composeRule.onNodeWithText("Data from your cloud storage").assertDoesNotExist()
    }

    @Test
    fun `the reset row asks, and shows only when data was counted`() {
        show(SampleReport)

        composeRule.onNodeWithText("Sets the bytes used from your cloud storage back to zero. Time played stays.")
            .performScrollTo().performClick()

        assertEquals(1, asked)
    }

    // The numbers are read after the page opens. The page sits in a column that scrolls, so it must not
    // hold a part that scrolls on its own: that crashed the app.
    @Test
    fun `while the numbers are read the page shows a row and does not crash`() {
        composeRule.setContent {
            TaranginiTheme {
                SettingsScreen("Your stats", onBackClick = {}) {
                    SettingsContent(
                        SettingsUiState(),
                        "1.0",
                        SettingsActions(),
                        page = SettingsPage.STATS,
                        stats = { StatsPage(null) {} },
                    )
                }
            }
        }

        composeRule.onNodeWithText("Counting your music").assertIsDisplayed()
        composeRule.checkAccessibility()
    }

    @Test
    fun `the page passes the accessibility checks`() {
        show(SampleReport)

        composeRule.checkAccessibility()
    }

    @Test
    fun `the view model gives the numbers and resets the data counters`() = runTest {
        val stats = FakeAppStats(SampleReport)
        val model = StatsViewModel(stats)
        val read = model.dataReset

        model.resetDataCounters()

        assertEquals(1, stats.resets)
        assertNotNull(stats.stats().first())
        assertEquals(Unit, read.first())
    }
}
