/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.siliconcircuits.tarangini.core.domain.library.SourceStats
import com.siliconcircuits.tarangini.core.domain.storage.StorageProblem
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import com.siliconcircuits.tarangini.core.testing.savedPicture
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The line on the card of a storage source whose last scan was refused. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class StorageProblemRowTest {
    private val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(RegisterComponentActivityRule()).around(composeRule)

    private fun card(problem: StorageProblem) = composeRule.setContent {
        TaranginiTheme {
            SettingsSection(
                "Cloud storage",
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer),
            ) {
                SettingsRow("Amazon S3", "Bucket my-songs", onClick = null)
                StorageProblemRow(problem)
                SourceStatsRow(SourceStats(songs = 120, albums = 12, artists = 8, lastScanMs = null))
            }
        }
    }

    @Test
    fun `a refused key says sign in again, and what to do`() {
        card(StorageProblem.SIGN_IN_NEEDED)

        composeRule.onNodeWithText("Sign in again", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("The storage refused the key. Tap Edit and enter it again.", useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onRoot().captureRoboImage(savedPicture("storage_problem_sign_in").path)
    }

    @Test
    fun `a refused read says access denied`() {
        card(StorageProblem.NOT_ALLOWED)

        composeRule.onNodeWithText("Access denied", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "+night")
    fun `a refused key in the dark look`() {
        card(StorageProblem.SIGN_IN_NEEDED)

        composeRule.onRoot().captureRoboImage(savedPicture("storage_problem_sign_in_dark").path)
        composeRule.checkAccessibility()
    }

    @Test
    @Config(fontScale = 2f, qualifiers = "w320dp-h640dp-xhdpi")
    fun `a limit at the largest font`() {
        card(StorageProblem.LIMIT)

        composeRule.onRoot().captureRoboImage(savedPicture("storage_problem_limit_largest_font").path)
        composeRule.checkAccessibility()
    }
}
