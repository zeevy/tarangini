/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library.permission

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.github.takahirom.roborazzi.captureRoboImage
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import com.siliconcircuits.tarangini.core.testing.savedPicture
import com.siliconcircuits.tarangini.core.ui.extension.LocalCloudSetup
import com.siliconcircuits.tarangini.core.ui.extension.offered
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import com.siliconcircuits.tarangini.feature.library.NamedCloudSetup
import com.siliconcircuits.tarangini.feature.library.checkAccessibility
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Welcome and Access needed in Night and Day, at the size of the design, and at the largest font. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class AudioPermissionScreenshotTest {
    private val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(RegisterComponentActivityRule()).around(composeRule)

    @Test
    @Config(qualifiers = "+night")
    fun `welcome in Night`() = capture("welcome_night", AudioPermissionState.NOT_ASKED)

    @Test
    fun `welcome in Day`() = capture("welcome_day", AudioPermissionState.NOT_ASKED)

    @Test
    @Config(qualifiers = "+night")
    fun `access needed in Night`() = capture("access_needed_night", AudioPermissionState.DENIED_FOR_GOOD)

    @Test
    fun `access needed in Day`() = capture("access_needed_day", AudioPermissionState.DENIED_FOR_GOOD)

    @Test
    @Config(qualifiers = "+w320dp-h640dp-night")
    fun `access needed on a narrow screen with the largest font`() {
        RuntimeEnvironment.setFontScale(LARGEST_FONT_SCALE)
        capture("access_needed_narrow_largest_font", AudioPermissionState.DENIED_FOR_GOOD)
    }

    @Test
    fun `welcome passes the accessibility checks in Day`() = checked(AudioPermissionState.NOT_ASKED)

    @Test
    @Config(qualifiers = "+night")
    fun `welcome passes the accessibility checks in Night`() = checked(AudioPermissionState.NOT_ASKED)

    @Test
    fun `access needed passes the accessibility checks in Day`() = checked(AudioPermissionState.DENIED)

    @Test
    @Config(qualifiers = "+night")
    fun `access needed passes the accessibility checks in Night`() = checked(AudioPermissionState.DENIED)

    @Test
    fun `welcome has one button for each storage, in their order`() {
        val setups = listOf(NamedCloudSetup("WebDAV", order = 2), NamedCloudSetup("Amazon S3", order = 1)).offered()
        composeRule.setContent {
            TaranginiTheme {
                CompositionLocalProvider(LocalCloudSetup provides setups) { Shown(AudioPermissionState.NOT_ASKED) }
            }
        }

        val first = composeRule.onNodeWithText("Connect Amazon S3").getUnclippedBoundsInRoot()
        val second = composeRule.onNodeWithText("Connect WebDAV").getUnclippedBoundsInRoot()
        assertTrue(first.top < second.top)
    }

    private fun checked(state: AudioPermissionState) {
        composeRule.setContent { TaranginiTheme { Shown(state) } }
        composeRule.checkAccessibility()
    }

    private fun capture(name: String, state: AudioPermissionState) {
        captureRoboImage(savedPicture(name).path) { TaranginiTheme { Shown(state) } }
    }

    @Composable
    private fun Shown(state: AudioPermissionState) {
        AudioPermissionScreen(state = state, onAllow = {}, onOpenSettings = {})
    }
}

private const val PHONE = "w390dp-h844dp-xhdpi"
private const val LARGEST_FONT_SCALE = 2f
