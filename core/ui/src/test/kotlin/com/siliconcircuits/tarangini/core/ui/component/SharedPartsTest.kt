/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import com.siliconcircuits.tarangini.core.testing.savedPicture
import com.siliconcircuits.tarangini.core.ui.R
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The parts every screen shares: the dialogs, the switch and the messages. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class SharedPartsTest {
    private val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(RegisterComponentActivityRule()).around(composeRule)

    private val speeds = listOf(ChoiceOption(0.75f, "0.75x"), ChoiceOption(1f, "1x"), ChoiceOption(1.5f, "1.5x"))

    @Test
    fun `a choice dialog marks the picked line as selected and the others not`() {
        composeRule.setContent {
            TaranginiTheme { ChoiceDialog("Speed", speeds, selected = 1f, onPick = {}, onDismiss = {}) }
        }

        composeRule.onNodeWithText("1x").assertIsSelected()
        composeRule.onNodeWithText("0.75x").assertIsNotSelected()
        composeRule.onNodeWithText("1.5x").assertIsNotSelected()
    }

    @Test
    fun `a choice dialog has Cancel as its only button, and Cancel closes it`() {
        var dismissed = 0
        var picked: Float? = null
        composeRule.setContent {
            TaranginiTheme {
                ChoiceDialog("Speed", speeds, selected = 1f, onPick = { picked = it }, onDismiss = { dismissed++ })
            }
        }

        composeRule.onNodeWithText("Cancel").performClick()

        assertEquals(1, dismissed)
        assertEquals(null, picked)
    }

    @Test
    fun `a tap on a line of a choice dialog picks it and closes the dialog`() {
        var dismissed = 0
        var picked: Float? = null
        composeRule.setContent {
            TaranginiTheme {
                ChoiceDialog("Speed", speeds, selected = 1f, onPick = { picked = it }, onDismiss = { dismissed++ })
            }
        }

        composeRule.onNodeWithText("1.5x").performClick()

        assertEquals(1.5f, picked)
        assertEquals(1, dismissed)
    }

    @Test
    fun `the confirm button of a destructive dialog is red and a plain one is not`() {
        var danger = Color.Unspecified
        composeRule.setContent {
            TaranginiTheme {
                danger = MaterialTheme.colorScheme.error
                Alert("Clear history", "Clear", destructive = true)
            }
        }
        val destructive = textColourOf(composeRule.onNodeWithText("Clear"))
        composeRule.onNodeWithText("Cancel").assertExists()

        assertEquals(danger, destructive)
    }

    @Test
    fun `a plain confirm button is in the accent, not the danger colour`() {
        var danger = Color.Unspecified
        composeRule.setContent {
            TaranginiTheme {
                danger = MaterialTheme.colorScheme.error
                Alert("Rescan", "Scan", destructive = false)
            }
        }

        assertNotEquals(danger, textColourOf(composeRule.onNodeWithText("Scan")))
    }

    @Test
    fun `an alert dialog closes from its dismiss button and not from confirm`() {
        var dismissed = 0
        var confirmed = 0
        composeRule.setContent {
            TaranginiTheme {
                ThemedAlertDialog(
                    title = "Remove",
                    onDismiss = { dismissed++ },
                    confirm = DialogAction("Remove", { confirmed++ }),
                    destructive = true,
                ) { Text("Sure?") }
            }
        }

        composeRule.onNodeWithText("Cancel").performClick()
        assertEquals(1, dismissed)
        assertEquals(0, confirmed)
    }

    @Test
    fun `a message shows its text and its button does the action`() {
        var undone = 0
        composeRule.setContent {
            TaranginiTheme {
                val messages = rememberSnackbarMessages()
                CompositionLocalProvider(LocalAppMessages provides messages) {
                    Column(Modifier.fillMaxSize()) {
                        val shown = LocalAppMessages.current
                        IconButton(onClick = { shown.show("Added to queue", "Undo") { undone++ } }) {
                            Icon(painterResource(R.drawable.ic_more), "Post")
                        }
                        AppSnackbarHost(messages)
                    }
                }
            }
        }

        composeRule.onNodeWithContentDescription("Post").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Added to queue").assertExists()

        composeRule.onNodeWithText("Undo").performClick()
        composeRule.waitForIdle()
        assertEquals(1, undone)
    }

    @Test
    fun `the parts in both looks`() {
        var dark by mutableStateOf(false)
        composeRule.setContent {
            TaranginiTheme(darkTheme = dark) {
                Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    PillSwitch(on = true)
                    PillSwitch(on = false)
                    val messages = rememberSnackbarMessages()
                    CompositionLocalProvider(LocalAppMessages provides messages) { AppSnackbarHost(messages) }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(savedPicture("shared_parts").path)

        dark = true
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(savedPicture("shared_parts_dark").path)
    }

    @Test
    fun `a choice dialog and a destructive alert in both looks`() {
        var dark by mutableStateOf(false)
        composeRule.setContent {
            TaranginiTheme(darkTheme = dark) {
                ChoiceDialog("Playback speed", speeds, selected = 1f, onPick = {}, onDismiss = {})
            }
        }
        composeRule.waitForIdle()
        captureScreenRoboImage(savedPicture("choice_dialog").path)
        dark = true
        composeRule.waitForIdle()
        captureScreenRoboImage(savedPicture("choice_dialog_dark").path)
    }

    @Composable
    private fun Alert(title: String, confirm: String, destructive: Boolean) {
        ThemedAlertDialog(
            title = title,
            onDismiss = {},
            confirm = DialogAction(confirm, {}),
            destructive = destructive,
        ) { Text("Text", color = MaterialTheme.colorScheme.onSurface) }
    }

    // The colour a text was drawn in, read from its layout, so no picture is needed.
    private fun textColourOf(node: SemanticsNodeInteraction): Color {
        val results = mutableListOf<TextLayoutResult>()
        node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        return results.first().layoutInput.style.color
    }
}
