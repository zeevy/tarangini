/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// The numbers are saved in the database, so they must never change.
class TagReadMarkTest {
    @Test
    fun `the first two failed reads have their own marks`() {
        assertEquals(-2L, TagReadMark.afterFailure(stored = null, listed = 500))
        assertEquals(-2L, TagReadMark.afterFailure(stored = 400, listed = 500))
        assertEquals(-3L, TagReadMark.afterFailure(stored = -2, listed = 500))
    }

    @Test
    fun `the third failed read gives the file up and keeps its listing time`() {
        assertEquals(-510L, TagReadMark.afterFailure(stored = -3, listed = 500))
        assertEquals(-510L, TagReadMark.givenUp(listed = 500))
    }

    @Test
    fun `every mark is told from a real change time`() {
        assertTrue(TagReadMark.isMark(TagReadMark.GENRE_NOT_READ))
        assertTrue(TagReadMark.isMark(TagReadMark.givenUp(listed = 0)))
        assertFalse(TagReadMark.isMark(0))
    }
}
