/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.player.nowplaying

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.siliconcircuits.tarangini.core.testing.savedPicture
import com.siliconcircuits.tarangini.core.ui.component.ContentCard
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The source card of the full player for a downloaded song, in both looks and with the largest font. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h300dp-xhdpi")
class SourceCardScreenshotTest {
    @Test
    fun `a downloaded song`() = shot("full_source_downloaded") { SourceCard(SongPlace.DOWNLOADED, {}) }

    @Test
    @Config(qualifiers = "w360dp-h300dp-night-xhdpi")
    fun `a downloaded song in the dark look`() = shot("full_source_downloaded_dark") {
        SourceCard(SongPlace.DOWNLOADED, {})
    }

    @Test
    fun `a song in the cloud`() = shot("full_source_cloud") { SourceCard(SongPlace.CLOUD, {}) }

    @Test
    @Config(qualifiers = "w320dp-h400dp-xhdpi")
    fun `a downloaded song with the largest font`() {
        RuntimeEnvironment.setFontScale(2f)
        shot("full_source_downloaded_largest_font") { SourceCard(SongPlace.DOWNLOADED, {}) }
    }

    private fun shot(name: String, content: @Composable () -> Unit) {
        captureRoboImage(savedPicture(name).path) {
            TaranginiTheme { ContentCard(Modifier.padding(16.dp)) { content() } }
        }
    }
}
