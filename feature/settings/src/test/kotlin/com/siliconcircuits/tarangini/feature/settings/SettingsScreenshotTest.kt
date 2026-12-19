/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.github.takahirom.roborazzi.captureRoboImage
import com.siliconcircuits.tarangini.core.domain.library.ScanOutcome
import com.siliconcircuits.tarangini.core.domain.library.ScanState
import com.siliconcircuits.tarangini.core.domain.library.ScanSummary
import com.siliconcircuits.tarangini.core.domain.library.SourceStats
import com.siliconcircuits.tarangini.core.domain.model.Look
import com.siliconcircuits.tarangini.core.domain.model.ScanSettings
import com.siliconcircuits.tarangini.core.domain.model.SleepState
import com.siliconcircuits.tarangini.core.testing.savedPicture
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import com.siliconcircuits.tarangini.feature.settings.backup.BackupActions
import com.siliconcircuits.tarangini.feature.settings.backup.BackupContent
import com.siliconcircuits.tarangini.feature.settings.backup.BackupUiState
import com.siliconcircuits.tarangini.feature.settings.sleep.SleepTimerCard
import com.siliconcircuits.tarangini.feature.settings.stats.SampleReport
import com.siliconcircuits.tarangini.feature.settings.stats.StatsContent
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Settings in Night and Day. The first pictures have the size of the design (390 x 844 dp), the
 * "full" ones are tall enough to show every card.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = DESIGN)
class SettingsScreenshotTest {
    private val set = SettingsUiState(
        scan = ScanSettings(120, setOf("external_primary/Calls", "external_primary/WhatsApp")),
        scanState = ScanState.Finished(ScanOutcome.Success(ScanSummary(12, 0, 3, 100))),
        levelling = true,
        phoneStats = SourceStats(songs = 4_120, albums = 380, artists = 150, lastScanMs = null),
    )

    @Test
    @Config(qualifiers = "+night")
    fun `night`() = shot("settings_night", SettingsUiState(), page = null)

    @Test
    @Config(qualifiers = "+notnight")
    fun `day`() = shot("settings_day", SettingsUiState(look = Look.LIGHT), page = null)

    @Test
    @Config(qualifiers = "+w390dp-h1680dp-night")
    fun `night with every card`() = shot("settings_full_night", set, page = null)

    @Test
    @Config(qualifiers = "+w390dp-h1680dp-notnight")
    fun `day with every card`() = shot("settings_full_day", set.copy(look = Look.LIGHT), page = null)

    @Test
    @Config(qualifiers = "+night")
    fun `night with dynamic colour`() =
        shot("settings_dynamic", SettingsUiState(dynamicColour = true), SettingsPage.APPEARANCE)

    @Test
    @Config(qualifiers = "+night")
    fun `night with a timer`() = shot(
        "settings_timer",
        SettingsUiState(look = Look.DARK),
        SettingsPage.PLAYBACK,
        SleepState.Timed(30 * MS_PER_MINUTE),
    )

    @Test
    @Config(qualifiers = "+w320dp-h640dp-night")
    fun `night at the narrowest width with the largest font`() {
        RuntimeEnvironment.setFontScale(2f)
        shot("settings_largest_font", set, page = null)
    }

    @Test
    @Config(qualifiers = "+w320dp-h640dp-night")
    fun `the Library page at the narrowest width with the largest font`() {
        RuntimeEnvironment.setFontScale(2f)
        shot("settings_page_library_largest_font", set, SettingsPage.LIBRARY)
    }

    @Test
    @Config(qualifiers = "+w390dp-h1000dp-notnight")
    fun `the Playback page by day`() =
        shot("settings_page_playback", set.copy(look = Look.LIGHT), SettingsPage.PLAYBACK)

    @Test
    @Config(qualifiers = "+w390dp-h1000dp-night")
    fun `the Backup and history page at night`() = shot("settings_page_data", set, SettingsPage.DATA)

    @Test
    @Config(qualifiers = "+w390dp-h2400dp-notnight")
    fun `the Your stats page by day`() = shot("settings_page_stats", set.copy(look = Look.LIGHT), SettingsPage.STATS)

    @Test
    @Config(qualifiers = "+w390dp-h2400dp-night")
    fun `the Your stats page at night`() = shot("settings_page_stats_night", set, SettingsPage.STATS)

    @Test
    @Config(qualifiers = "+w320dp-h640dp-night")
    fun `the Your stats page at the narrowest width with the largest font`() {
        RuntimeEnvironment.setFontScale(2f)
        shot("settings_page_stats_largest_font", set, SettingsPage.STATS)
    }

    @Test
    @Config(qualifiers = "+w320dp-h320dp-notnight")
    fun `the sleep timer row at the narrowest width`() = sleepShot("settings_sleep_narrow")

    @Test
    @Config(qualifiers = "+w320dp-h640dp-night")
    fun `the sleep timer row with the largest font`() {
        RuntimeEnvironment.setFontScale(2f)
        sleepShot("settings_sleep_largest_font")
    }

    @Test
    @Config(qualifiers = "+w640dp-h320dp")
    fun `on a wide screen`() = shot("settings_wide", set, page = null)

    private fun sleepShot(name: String) {
        captureRoboImage(savedPicture(name).path) {
            TaranginiTheme {
                Box(Modifier.background(MaterialTheme.colorScheme.surfaceContainer).padding(Spacing.screenMargin)) {
                    SleepTimerCard(SleepState.Timed(30 * MS_PER_MINUTE)) {}
                }
            }
        }
    }

    private fun shot(name: String, state: SettingsUiState, page: SettingsPage?, sleep: SleepState = SleepState.Off) {
        val picture = savedPicture(name)
        captureRoboImage(picture.path) { SettingsShown(state, page, sleep) }
    }
}

@Composable
private fun SettingsShown(state: SettingsUiState, page: SettingsPage?, sleep: SleepState) {
    TaranginiTheme(dynamic = state.dynamicColour) {
        SettingsScreen(page?.let { stringResource(it.title) } ?: "Settings", onBackClick = {}) {
            SettingsContent(
                state,
                "1.0.0",
                SettingsActions(),
                page = page,
                hasCloud = true,
                backup = { BackupContent(BackupUiState(), BackupActions()) },
                sleep = { SleepTimerCard(sleep) {} },
                stats = { StatsContent(SampleReport) {} },
            )
        }
    }
}

private const val DESIGN = "w390dp-h844dp-xhdpi"
private const val MS_PER_MINUTE = 60_000L
