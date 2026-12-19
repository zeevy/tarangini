/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A screen that only paints a background must still draw its icons in a colour that reads on it. */
@RunWith(RobolectricTestRunner::class)
class ThemeContentColourTest {
    private val compose = createComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(RegisterComponentActivityRule()).around(compose)

    @Test
    fun `plain content in Night takes the text colour of the surface`() = check(dark = true)

    @Test
    fun `plain content in Light takes the text colour of the surface`() = check(dark = false)

    private fun check(dark: Boolean) {
        var content = Color.Unspecified
        var onSurface = Color.Unspecified
        compose.setContent {
            TaranginiTheme(darkTheme = dark) {
                content = LocalContentColor.current
                onSurface = MaterialTheme.colorScheme.onSurface
            }
        }
        compose.waitForIdle()
        assertEquals(onSurface, content)
    }
}
