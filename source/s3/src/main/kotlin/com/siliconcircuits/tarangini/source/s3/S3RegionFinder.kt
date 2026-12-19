/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.source.s3

import java.io.IOException
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Finds the region of an AWS bucket from its name. It sends one HEAD request with no key, so nothing
 * secret leaves the phone; only the bucket name goes to Amazon. S3 puts the region in the header
 * `x-amz-bucket-region` of every answer for a bucket that exists: 200, 301, 307 and 403 all have it.
 *
 * @param address the URL to ask for a bucket; only tests give another one
 */
internal class S3RegionFinder(http: OkHttpClient, private val address: (String) -> HttpUrl = ::awsAddress) {
    // A redirect would only lead to the host of the region, and the header is already in the first answer.
    private val http = http.newBuilder().followRedirects(false).build()

    /** The region of [bucket], or null when S3 gives none or does not answer. */
    fun find(bucket: String): String? {
        val request = Request.Builder().url(address(bucket)).head().build()
        return try {
            http.newCall(request).execute().use { it.header(REGION_HEADER)?.takeIf(REGION::matches) }
        } catch (@Suppress("SwallowedException") failure: IOException) {
            // A failure only leaves the region picker visible, so the cause is not kept.
            null
        }
    }

    private companion object {
        const val REGION_HEADER = "x-amz-bucket-region"
        val REGION = Regex("[a-z0-9-]{1,32}")

        /** A bucket with a dot in its name breaks the certificate of the bucket host, so it goes in the path. */
        fun awsAddress(bucket: String): HttpUrl {
            val url = if ('.' in bucket) "https://s3.amazonaws.com/$bucket" else "https://$bucket.s3.amazonaws.com/"
            return url.toHttpUrl()
        }
    }
}
