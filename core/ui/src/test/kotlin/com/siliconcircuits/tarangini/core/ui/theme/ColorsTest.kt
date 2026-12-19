/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorsTest {
    private val schemes = mapOf("Light" to taranginiColorScheme(false), "Night" to taranginiColorScheme(true))

    @Test
    fun `the schemes are the indigo ones of the design`() {
        assertEquals(Color(0xFF5257A2), taranginiColorScheme(false).primary)
        assertEquals(Color(0xFFC3C0FE), taranginiColorScheme(true).primary)
        assertEquals(Color(0xFFE9E8F2), taranginiColorScheme(false).surfaceContainer)
        assertEquals(Color(0xFF16161D), taranginiColorScheme(true).surfaceContainer)
    }

    @Test
    fun `text on every filled colour and every surface meets WCAG AA contrast`() {
        schemes.forEach { (where, scheme) ->
            with(scheme) {
                val filled = mapOf(
                    "onPrimary" to (onPrimary to primary),
                    "onPrimaryContainer" to (onPrimaryContainer to primaryContainer),
                    "onSecondaryContainer" to (onSecondaryContainer to secondaryContainer),
                    "onTertiaryContainer" to (onTertiaryContainer to tertiaryContainer),
                    "onSecondary" to (onSecondary to secondary),
                    "onTertiary" to (onTertiary to tertiary),
                    "onError" to (onError to error),
                    "onErrorContainer" to (onErrorContainer to errorContainer),
                    "primary on secondaryContainer" to (primary to secondaryContainer),
                    "inverseOnSurface on inverseSurface" to (inverseOnSurface to inverseSurface),
                    "inversePrimary on inverseSurface" to (inversePrimary to inverseSurface),
                )
                val grounds = mapOf(
                    "surface" to surface,
                    "surfaceContainerLow" to surfaceContainerLow,
                    "surfaceContainer" to surfaceContainer,
                    "surfaceContainerHigh" to surfaceContainerHigh,
                    "surfaceContainerHighest" to surfaceContainerHighest,
                )
                val onGrounds = grounds.flatMap { (name, ground) ->
                    listOf(
                        "onSurface on $name" to (onSurface to ground),
                        "onSurfaceVariant on $name" to (onSurfaceVariant to ground),
                        "primary on $name" to (primary to ground),
                        "error on $name" to (error to ground),
                        "tertiary on $name" to (tertiary to ground),
                    )
                }
                assertContrast(where, filled + onGrounds, WCAG_AA)
            }
        }
    }

    private fun assertContrast(where: String, pairs: Map<String, Pair<Color, Color>>, least: Float) {
        pairs.forEach { (name, colours) ->
            val lighter = maxOf(colours.first.luminance(), colours.second.luminance())
            val darker = minOf(colours.first.luminance(), colours.second.luminance())
            val ratio = (lighter + LUMINANCE_OFFSET) / (darker + LUMINANCE_OFFSET)
            assertTrue("$where: $name has contrast $ratio, below $least", ratio >= least)
        }
    }

    private companion object {
        const val WCAG_AA = 4.5f
        const val LUMINANCE_OFFSET = 0.05f
    }
}
