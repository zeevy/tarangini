/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.artwork

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class JpegScalerTest {
    private val scaler = JpegScaler()

    private fun encoded(width: Int, height: Int, format: Bitmap.CompressFormat): ByteArray =
        ByteArrayOutputStream().also { out ->
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).compress(format, 90, out)
        }.toByteArray()

    private fun sizeOf(jpeg: ByteArray) = BitmapFactory.Options().also {
        it.inJustDecodeBounds = true
        BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, it)
    }

    @Test
    fun `a large picture is made at most 600 pixels on its longest side`() {
        val scaled = requireNotNull(scaler.scale(encoded(2400, 1200, Bitmap.CompressFormat.JPEG)))

        val size = sizeOf(scaled)
        assertEquals("image/jpeg", size.outMimeType)
        assertEquals(600, size.outWidth)
        assertEquals(300, size.outHeight)
    }

    @Test
    fun `a JPEG that is small enough is kept as it is`() {
        val small = encoded(600, 600, Bitmap.CompressFormat.JPEG)

        assertArrayEquals(small, scaler.scale(small))
    }

    @Test
    fun `a PNG becomes a JPEG`() {
        val scaled = requireNotNull(scaler.scale(encoded(300, 300, Bitmap.CompressFormat.PNG)))

        assertEquals("image/jpeg", sizeOf(scaled).outMimeType)
    }

    @Test
    fun `bytes that are no picture give null`() {
        assertNull(scaler.scale("not a picture".toByteArray()))
        assertTrue(scaler.scale(ByteArray(0)) == null)
    }
}
