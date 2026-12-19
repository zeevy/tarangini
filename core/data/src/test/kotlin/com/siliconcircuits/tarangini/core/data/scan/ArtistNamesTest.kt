/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.scan

import org.junit.Assert.assertEquals
import org.junit.Test

class ArtistNamesTest {
    @Test
    fun `a comma divides the names`() {
        assertEquals(listOf("Hariprasad Chaurasia", "Ravi Shankar"), artistNames("Hariprasad Chaurasia, Ravi Shankar"))
    }

    @Test
    fun `a semicolon and the zero character divide the names`() {
        assertEquals(listOf("A One", "B Two", "C Three"), artistNames("A One;B Two\u0000C Three"))
    }

    @Test
    fun `feat and ft and featuring divide the names, in any case`() {
        assertEquals(listOf("Singer", "Guest"), artistNames("Singer feat. Guest"))
        assertEquals(listOf("Singer", "Guest"), artistNames("Singer FT. Guest"))
        assertEquals(listOf("Singer", "Guest"), artistNames("Singer Featuring Guest"))
        assertEquals(listOf("Singer", "Guest"), artistNames("Singer feat Guest"))
    }

    @Test
    fun `feat inside brackets divides the names and leaves no bracket`() {
        assertEquals(listOf("Singer", "Guest"), artistNames("Singer (feat. Guest)"))
        assertEquals(listOf("Singer", "Guest One", "Guest Two"), artistNames("Singer [ft. Guest One, Guest Two]"))
    }

    @Test
    fun `a word that only starts like feat stays in the name`() {
        assertEquals(listOf("Feather Band"), artistNames("Feather Band"))
    }

    @Test
    fun `an ampersand and the word and never divide`() {
        assertEquals(listOf("Simon & Garfunkel"), artistNames("Simon & Garfunkel"))
        assertEquals(listOf("Shiv and Hari"), artistNames("Shiv and Hari"))
    }

    @Test
    fun `a slash divides only when every part is long enough`() {
        assertEquals(listOf("AC/DC"), artistNames("AC/DC"))
        assertEquals(listOf("Lata Mangeshkar", "Kishore Kumar"), artistNames("Lata Mangeshkar/Kishore Kumar"))
    }

    @Test
    fun `a name is kept once by its sort key`() {
        assertEquals(listOf("Ravi Shankar"), artistNames("Ravi Shankar, ravi shankar"))
    }

    @Test
    fun `empty parts are dropped and no name gives the empty artist`() {
        assertEquals(listOf("A One"), artistNames(" , A One ,, "))
        assertEquals(listOf(""), artistNames(null))
        assertEquals(listOf(""), artistNames(" , "))
    }

    @Test
    fun `at most ten names of at most 100 characters`() {
        assertEquals(10, artistNames((1..12).joinToString(",") { "Artist $it" }).size)
        assertEquals(100, artistNames("x".repeat(150)).single().length)
    }
}
