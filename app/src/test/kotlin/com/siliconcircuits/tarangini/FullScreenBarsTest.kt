/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini

import org.junit.Assert.assertEquals
import org.junit.Test

class FullScreenBarsTest {
    private val done = mutableListOf<String>()
    private val bars = FullScreenBars(hide = { done += "hide" }, show = { done += "show" })

    @Test
    fun `switched on, the bars are hidden again on every call`() {
        bars.apply(true)
        bars.apply(true)

        assertEquals(listOf("hide", "hide"), done)
    }

    @Test
    fun `switched off after on, the bars are shown once`() {
        bars.apply(true)
        bars.apply(false)
        bars.apply(false)

        assertEquals(listOf("hide", "show"), done)
    }

    @Test
    fun `off from the start touches nothing, so car mode keeps its own bars`() {
        bars.apply(false)

        assertEquals(emptyList<String>(), done)
    }
}
