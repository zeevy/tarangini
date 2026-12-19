/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.player.carmode

import androidx.compose.runtime.Composable
import com.github.takahirom.roborazzi.captureRoboImage
import com.siliconcircuits.tarangini.core.domain.model.RepeatMode
import com.siliconcircuits.tarangini.core.testing.savedPicture
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import com.siliconcircuits.tarangini.feature.player.nowplaying.NowPlayingActions
import com.siliconcircuits.tarangini.feature.player.nowplaying.NowPlayingUiState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Car mode in the Night and Day looks, upright and on its side, and with the largest font. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-xxhdpi")
class CarModeScreenshotTest {
    private val actions = NowPlayingActions({}, {}, {}, {}, {}, {})
    private val song = NowPlayingUiState(
        title = "Bhairavi",
        artist = "Ravi Shankar",
        album = "Morning Ragas",
        artworkUri = null,
        showPause = true,
        isBuffering = false,
        positionMs = 65_000,
        durationMs = 185_000,
        bufferedMs = 120_000,
        shuffle = false,
        repeat = RepeatMode.OFF,
        isFavourite = true,
    )

    @Test
    @Config(qualifiers = "+night")
    fun `night`() = shot("car_mode_night")

    @Test
    @Config(qualifiers = "+notnight")
    fun `day`() = shot("car_mode_day")

    @Test
    @Config(qualifiers = "w844dp-h390dp-land-night-xxhdpi")
    fun `night on its side`() = shot("car_mode_landscape_night")

    @Test
    @Config(qualifiers = "w844dp-h390dp-land-notnight-xxhdpi")
    fun `day on its side`() = shot("car_mode_landscape_day")

    @Test
    @Config(qualifiers = "w320dp-h640dp-night-xhdpi")
    fun `night with the largest font`() {
        RuntimeEnvironment.setFontScale(2f)
        shot("car_mode_largest_font")
    }

    @Test
    @Config(qualifiers = "+night")
    fun `nothing playing`() = shot("car_mode_empty", state = null)

    private fun shot(name: String, state: NowPlayingUiState? = song) {
        shotOf(name) { TaranginiTheme { CarModeContent(state, actions, onClose = {}) } }
    }

    private fun shotOf(name: String, content: @Composable () -> Unit) {
        captureRoboImage(savedPicture(name).path) { content() }
    }
}
