/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModuleRulesTest {
    private fun main(from: String, to: String) = ModuleRules.violation(from, to, "implementation")

    @Test
    fun `a feature may use the domain and the shared ui`() {
        assertNull(main(":feature:library", ":core:domain"))
        assertNull(main(":feature:library", ":core:ui"))
    }

    @Test
    fun `a feature may not use another feature`() {
        assertEquals(
            ":feature:library must not depend on :feature:radio",
            main(":feature:library", ":feature:radio"),
        )
    }

    @Test
    fun `a feature may not use the data or playback module`() {
        assertNotNull(main(":feature:radio", ":core:data"))
        assertNotNull(main(":feature:player", ":core:playback"))
    }

    @Test
    fun `the domain depends on nothing`() {
        assertNotNull(main(":core:domain", ":core:data"))
        assertNotNull(main(":core:domain", ":core:ui"))
    }

    @Test
    fun `data and playback use the domain but not each other`() {
        assertNull(main(":core:data", ":core:domain"))
        assertNull(main(":core:playback", ":core:domain"))
        assertNotNull(main(":core:data", ":core:playback"))
        assertNotNull(main(":core:playback", ":core:data"))
    }

    @Test
    fun `the app may use every module`() {
        assertNull(main(":app", ":feature:player"))
        assertNull(main(":app", ":core:data"))
        assertNull(main(":app", ":core:playback"))
    }

    @Test
    fun `the shared fakes are for tests only`() {
        assertNull(ModuleRules.violation(":feature:player", ":core:testing", "testImplementation"))
        assertNotNull(main(":feature:player", ":core:testing"))
        assertNotNull(main(":app", ":core:testing"))
    }

    @Test
    fun `a test configuration still follows the table`() {
        assertNotNull(ModuleRules.violation(":feature:player", ":core:data", "testImplementation"))
    }

    @Test
    fun `a module that is not in the table is refused`() {
        assertEquals(
            ":core:network is not a module in docs/ARCHITECTURE.md",
            main(":core:network", ":core:domain"),
        )
    }

    @Test
    fun `a storage source module may use the domain and the shared ui only`() {
        assertNull(main(":source:s3", ":core:domain"))
        assertNull(main(":source:s3", ":core:ui"))
        assertNotNull(main(":source:s3", ":core:data"))
        assertNotNull(main(":source:s3", ":core:playback"))
        assertNotNull(main(":source:s3", ":feature:library"))
    }

    @Test
    fun `the baseline profile module may use the app only`() {
        assertNull(main(":baselineprofile", ":app"))
        assertNotNull(main(":baselineprofile", ":core:domain"))
        assertNotNull(main(":baselineprofile", ":feature:library"))
    }

    @Test
    fun `only test configurations count as tests`() {
        assertTrue(ModuleRules.isTestConfiguration("testImplementation"))
        assertTrue(ModuleRules.isTestConfiguration("testDebugImplementation"))
        assertTrue(ModuleRules.isTestConfiguration("androidTestImplementation"))
        assertFalse(ModuleRules.isTestConfiguration("implementation"))
        assertFalse(ModuleRules.isTestConfiguration("latestImplementation"))
        assertFalse(ModuleRules.isTestConfiguration("debugImplementation"))
    }

    @Test
    fun `only the app may use a storage source module`() {
        assertNull(main(":app", ":source:s3"))
        assertEquals(":feature:player must not depend on :source:s3", main(":feature:player", ":source:s3"))
        assertNotNull(main(":core:data", ":source:s3"))
        assertNotNull(main(":core:playback", ":source:s3"))
    }

    @Test
    fun `a storage source module that is not in the table is refused`() {
        assertNotNull(main(":app", ":source:unknown"))
        assertNotNull(main(":source:unknown", ":core:domain"))
    }

    @Test
    fun `a feature may not use the player, the database or the HTTP client`() {
        assertEquals(
            ":feature:player must not use androidx.media3:media3-exoplayer",
            ModuleRules.libraryViolation(":feature:player", "androidx.media3", "media3-exoplayer"),
        )
        assertNotNull(ModuleRules.libraryViolation(":feature:library", "androidx.room3", "room3-runtime"))
        assertNotNull(ModuleRules.libraryViolation(":feature:library", "androidx.room", "room-runtime"))
        assertNotNull(ModuleRules.libraryViolation(":feature:settings", "com.squareup.okhttp3", "okhttp"))
    }

    @Test
    fun `the widget may use the Media3 session and no other part of Media3`() {
        assertNull(ModuleRules.libraryViolation(":feature:widget", "androidx.media3", "media3-session"))
        assertNotNull(ModuleRules.libraryViolation(":feature:widget", "androidx.media3", "media3-exoplayer"))
        assertNotNull(ModuleRules.libraryViolation(":feature:player", "androidx.media3", "media3-session"))
    }

    @Test
    fun `other libraries and modules that are no feature are not checked`() {
        assertNull(ModuleRules.libraryViolation(":feature:player", "androidx.compose.ui", "ui"))
        assertNull(ModuleRules.libraryViolation(":core:playback", "androidx.media3", "media3-exoplayer"))
    }

    @Test
    fun `a feature that is not in the table is refused`() {
        assertEquals(
            ":feature:cast is not a module in docs/ARCHITECTURE.md",
            main(":feature:cast", ":core:domain"),
        )
    }
}
