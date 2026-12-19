/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.image

import android.app.ActivityManager
import coil3.SingletonImageLoader
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ArtworkLoaderTest {
    private val context = RuntimeEnvironment.getApplication()

    @After
    fun forgetTheLoader() = SingletonImageLoader.reset()

    @Test
    fun `the memory cache takes 6 percent of the memory class`() {
        installArtworkLoader()

        val cache = SingletonImageLoader.get(context).memoryCache ?: error("the loader has no memory cache")
        val memoryClassBytes = context.getSystemService(ActivityManager::class.java).memoryClass * MB

        assertEquals((memoryClassBytes * 0.06).toLong(), cache.maxSize, MB / 10)
    }

    private fun assertEquals(expected: Long, actual: Long, delta: Long) =
        assertEquals(expected.toDouble(), actual.toDouble(), delta.toDouble())

    private companion object {
        const val MB = 1024L * 1024L
    }
}
