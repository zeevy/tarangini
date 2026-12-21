/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.settings

import com.siliconcircuits.tarangini.core.domain.audio.CarLoudness
import com.siliconcircuits.tarangini.core.domain.audio.EqualizerPreset
import com.siliconcircuits.tarangini.core.domain.audio.EqualizerSettings
import com.siliconcircuits.tarangini.core.domain.audio.VolumeLevelling
import com.siliconcircuits.tarangini.core.domain.library.ScanState
import com.siliconcircuits.tarangini.core.domain.library.SourceStats
import com.siliconcircuits.tarangini.core.domain.model.Look
import com.siliconcircuits.tarangini.core.domain.model.ScanSettings
import com.siliconcircuits.tarangini.core.domain.playback.PlayCountTime
import com.siliconcircuits.tarangini.core.testing.MainDispatcherRule
import com.siliconcircuits.tarangini.core.testing.library.FakeLibraryScanner
import com.siliconcircuits.tarangini.core.testing.library.FakeLibraryStats
import com.siliconcircuits.tarangini.core.testing.library.FakePlayHistory
import com.siliconcircuits.tarangini.core.testing.settings.FakeCarLoudnessSettings
import com.siliconcircuits.tarangini.core.testing.settings.FakeEqualizerRepository
import com.siliconcircuits.tarangini.core.testing.settings.FakeFadeSettings
import com.siliconcircuits.tarangini.core.testing.settings.FakePlayCountSettings
import com.siliconcircuits.tarangini.core.testing.settings.FakeSettingsRepository
import com.siliconcircuits.tarangini.core.testing.settings.FakeThemeSettings
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SettingsViewModelTest {
    private val fade = FakeFadeSettings()

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val settings = FakeSettingsRepository().apply { folders = listOf("external_primary/Music") }
    private val scanner = FakeLibraryScanner()
    private val history = FakePlayHistory()
    private val equalizer = FakeEqualizerRepository()
    private val theme = FakeThemeSettings()
    private val carLoudness = FakeCarLoudnessSettings()
    private val playCount = FakePlayCountSettings()

    private fun TestScope.watched(): SettingsViewModel = SettingsViewModel(
        settings,
        scanner,
        history,
        SoundSettings(equalizer, fade, carLoudness, playCount),
        theme,
        FakeLibraryStats(),
    ).also { viewModel ->
        backgroundScope.launch { viewModel.state.collect() }
        runCurrent()
    }

    @Test
    fun `the screen shows what is left out and the folders with audio`() = runTest(mainDispatcher.dispatcher) {
        settings.scan.value = ScanSettings(30, setOf("external_primary/Calls"))

        val state = watched().state.value

        assertEquals(
            SettingsUiState(
                scan = ScanSettings(30, setOf("external_primary/Calls")),
                folders = settings.folders,
                phoneStats = SourceStats(songs = 0, albums = 0, artists = 0, lastScanMs = null),
            ),
            state,
        )
    }

    @Test
    fun `a change of what is left out is saved and starts a scan`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = watched()

        viewModel.setMinTrackSeconds(60)
        viewModel.setFolderHidden("external_primary/Music", true)
        runCurrent()

        assertEquals(ScanSettings(60, setOf("external_primary/Music")), viewModel.state.value.scan)
        assertEquals(2, scanner.scanCount)
        assertTrue(viewModel.state.value.scanState is ScanState.Finished)
    }

    @Test
    fun `rescan scans, and the folders are read again after it`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = watched()
        settings.folders = listOf("external_primary/Music", "external_primary/New")

        viewModel.rescan()
        runCurrent()

        assertEquals(1, scanner.scanCount)
        assertEquals(settings.folders, viewModel.state.value.folders)
    }

    @Test
    fun `a rescan that ends well and a cleared history are told as events`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = watched()
        val told = mutableListOf<SettingsEvent>()
        backgroundScope.launch { viewModel.events.collect { told += it } }

        viewModel.rescan()
        viewModel.clearHistory()
        runCurrent()

        assertEquals(listOf(SettingsEvent.LIBRARY_SCANNED, SettingsEvent.HISTORY_CLEARED), told)
    }

    @Test
    fun `the look is shown and a new pick is saved`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = watched()
        val first = viewModel.state.value.look

        viewModel.setLook(Look.LIGHT)
        runCurrent()

        assertEquals(Look.FOLLOW_PHONE, first)
        assertEquals(Look.LIGHT, settings.look.value)
        assertEquals(Look.LIGHT, viewModel.state.value.look)
    }

    @Test
    fun `clear history forgets every play`() = runTest(mainDispatcher.dispatcher) {
        history.songPlayed(1)
        val viewModel = watched()

        viewModel.clearHistory()
        runCurrent()

        assertEquals(emptyList<Long>(), history.played.value)
    }

    @Test
    fun `full screen is off at first, turns on and is saved, and turns off again`() =
        runTest(mainDispatcher.dispatcher) {
            val viewModel = watched()
            assertFalse(viewModel.state.value.fullScreen)

            viewModel.changeTheme { setFullScreen(true) }
            runCurrent()
            assertTrue(viewModel.state.value.fullScreen)
            assertTrue(theme.fullScreen.value)

            viewModel.changeTheme { setFullScreen(false) }
            runCurrent()
            assertFalse(theme.fullScreen.value)
        }

    @Test
    fun `volume levelling turns on by the song gain and off again, and keeps the other sound settings`() =
        runTest(mainDispatcher.dispatcher) {
            equalizer.saved.value = EqualizerSettings(isOn = true, preset = EqualizerPreset.BASS)
            val viewModel = watched()
            assertFalse(viewModel.state.value.levelling)

            viewModel.setLevelling(true)
            runCurrent()
            assertTrue(viewModel.state.value.levelling)
            assertEquals(VolumeLevelling.TRACK, equalizer.saved.value.levelling)
            assertEquals(EqualizerPreset.BASS, equalizer.saved.value.preset)

            viewModel.setLevelling(false)
            runCurrent()
            assertEquals(VolumeLevelling.OFF, equalizer.saved.value.levelling)
        }

    @Test
    fun `the fade time starts at 2 seconds and a new pick is saved and shown`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = watched()
        assertEquals(2_000, viewModel.state.value.fadeMs)

        viewModel.setFadeMs(500)
        runCurrent()

        assertEquals(500, fade.saved.value)
        assertEquals(500, viewModel.state.value.fadeMs)
    }

    @Test
    fun `the loudness in the car starts at Normal and a new pick is saved and shown`() =
        runTest(mainDispatcher.dispatcher) {
            val viewModel = watched()
            assertEquals(CarLoudness.NORMAL, viewModel.state.value.carLoudness)

            viewModel.changeSound { carLoudness.setCarLoudness(CarLoudness.LOUDER) }
            runCurrent()

            assertEquals(CarLoudness.LOUDER, carLoudness.saved.value)
            assertEquals(CarLoudness.LOUDER, viewModel.state.value.carLoudness)
        }

    @Test
    fun `levelling by album stays by album when it is turned on again`() = runTest(mainDispatcher.dispatcher) {
        equalizer.saved.value = EqualizerSettings(levelling = VolumeLevelling.ALBUM)
        val viewModel = watched()

        viewModel.setLevelling(true)
        runCurrent()

        assertEquals(VolumeLevelling.ALBUM, equalizer.saved.value.levelling)
    }

    @Test
    fun `the picked play count time is shown and saved`() = runTest {
        val viewModel = watched()
        runCurrent()
        assertEquals(PlayCountTime.SECONDS_30, viewModel.state.value.playCountTime)

        viewModel.changeSound { playCount.setPlayCountTime(PlayCountTime.FULL) }
        runCurrent()

        assertEquals(PlayCountTime.FULL, playCount.saved.value)
        assertEquals(PlayCountTime.FULL, viewModel.state.value.playCountTime)
    }
}
