/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.player.nowplaying

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.siliconcircuits.tarangini.core.ui.theme.taranginiColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Shuffle and Repeat show that they are on by a round ground behind the icon, not by the icon colour alone. */
class ModeKeyTest {
    private val schemes = listOf(false, true).map { taranginiColorScheme(it) }

    @Test
    fun `a key that is on has the ground of the current tab`() {
        schemes.forEach { assertEquals(it.secondaryContainer, modeKeyGround(true, it)) }
    }

    @Test
    fun `a key that is off has no ground`() {
        schemes.forEach { assertEquals(Color.Transparent, modeKeyGround(false, it)) }
    }

    @Test
    fun `the icon of a key that is on reads on its ground`() {
        schemes.forEach {
            val icon = modeKeyIcon(true, it)
            val ground = modeKeyGround(true, it)
            val ratio = (maxOf(icon.luminance(), ground.luminance()) + 0.05f) /
                (minOf(icon.luminance(), ground.luminance()) + 0.05f)
            assertTrue("contrast $ratio", ratio >= 4.5f)
        }
    }

    @Test
    fun `a key that is on and a key that is off differ in the ground and in the icon`() {
        schemes.forEach {
            assertTrue(modeKeyGround(true, it) != modeKeyGround(false, it))
            assertTrue(modeKeyIcon(true, it) != modeKeyIcon(false, it))
        }
    }
}
