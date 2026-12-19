/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.player.nowplaying

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.siliconcircuits.tarangini.core.domain.model.SongFormat
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The tiles of the format: the channels under the sample rate and the rate in kHz. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class FormatTilesTest {
    private val composeRule = createAndroidComposeRule<ComponentActivity>()
    private val registerActivity = RegisterComponentActivityRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(registerActivity).around(composeRule)

    private fun show(format: SongFormat?) {
        composeRule.setContent { TaranginiTheme { FormatTiles(format) } }
    }

    private fun assertRate(channels: Int?, rate: String, label: String) {
        show(SongFormat("AAC", 256, if (rate == "22.05") 22_050 else 48_000, channels))

        composeRule.onNodeWithText(rate).assertIsDisplayed()
        composeRule.onNodeWithText("kHz").assertIsDisplayed()
        composeRule.onNodeWithText(label).assertIsDisplayed()
    }

    @Test
    fun `one channel is Mono`() = assertRate(1, "48", "Mono")

    @Test
    fun `two channels are Stereo`() = assertRate(2, "48", "Stereo")

    @Test
    fun `six channels are 5 point 1`() = assertRate(6, "48", "5.1")

    @Test
    fun `any other number of channels is counted`() = assertRate(4, "48", "4 channels")

    @Test
    fun `a rate with decimals keeps them`() = assertRate(2, "22.05", "Stereo")

    @Test
    fun `a whole rate has no decimals`() = assertRate(null, "48", "Sample rate")

    @Test
    fun `the codec and the bitrate have their tiles`() {
        show(SongFormat("FLAC", 900, null, null))

        composeRule.onNodeWithText("FLAC").assertIsDisplayed()
        composeRule.onNodeWithText("900").assertIsDisplayed()
    }

    @Test
    fun `a format with nothing in it shows no tile`() {
        show(SongFormat())

        composeRule.onNodeWithText("kHz").assertDoesNotExist()
    }
}
