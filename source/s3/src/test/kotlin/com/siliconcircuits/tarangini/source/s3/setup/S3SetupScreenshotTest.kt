/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.source.s3.setup

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import com.siliconcircuits.tarangini.core.testing.savedPicture
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A picture of each step of the S3 setup, at the normal font and at the largest font. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xhdpi")
class S3SetupScreenshotTest {
    private val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(RegisterComponentActivityRule()).around(composeRule)

    private fun shot(name: String, state: S3SetupState) {
        val screen = S3Screen(state, filledForm())
        composeRule.setContent { screen.Content() }
        composeRule.onRoot().captureRoboImage(savedPicture(name).path)
    }

    @Test
    fun `step one with the region found`() = shot("s3_step1_found", S3States.bucketFound)

    @Test
    fun `step one with the region picker`() = shot("s3_step1_picker", S3States.bucketNotFound)

    @Test
    fun `step two`() = shot("s3_step2", S3States.key)

    @Test
    fun `step three while it runs`() = shot("s3_step3_running", S3States.running)

    @Test
    fun `step three connected`() = shot("s3_step3_connected", S3States.passed)

    @Test
    fun `step three with a missing bucket`() = shot("s3_step3_no_bucket", S3States.noBucket)

    @Test
    @Config(fontScale = 2f)
    fun `step one at the largest font`() = shot("s3_step1_large", S3States.bucketFound)

    @Test
    @Config(fontScale = 2f)
    fun `step two at the largest font`() = shot("s3_step2_large", S3States.key)

    @Test
    @Config(fontScale = 2f)
    fun `step three at the largest font`() = shot("s3_step3_large", S3States.keyRefused)
}
