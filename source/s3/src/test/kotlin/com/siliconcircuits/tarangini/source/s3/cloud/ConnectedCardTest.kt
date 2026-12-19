/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.source.s3.cloud

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import com.siliconcircuits.tarangini.core.domain.library.SourceStats
import com.siliconcircuits.tarangini.core.domain.storage.StorageProblem
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import com.siliconcircuits.tarangini.core.testing.savedPicture
import com.siliconcircuits.tarangini.core.ui.component.SettingsSection
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import com.siliconcircuits.tarangini.source.s3.checkAccessibility
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The card of a connected cloud storage in Settings. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xhdpi")
class ConnectedCardTest {
    private val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(RegisterComponentActivityRule()).around(composeRule)

    private val calls = mutableListOf<String>()

    private fun show(problem: StorageProblem?) = composeRule.setContent {
        TaranginiTheme {
            SettingsSection(
                "Cloud storage",
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer),
            ) {
                ConnectedCard(
                    name = "My drive",
                    place = "Folder music",
                    stats = SourceStats(songs = 1_240, albums = 96, artists = 41, lastScanMs = null, problem = problem),
                    onEdit = { calls += "edit" },
                    onRemove = { calls += "remove" },
                )
            }
        }
    }

    @Test
    fun `a source whose key was refused says so above its numbers`() {
        show(StorageProblem.SIGN_IN_NEEDED)

        composeRule.onNodeWithText("Sign in again", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onRoot().captureRoboImage(savedPicture("cloud_card_sign_in").path)
        composeRule.checkAccessibility()
    }

    @Test
    fun `remove asks first, with the name of the source, and edit opens the form`() {
        show(problem = null)

        composeRule.onNodeWithText("Edit").performClick()
        composeRule.onNodeWithText("Remove").performClick()
        composeRule.onNodeWithText("Remove My drive?").assertIsDisplayed()
        assertEquals(listOf("edit"), calls)
        // The button of the dialog is the last one drawn.
        composeRule.onAllNodesWithText("Remove").onLast().performClick()

        assertEquals(listOf("edit", "remove"), calls)
    }
}
