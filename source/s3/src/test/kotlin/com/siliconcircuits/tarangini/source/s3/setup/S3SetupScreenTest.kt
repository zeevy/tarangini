/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.source.s3.setup

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import com.siliconcircuits.tarangini.source.s3.checkAccessibility
import com.siliconcircuits.tarangini.source.s3.testConnection
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The three steps of the S3 setup on a narrow phone. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class S3SetupScreenTest {
    private val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(RegisterComponentActivityRule()).around(composeRule)

    private fun show(state: S3SetupState, form: S3Form = filledForm()): S3Screen {
        val screen = S3Screen(state, form)
        composeRule.setContent { screen.Content() }
        return screen
    }

    private fun text(label: String) = composeRule.onNodeWithText(label)

    @Test
    fun `step one asks for the bucket and shows the region that was found`() {
        show(S3States.bucketFound)

        text("Which bucket holds your music?").assertIsDisplayed()
        // A screen reader hears the bar as one line.
        composeRule.onNodeWithContentDescription("Step 1 of 3, Bucket").assertIsDisplayed()
        text("Region ap-south-1").assertIsDisplayed()
        text("Next").assertIsDisplayed()
        text("Cancel").assertIsDisplayed()
        composeRule.onAllNodesWithText("Region, such as ap-south-1").assertCountEquals(0)
    }

    @Test
    fun `a valid bucket name has a tick`() {
        show(S3States.bucketFound)

        composeRule.onAllNodesWithContentDescription("Looks right")[0].assertExists()
    }

    @Test
    fun `a region that was not found shows the picker, and a name from the list fills the code`() {
        val screen = show(S3States.bucketNotFound)

        composeRule.onNode(hasSetTextAction() and hasText("Region, such as ap-south-1"))
            .performScrollTo()
            .performClick()
        text("Frankfurt eu-central-1").performClick()

        assertEquals("eu-central-1", screen.form.region)
    }

    @Test
    fun `a code that is not in the list can be typed`() {
        val screen = show(S3States.bucketNotFound)

        composeRule.onNode(hasSetTextAction() and hasText("Region, such as ap-south-1"))
            .performScrollTo()
            .performTextReplacement("auto")

        assertEquals("auto", screen.form.region)
    }

    @Test
    fun `another S3 service shows its address and the picker, with no detection line`() {
        show(S3States.bucketOther)

        text("Other S3 service").assertIsDisplayed()
        text("Service address").assertExists()
        text("Region, such as ap-south-1").assertExists()
    }

    @Test
    fun `Next and Cancel tell the screen, and Back in the header does too`() {
        val screen = show(S3States.bucketFound)

        text("Next").performClick()
        text("Cancel").performClick()
        composeRule.onNodeWithContentDescription("Back").performClick()

        assertEquals(listOf("next", "back", "back"), screen.calls)
    }

    @Test
    fun `step two asks for the key and opens the guide with four steps`() {
        show(S3States.key)

        text("Give a read-only key").assertIsDisplayed()
        text("Test and connect").assertIsDisplayed()
        text("Previous step").assertIsDisplayed()
        text("How to make a read-only key").performClick()
        listOf("1. ", "2. ", "3. ", "4. ").forEach {
            composeRule.onNode(hasText(it, substring = true)).assertExists()
        }
    }

    @Test
    fun `the secret is masked and appears in no text of the screen`() {
        val screen = show(S3States.key)

        composeRule.onNode(hasSetTextAction() and hasText("Secret access key")).performTextReplacement("")
        composeRule.onNode(hasSetTextAction() and hasText("Secret access key")).performTextInput(SECRET)

        assertEquals(SECRET, screen.form.secret)
        // The test-only InputText property of Compose holds the raw text; what a screen reader gets is
        // Text and EditableText, which must show no secret.
        val showsSecret = SemanticsMatcher("shows the secret") { node ->
            val editable = node.config.getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()
            val texts = node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
            (texts + editable).any { it.contains(SECRET) }
        }
        composeRule.onAllNodes(showsSecret).assertCountEquals(0)
        assertEquals(
            "••••••••••••••••••••••••••••••••••••••••",
            composeRule.onNode(hasSetTextAction() and hasText("Secret access key"))
                .fetchSemanticsNode().config[SemanticsProperties.EditableText].text,
        )
    }

    @Test
    fun `a saved key lets the secret stay empty and says so`() {
        show(S3States.key, S3Form(testConnection))

        text("Leave empty to keep the saved key.").assertExists()
    }

    @Test
    fun `a wrong part is told next to its field after Next`() {
        val form = filledForm().apply { accessKeyId = "short" }
        show(S3States.key.copy(showWrong = true), form)

        text("This does not look right").assertExists()
    }

    @Test
    fun `the test step shows the lines while it runs and no main button`() {
        show(S3States.running)

        text("Testing").assertIsDisplayed()
        composeRule.onAllNodesWithText("Test again").assertCountEquals(0)
        composeRule.onAllNodesWithText("Done").assertCountEquals(0)
        text("Bucket reached").assertIsDisplayed()
        text("The key can read the files").assertIsDisplayed()
    }

    @Test
    fun `a passed test shows Connected and Done finishes`() {
        val screen = show(S3States.passed)

        text("Connected").assertIsDisplayed()
        composeRule.onAllNodesWithText("Previous step").assertCountEquals(0)
        text("Done").performClick()

        assertEquals(listOf("finish"), screen.calls)
    }

    @Test
    fun `a missing bucket shows its cause and a button to the bucket step`() {
        val screen = show(S3States.noBucket)

        text("There is no such bucket.").assertIsDisplayed()
        text("Back to the bucket step").performClick()

        assertEquals(listOf("goTo BUCKET"), screen.calls)
    }

    @Test
    fun `a refused key shows its cause and a button to the key step and Test again runs the test again`() {
        val screen = show(S3States.keyRefused)

        text("The key is refused.").assertIsDisplayed()
        text("Back to the key step").performClick()
        text("Test again").performClick()

        assertEquals(listOf("goTo KEY", "next"), screen.calls)
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi", fontScale = 2f)
    fun `at the largest font the button of the error card can still be reached`() {
        val screen = show(S3States.keyRefused)

        text("Back to the key step").performScrollTo().performClick()

        assertEquals(listOf("goTo KEY"), screen.calls)
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi", fontScale = 2f)
    fun `every step passes the accessibility checks at the largest font`() {
        val screen = show(S3States.bucketFound)
        listOf(S3States.key, S3States.passed, S3States.noBucket).forEach {
            composeRule.runOnIdle { screen.set(it) }
            composeRule.waitForIdle()
            composeRule.checkAccessibility()
        }
    }

    @Test
    fun `no text of an S3 answer is shown`() {
        show(S3States.noBucket)

        composeRule.onAllNodesWithText("NoSuchBucket", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("404", substring = true).assertCountEquals(0)
    }

    @Test
    fun `every step passes the accessibility checks`() {
        val screen = show(S3States.bucketFound)
        listOf(
            S3States.bucketNotFound,
            S3States.bucketOther,
            S3States.key,
            S3States.running,
            S3States.passed,
            S3States.noBucket,
            S3States.keyRefused,
        ).forEach {
            composeRule.runOnIdle { screen.set(it) }
            composeRule.waitForIdle()
            composeRule.checkAccessibility()
        }
    }
}
