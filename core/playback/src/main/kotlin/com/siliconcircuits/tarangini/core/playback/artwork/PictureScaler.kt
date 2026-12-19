/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.artwork

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import kotlin.math.max

/** Makes the picture of a cover small enough to keep and to hand to a screen. */
internal fun interface PictureScaler {
    /** The JPEG of [picture] with its longest side at most [SIDE] pixels, or null when it is no picture. */
    fun scale(picture: ByteArray): ByteArray?

    /** The size of a kept cover. */
    companion object {
        /** The longest side of a kept cover, in pixels. */
        const val SIDE = 600
    }
}

/**
 * The scaler of the app. A JPEG that is small enough already is kept as it is, so a cover made for
 * this purpose is not compressed twice. Anything else is decoded in a reduced size, so a large
 * embedded picture never takes its full size in memory.
 */
internal class JpegScaler : PictureScaler {
    override fun scale(picture: ByteArray): ByteArray? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(picture, 0, picture.size, bounds)
        val longest = max(bounds.outWidth, bounds.outHeight)
        return when {
            longest <= 0 -> null
            longest <= PictureScaler.SIDE && bounds.outMimeType == JPEG -> picture
            else -> reduced(picture, longest)
        }
    }

    private fun reduced(picture: ByteArray, longest: Int): ByteArray? {
        val options = BitmapFactory.Options().apply { inSampleSize = sampleFor(longest) }
        val decoded = BitmapFactory.decodeByteArray(picture, 0, picture.size, options) ?: return null
        val factor = PictureScaler.SIDE.toFloat() / max(decoded.width, decoded.height)
        val shown = if (factor < 1f) decoded.scaledBy(factor) else decoded
        return ByteArrayOutputStream().use { out ->
            shown.compress(Bitmap.CompressFormat.JPEG, QUALITY, out)
            out.toByteArray()
        }
    }

    private fun Bitmap.scaledBy(factor: Float): Bitmap = Bitmap.createScaledBitmap(
        this,
        (width * factor).toInt().coerceAtLeast(1),
        (height * factor).toInt().coerceAtLeast(1),
        true,
    )

    // The largest power of two that keeps the picture at least as large as the kept size.
    private fun sampleFor(longest: Int): Int {
        var sample = 1
        while (longest / (sample * 2) >= PictureScaler.SIDE) sample *= 2
        return sample
    }

    private companion object {
        const val JPEG = "image/jpeg"
        const val QUALITY = 85
    }
}
