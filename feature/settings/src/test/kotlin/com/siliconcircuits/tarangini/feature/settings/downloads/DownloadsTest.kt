/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.settings.downloads

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import com.siliconcircuits.tarangini.core.testing.MainDispatcherRule
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import com.siliconcircuits.tarangini.core.testing.library.FakeKeptSongs
import com.siliconcircuits.tarangini.core.testing.library.FakeSongDownloads
import com.siliconcircuits.tarangini.core.testing.library.testSong
import com.siliconcircuits.tarangini.core.testing.savedPicture
import com.siliconcircuits.tarangini.core.testing.settings.FakeDownloadSettings
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import com.siliconcircuits.tarangini.feature.settings.R
import com.siliconcircuits.tarangini.feature.settings.SettingsActions
import com.siliconcircuits.tarangini.feature.settings.SettingsContent
import com.siliconcircuits.tarangini.feature.settings.SettingsPage
import com.siliconcircuits.tarangini.feature.settings.SettingsScreen
import com.siliconcircuits.tarangini.feature.settings.SettingsUiState
import com.siliconcircuits.tarangini.feature.settings.checkAccessibility
import com.siliconcircuits.tarangini.feature.settings.checkAccessibilityOfDialog
import com.siliconcircuits.tarangini.feature.settings.setContentWithMessages
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class DownloadsTest {
    private val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(RegisterComponentActivityRule()).around(composeRule)

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val settings = FakeDownloadSettings()
    private val downloads = FakeSongDownloads()
    private val kept = FakeKeptSongs()
    private val done = mutableListOf<String>()

    /** The download rows inside the frame of Settings, as the app shows them. */
    private fun show(state: DownloadsUiState, darkTheme: Boolean = false) = composeRule.setContent {
        TaranginiTheme(darkTheme = darkTheme) {
            SettingsScreen("Downloads", onBackClick = {}) {
                SettingsContent(
                    SettingsUiState(),
                    "1.0",
                    SettingsActions(),
                    page = SettingsPage.DOWNLOADS,
                    downloads = {
                        DownloadsContent(
                            state,
                            DownloadsActions(
                                onSetWifiOnly = { done += "wifi $it" },
                                onRemoveAll = { done += "remove all" },
                                onSetKeepPlayed = { done += "keep $it" },
                                onRemovePlayed = { done += "remove played" },
                            ),
                        )
                    },
                )
            }
        }
    }

    @Test
    fun `removed downloads are told as a message`() {
        val removed = Channel<Unit>(Channel.BUFFERED)
        composeRule.setContentWithMessages {
            DownloadsMessages(removed.receiveAsFlow(), R.string.message_downloads_removed)
        }

        removed.trySend(Unit)

        composeRule.onNodeWithText("Downloads removed").assertIsDisplayed()
    }

    @Test
    fun `the switch and the remove all of the view model reach the setting and the downloads`() =
        runTest(mainDispatcher.dispatcher) {
            downloads.download(listOf(testSong(1).copy(mediaUri = StorageAddress("s3", "a.mp3").uri)))
            val viewModel = DownloadsViewModel(settings, downloads, kept)
            backgroundScope.launch { viewModel.state.collect {} }
            advanceUntilIdle()
            assertEquals(DownloadsUiState(wifiOnly = true, usedBytes = 1_000), viewModel.state.value)

            viewModel.setWifiOnly(false)
            viewModel.removeAll()
            advanceUntilIdle()

            assertEquals(DownloadsUiState(wifiOnly = false, usedBytes = 0), viewModel.state.value)
            assertFalse(settings.wifiOnly().first())
        }

    @Test
    fun `the played songs switch reaches the setting, and remove reaches the copies`() =
        runTest(mainDispatcher.dispatcher) {
            kept.used.value = 2_000
            val viewModel = DownloadsViewModel(settings, downloads, kept)
            backgroundScope.launch { viewModel.state.collect {} }
            advanceUntilIdle()
            assertEquals(DownloadsUiState(keepPlayed = true, playedBytes = 2_000), viewModel.state.value)

            viewModel.setKeepPlayed(false)
            advanceUntilIdle()

            assertFalse(viewModel.state.value.keepPlayed)
            assertFalse(settings.keepPlayed().first())

            viewModel.removePlayed()
            advanceUntilIdle()

            assertEquals(0L, viewModel.state.value.playedBytes)
        }

    @Test
    fun `the played songs switch passes a tap on`() {
        show(DownloadsUiState(keepPlayed = true))

        composeRule.onNodeWithText("Keep played songs").performScrollTo().assertIsOn().performClick()

        assertEquals(listOf("keep false"), done)
    }

    @Test
    fun `removing the played songs asks first and shows the space they take`() {
        show(DownloadsUiState(playedBytes = 7_000_000))

        composeRule.onNodeWithText("7.0 MB", substring = true).performScrollTo()
        composeRule.onNodeWithText("Remove played songs").performScrollTo().performClick()
        composeRule.onNodeWithText("Remove").performClick()

        assertEquals(listOf("remove played"), done)
    }

    @Test
    fun `with no played song kept there is nothing to remove`() {
        show(DownloadsUiState(playedBytes = 0))

        composeRule.onNodeWithText("Remove played songs").performScrollTo().assertHasNoClickAction()
    }

    @Test
    fun `the remove played songs question passes the accessibility checks and looks right`() {
        show(DownloadsUiState(playedBytes = 7_000_000))
        composeRule.onNodeWithText("Remove played songs").performScrollTo().performClick()
        composeRule.waitForIdle()

        captureScreenRoboImage(savedPicture("settings_played_question").path)
        composeRule.checkAccessibilityOfDialog()
    }

    @Test
    fun `with no cloud storage there is no download group`() {
        assertFalse(DownloadsViewModel(settings, FakeSongDownloads(isAvailable = false), kept).isAvailable)
    }

    @Test
    fun `the switch says its state and passes a tap on`() {
        show(DownloadsUiState(wifiOnly = true, usedBytes = 5_000_000))

        composeRule.onNodeWithText("Download on Wi-Fi only").performScrollTo().assertIsOn().performClick()

        assertEquals(listOf("wifi false"), done)
    }

    @Test
    fun `remove all asks first and shows the space used`() {
        show(DownloadsUiState(wifiOnly = false, usedBytes = 5_000_000))

        composeRule.onNodeWithText("Download on Wi-Fi only").performScrollTo().assertIsOff()
        composeRule.onNodeWithText("5.0 MB", substring = true).performScrollTo()
        composeRule.onNodeWithText("Remove all downloads").performScrollTo().performClick()
        composeRule.onNodeWithText("Remove").performClick()

        assertEquals(listOf("remove all"), done)
    }

    @Test
    fun `the space used ends on the same edge as the switch`() {
        show(DownloadsUiState(usedBytes = 5_000_000))
        composeRule.onNodeWithText("Remove all downloads").performScrollTo()

        // A switch ends at the end of its row, and so does a value with no arrow.
        val value = composeRule.onNodeWithText("5.0 MB", useUnmergedTree = true).getUnclippedBoundsInRoot().right
        val row = composeRule.onNodeWithText("Remove all downloads").getUnclippedBoundsInRoot().right
        val switchRow = composeRule.onNodeWithText("Download on Wi-Fi only").getUnclippedBoundsInRoot().right
        assertEquals(switchRow, row)
        assertEquals(row, value)
    }

    @Test
    fun `with nothing downloaded remove all cannot be tapped`() {
        show(DownloadsUiState(usedBytes = 0))

        composeRule.onNodeWithText("Remove all downloads").performScrollTo().assertHasNoClickAction()
    }

    @Test
    fun `the group in the light look`() = shot("settings_downloads", darkTheme = false)

    @Test
    fun `the group in the dark look`() = shot("settings_downloads_dark", darkTheme = true)

    @Test
    fun `the group passes the accessibility checks`() {
        show(DownloadsUiState(usedBytes = 5_000_000, playedBytes = 7_000_000))
        composeRule.onNodeWithText("Remove played songs").performScrollTo()

        composeRule.checkAccessibility()
    }

    @Test
    fun `the remove all question passes the accessibility checks and looks right`() {
        show(DownloadsUiState(usedBytes = 5_000_000))
        composeRule.onNodeWithText("Remove all downloads").performScrollTo().performClick()
        composeRule.waitForIdle()

        captureScreenRoboImage(savedPicture("settings_downloads_question").path)
        composeRule.checkAccessibilityOfDialog()
    }

    private fun shot(name: String, darkTheme: Boolean) {
        show(DownloadsUiState(usedBytes = 5_000_000, playedBytes = 7_000_000), darkTheme)
        composeRule.onNodeWithText("Remove played songs").performScrollTo()
        composeRule.waitForIdle()
        captureScreenRoboImage(savedPicture(name).path)
    }
}
