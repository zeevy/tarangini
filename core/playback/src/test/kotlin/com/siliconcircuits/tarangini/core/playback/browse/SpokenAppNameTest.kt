/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.browse

import org.junit.Assert.assertEquals
import org.junit.Test

/** The app name the assistant leaves at the end of a spoken request. */
class SpokenAppNameTest {
    @Test
    fun `the app name heard another way is taken off the end`() {
        assertEquals("palms in moonlight", "palms in moonlight on tharangini".withoutAppName())
        assertEquals("Bhairavi", "Bhairavi on Tarangini.".withoutAppName())
        assertEquals("Bhairavi", "Bhairavi ON TARANGNI".withoutAppName())
    }

    @Test
    fun `music on the app name is a request for some music`() {
        assertEquals("", "music on Tarangini".withoutAppName())
        assertEquals("", "some songs on tharangini".withoutAppName())
        assertEquals("", "on tharangini".withoutAppName())
        assertEquals("", "any song on Tarangeeni".withoutAppName())
    }

    @Test
    fun `other words after on stay as they are`() {
        assertEquals("Moonlight on the river", "Moonlight on the river".withoutAppName())
        assertEquals("tarangini on the river", "tarangini on the river".withoutAppName())
        assertEquals("Tarangini", "Tarangini".withoutAppName())
        assertEquals("music", "music".withoutAppName())
        assertEquals("song for tarangini", "song for tarangini".withoutAppName())
        assertEquals("Ripples on Tarangam", "Ripples on Tarangam".withoutAppName())
    }
}
