/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.settings

import android.app.Application
import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.siliconcircuits.tarangini.core.domain.audio.CarLoudness
import com.siliconcircuits.tarangini.core.domain.library.ScanState
import com.siliconcircuits.tarangini.core.domain.model.Look
import com.siliconcircuits.tarangini.core.domain.model.ScanSettings
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import com.siliconcircuits.tarangini.core.ui.component.SettingsRow
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class SettingsContentTest {
    private val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val registerActivity = RegisterComponentActivityRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(registerActivity).around(composeRule)

    private val done = mutableListOf<String>()
    private val actions = SettingsActions(
        onSetLook = { done += "look $it" },
        onSetDynamicColour = { done += "dynamic $it" },
        onSetFullScreen = { done += "full screen $it" },
        onSetMinTrackSeconds = { done += "length $it" },
        onSetFolderHidden = { path, hidden -> done += "hide $path $hidden" },
        onRescan = { done += "rescan" },
        onClearHistory = { done += "clear" },
        onSetLevelling = { done += "levelling $it" },
        onOpenCarMode = { done += "car" },
        onSetCarLoudness = { done += "car loudness $it" },
    )
    private val state = SettingsUiState(
        scan = ScanSettings(30, setOf("external_primary/Calls")),
        folders = listOf("external_primary/Calls", "external_primary/Music"),
    )

    private val opened = mutableListOf<SettingsPage>()

    /** Shows [page], or the home when it is null, inside the frame of the screen. */
    private fun show(shown: SettingsUiState = state, page: SettingsPage?, hasCloud: Boolean = true) =
        composeRule.setContent {
            // Inside the frame of the screen, which gives the background and the text colour.
            TaranginiTheme {
                SettingsScreen("Settings", onBackClick = {}) {
                    SettingsContent(
                        shown,
                        "1.0",
                        actions,
                        page = page,
                        hasCloud = hasCloud,
                        onOpenPage = { opened += it },
                        extensions = { SettingsRow("Cloud row", null, {}) },
                    )
                }
            }
        }

    private fun show(page: SettingsPage?) = show(state, page)

    @Test
    fun `the car mode row opens car mode`() {
        show(SettingsPage.PLAYBACK)

        composeRule.onNodeWithText("Car mode").performScrollTo().performClick()

        assertEquals(listOf("car"), done)
    }

    @Test
    fun `the loudness in the car shows its pick and saves a new one`() {
        show(SettingsPage.PLAYBACK)
        composeRule.onNodeWithText("The car volume can then stay lower").performScrollTo().assertExists()
        composeRule.onNodeWithText("Normal").assertExists()

        composeRule.onNodeWithText("Loudness in the car").performScrollTo().performClick()
        composeRule.onNodeWithText("Loudest").performClick()

        assertEquals(listOf("car loudness LOUDEST"), done)
        composeRule.onNodeWithText("Louder").assertDoesNotExist()
    }

    @Test
    fun `dynamic colour is a switch that says its state`() {
        show(SettingsPage.APPEARANCE)

        composeRule.onNode(hasText("Dynamic colour") and isToggleable()).assertIsOff().performClick()

        assertEquals(listOf("dynamic true"), done)
    }

    @Test
    fun `dynamic colour shows as on when it is set`() {
        show(state.copy(dynamicColour = true), SettingsPage.APPEARANCE)

        composeRule.onNode(hasText("Dynamic colour") and isToggleable()).assertIsOn()
    }

    @Test
    fun `the full screen row is a switch with its line, and it says its state`() {
        show(SettingsPage.APPEARANCE)

        composeRule.onNodeWithText("Hide the status bar and the navigation bar. Swipe from an edge to see them.")
            .assertExists()
        composeRule.onNode(hasText("Full screen") and isToggleable()).assertIsOff().performClick()
        assertEquals(listOf("full screen true"), done)
    }

    @Test
    fun `full screen shows as on when it is set`() {
        show(state.copy(fullScreen = true), SettingsPage.APPEARANCE)

        composeRule.onNode(hasText("Full screen") and isToggleable()).assertIsOn()
    }

    @Test
    fun `the volume levelling row is a switch that says its state`() {
        show(SettingsPage.PLAYBACK)

        composeRule.onNode(hasText("Volume levelling") and isToggleable()).assertIsOff().performClick()

        assertEquals(listOf("levelling true"), done)
    }

    @Test
    fun `the rows say what is set, and Rescan acts at once`() {
        show(SettingsPage.LIBRARY)

        composeRule.onNodeWithText("1 hidden").assertExists()
        composeRule.onNodeWithText("30 seconds").assertExists()
        composeRule.onNodeWithText("Rescan now").performScrollTo().performClick()

        assertEquals(listOf("rescan"), done)
    }

    @Test
    fun `a running scan says how many files are saved of how many`() {
        show(state.copy(scanState = ScanState.Running(done = 400, total = 8846)), SettingsPage.LIBRARY)

        composeRule.onNodeWithText("Scanning: 400 of 8846").assertExists()
    }

    @Test
    fun `a scan that has not counted its files yet says only that it scans`() {
        show(state.copy(scanState = ScanState.Running(done = 0, total = 0)), SettingsPage.LIBRARY)

        composeRule.onNodeWithText("Scanning").assertExists()
    }

    @Test
    fun `the privacy policy opens inside the app`() {
        show(SettingsPage.ABOUT)

        composeRule.onNodeWithText("Privacy policy").performScrollTo().performClick()

        composeRule.onNodeWithText("We get nothing.", substring = true).assertExists()
        composeRule.onNodeWithText("Done").performClick()
        composeRule.onNodeWithText("We get nothing.", substring = true).assertDoesNotExist()
    }

    @Test
    fun `there is no source code row`() {
        show(SettingsPage.ABOUT)

        composeRule.onNodeWithText("Source code").assertDoesNotExist()
    }

    @Test
    fun `the theme choice is auto, light and night`() {
        show(SettingsPage.APPEARANCE)

        composeRule.onAllNodes(isSelectable() and (hasText("Auto") or hasText("Light") or hasText("Night")))
            .assertCountEquals(3)
        composeRule.onNode(hasText("Auto") and isSelected()).assertExists()
        composeRule.onNode(hasText("Light") and isSelected()).assertDoesNotExist()
        composeRule.onNodeWithText("Light").performClick()

        assertEquals(listOf("look LIGHT"), done)
    }

    @Test
    fun `a pick of Night is passed on`() {
        show(state.copy(look = Look.LIGHT), SettingsPage.APPEARANCE)

        composeRule.onNode(hasText("Light") and isSelected()).assertExists()
        composeRule.onNodeWithText("Night").performClick()

        assertEquals(listOf("look DARK"), done)
    }

    @Test
    fun `with the largest font the themes still show, all three, and a pick is passed on`() {
        RuntimeEnvironment.setFontScale(2f)
        show(SettingsPage.APPEARANCE)

        composeRule.onNode(hasText("Auto") and isSelected()).assertExists()
        composeRule.onNodeWithText("Light").performClick()

        assertEquals(listOf("look LIGHT"), done)
    }

    @Test
    fun `a section title stands above its card, not inside it`() {
        show(SettingsPage.APPEARANCE)

        val title = composeRule.onNodeWithText("Appearance").fetchSemanticsNode().boundsInRoot
        val theme = composeRule.onNodeWithText("Theme").fetchSemanticsNode().boundsInRoot
        assertTrue(title.bottom <= theme.top)
    }

    @Test
    fun `a folder is hidden or shown again with one tap`() {
        show(SettingsPage.LIBRARY)

        composeRule.onNodeWithText("Hidden folders").performScrollTo().performClick()
        composeRule.onNodeWithText("Music").performClick()
        composeRule.onNodeWithText("Calls").performClick()

        assertEquals(listOf("hide external_primary/Music true", "hide external_primary/Calls false"), done)
    }

    @Test
    fun `a folder inside a hidden folder shows as hidden and cannot be changed by itself`() {
        composeRule.setContent {
            TaranginiTheme {
                SettingsContent(
                    state.copy(folders = listOf("external_primary/Calls", "external_primary/Calls/Old")),
                    "1.0",
                    actions,
                    page = SettingsPage.LIBRARY,
                )
            }
        }

        composeRule.onNodeWithText("Hidden folders").performScrollTo().performClick()
        composeRule.onNodeWithText("Calls/Old").assertIsOn().assertIsNotEnabled()
        composeRule.onNodeWithText("Calls/Old").performClick()

        assertEquals(emptyList<String>(), done)
    }

    @Test
    fun `a pick of the shortest track is saved and closes the dialog`() {
        show(SettingsPage.LIBRARY)

        composeRule.onNodeWithText("Shortest track").performScrollTo().performClick()
        composeRule.onNodeWithText("1 minute").performClick()

        assertEquals(listOf("length 60"), done)
        composeRule.onNodeWithText("2 minutes").assertDoesNotExist()
    }

    @Test
    fun `the history is cleared only after the question is answered with Clear`() {
        show(SettingsPage.DATA)

        composeRule.onNodeWithText("Clear history").performScrollTo().performClick()
        composeRule.onNodeWithText("Cancel").performClick()
        val afterCancel = done.toList()
        composeRule.onNodeWithText("Clear history").performScrollTo().performClick()
        composeRule.onNodeWithText("Clear").performClick()

        assertEquals(emptyList<String>(), afterCancel)
        assertEquals(listOf("clear"), done)
    }

    @Test
    fun `a result of Settings is shown as a message`() {
        val events = Channel<SettingsEvent>(Channel.BUFFERED)
        composeRule.setContentWithMessages { SettingsMessages(events.receiveAsFlow()) }

        events.trySend(SettingsEvent.HISTORY_CLEARED)
        composeRule.onNodeWithText("History cleared").assertIsDisplayed()
        events.trySend(SettingsEvent.LIBRARY_SCANNED)
        composeRule.onNodeWithText("Library scanned").assertIsDisplayed()
    }

    @Test
    fun `the home shows the three groups and the rows with their state`() {
        show(null)

        listOf("Your music", "The app", "Your data").forEach { composeRule.onNodeWithText(it).assertExists() }
        listOf(
            "Cloud storage",
            "Library",
            "Downloads",
            "Playback",
            "Appearance",
            "Backup and history",
            "About",
        ).forEach { composeRule.onNode(hasText(it) and hasClickAction()).assertExists() }
        composeRule.onNodeWithText("Folders, shortest track, rescan").assertExists()
        composeRule.onNodeWithText("Theme: Auto, colour, full screen").assertExists()
        composeRule.onNodeWithText("Privacy, licences, version 1.0").assertExists()
    }

    @Test
    fun `a row of the home reads as one button with its name and its state`() {
        show(null)

        composeRule.onNode(hasClickAction() and hasText("Library") and hasText("Folders, shortest track, rescan"))
            .assertExists()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
    }

    @Test
    fun `a tap on each row of the home opens its page`() {
        show(null)

        SettingsPage.entries.forEach { page ->
            composeRule.onNode(hasText(composeRule.activity.getString(page.title)) and hasClickAction())
                .performScrollTo()
                .performClick()
        }

        assertEquals(SettingsPage.entries.toList(), opened)
    }

    @Test
    fun `the Cloud storage and Downloads rows are hidden with no cloud storage`() {
        show(state, null, hasCloud = false)

        composeRule.onNode(hasText("Cloud storage") and hasClickAction()).assertDoesNotExist()
        composeRule.onNode(hasText("Downloads") and hasClickAction()).assertDoesNotExist()
        composeRule.onNode(hasText("Library") and hasClickAction()).assertExists()
    }

    @Test
    fun `a page shows its rows and not the rows of other pages`() {
        show(SettingsPage.LIBRARY)

        composeRule.onNodeWithText("Hidden folders").assertExists()
        composeRule.onNodeWithText("Shortest track").assertExists()
        composeRule.onNodeWithText("Rescan now").assertExists()
        composeRule.onNodeWithText("Theme").assertDoesNotExist()
        composeRule.onNodeWithText("Fade time").assertDoesNotExist()
    }

    @Test
    fun `the Cloud storage page shows the rows of the extensions`() {
        show(SettingsPage.CLOUD)

        composeRule.onNodeWithText("Cloud row").assertExists()
        composeRule.onNodeWithText("Hidden folders").assertDoesNotExist()
    }

    @Test
    fun `the Playback page shows playback and the About page shows the version`() {
        val page = mutableStateOf(SettingsPage.PLAYBACK)
        composeRule.setContent {
            TaranginiTheme {
                SettingsScreen("Settings", onBackClick = {
                }) { SettingsContent(state, "1.0", actions, page = page.value) }
            }
        }
        composeRule.onNodeWithText("Fade time").assertExists()
        composeRule.onNodeWithText("Car mode").assertExists()

        page.value = SettingsPage.ABOUT

        composeRule.onNodeWithText("1.0").assertExists()
        composeRule.onNodeWithText("Privacy policy").assertExists()
        composeRule.onNodeWithText("Fade time").assertDoesNotExist()
    }

    @Test
    fun `the Backup and history page has the history row`() {
        show(SettingsPage.DATA)

        composeRule.onNodeWithText("Clear history").assertExists()
    }

    @Test
    fun `the back arrow of a page leads back`() {
        var backs = 0
        composeRule.setContent {
            TaranginiTheme {
                SettingsScreen("Library", onBackClick = { backs++ }) {
                    SettingsContent(state, "1.0", actions, page = SettingsPage.LIBRARY)
                }
            }
        }

        composeRule.onNodeWithText("Library").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").performClick()

        assertEquals(1, backs)
    }

    @Test
    @Config(qualifiers = "+h2400dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `the home and every page pass the accessibility checks`() {
        val page = mutableStateOf<SettingsPage?>(null)
        composeRule.setContent {
            TaranginiTheme {
                SettingsScreen("Settings", onBackClick = {}) {
                    SettingsContent(state, "1.0", actions, page = page.value, hasCloud = true)
                }
            }
        }
        composeRule.checkAccessibility()
        SettingsPage.entries.forEach {
            page.value = it
            composeRule.waitForIdle()
            composeRule.checkAccessibility()
        }
    }

    @Test
    fun `with the largest font a row of the home is not cut`() {
        RuntimeEnvironment.setFontScale(2f)
        show(null)

        composeRule.onNodeWithText("Folders, shortest track, rescan").performScrollTo().assertIsDisplayed()
    }

    // A tall window shows every card, so no text is cut by the edge of the screen.
    @Test
    @Config(qualifiers = "+h2400dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `the screen passes the accessibility checks`() {
        show(SettingsPage.PLAYBACK)

        composeRule.checkAccessibility()
    }

    @Test
    @Config(qualifiers = "+h2400dp-night")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `the screen passes the accessibility checks in the dark look`() {
        show(SettingsPage.APPEARANCE)

        composeRule.checkAccessibility()
    }
}
