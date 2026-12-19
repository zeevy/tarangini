/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import com.siliconcircuits.tarangini.core.testing.library.testSong
import com.siliconcircuits.tarangini.core.testing.savedPicture
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The top bar, the search pill, the list buttons and a card of rows, as a screen puts them together. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h780dp-xhdpi")
class ScreenPartsTest {
    private val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(RegisterComponentActivityRule()).around(composeRule)

    private val playing = testSong(2, "Bhairavi", artist = "Ravi Shankar")
    private val telugu = testSong(3, "ఎందరో మహానుభావులు అందరికీ వందనములు శ్రీరాగం", artist = "త్యాగరాజు")
    private val songs = listOf(testSong(1, "Ahir Bhairav", artist = "Ravi Shankar"), playing, telugu)
    private val actions = SongRowActions(
        onPlay = {},
        onPlayNext = {},
        onAddToQueue = {},
        favourites = MutableStateFlow(setOf(1L)),
        playing = MutableStateFlow(playing.mediaUri),
    )

    @Test
    fun `the parts in the light look`() = shot("screen_parts", darkTheme = false)

    @Test
    fun `the parts in the dark look`() = shot("screen_parts_dark", darkTheme = true)

    @Test
    @Config(qualifiers = "w320dp-h780dp-xhdpi", fontScale = 2f)
    fun `the parts at the largest font on a narrow phone`() = shot("screen_parts_largest_font", darkTheme = false)

    @Test
    @Config(qualifiers = "w320dp-h780dp-xhdpi", fontScale = 2f)
    fun `a long title does not push the menu button off a narrow screen`() {
        composeRule.setContent { TaranginiTheme { Parts() } }

        composeRule.onNodeWithContentDescription("More options for ${telugu.title}").assertIsDisplayed()
    }

    @Test
    fun `the list buttons show the short words and say the long ones`() {
        val done = mutableListOf<String>()
        composeRule.setContent {
            TaranginiTheme {
                ListPlayButtons(
                    { done += "play" },
                    { done += "shuffle" },
                    playLabel = "Play the playlist",
                    shuffleLabel = "Shuffle the playlist",
                )
            }
        }

        composeRule.onNodeWithContentDescription("Play the playlist").performClick()
        composeRule.onNodeWithContentDescription("Shuffle the playlist").performClick()

        assertEquals(listOf("play", "shuffle"), done)
    }

    @Test
    fun `the offline card says that the phone is offline`() {
        composeRule.setContent { TaranginiTheme { OfflineBanner() } }

        composeRule.onNodeWithText("You are offline").assertIsDisplayed()
    }

    @Test
    fun `the parts pass the accessibility checks in both looks`() {
        var dark by mutableStateOf(false)
        composeRule.setContent { TaranginiTheme(darkTheme = dark) { Parts() } }
        composeRule.checkAccessibility()

        dark = true
        composeRule.waitForIdle()
        composeRule.checkAccessibility()
    }

    @Composable
    private fun Parts() {
        Column(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(horizontal = Spacing.screenMargin),
            verticalArrangement = Arrangement.spacedBy(Spacing.gap),
        ) {
            ScreenHeader("Albums", onBack = {})
            SearchPillBar({}, {})
            ListPlayButtons({}, {}, menu = listOf(ListMenuItem("Add to queue", {})))
            ContentCard(Modifier.fillMaxWidth()) { songs.forEach { SongRow(it, actions) } }
            OfflineBanner()
            SettingsSection("Appearance") {
                SettingsSwitchRow("Dynamic colour", "Use colours from your wallpaper", on = false, onChange = {})
                SettingsSwitchRow("Full screen", null, on = true, onChange = {})
            }
            SeekSlider(65_000, 185_000, {}, "Seek", "1:05 of 3:05", bufferedMs = 120_000)
        }
    }

    private fun shot(name: String, darkTheme: Boolean) {
        composeRule.setContent { TaranginiTheme(darkTheme = darkTheme) { Parts() } }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(savedPicture(name).path)
    }
}
