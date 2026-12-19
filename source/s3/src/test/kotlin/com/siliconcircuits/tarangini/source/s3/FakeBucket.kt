/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.source.s3

import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.RecordedRequest
import okio.Buffer

/**
 * A small S3 bucket for a [mockwebserver3.MockWebServer]: ListObjectsV2 with a prefix and the `/`
 * delimiter, and GET of an object with a range. It answers for the bucket in the path, as
 * [client] calls it. With [failing] every request gets a server error.
 */
internal class FakeBucket(private val bucket: String = testConnection.bucket) : Dispatcher() {
    /** The objects, by key. */
    val objects = sortedMapOf<String, ByteArray>()

    @Volatile
    var failing = false

    override fun dispatch(request: RecordedRequest): MockResponse {
        val segments = request.url.pathSegments
        val key = segments.drop(1).joinToString("/")
        return when {
            failing -> error(HTTP_SERVER_ERROR, "InternalError")

            segments.firstOrNull() != bucket -> notFound("NoSuchBucket")

            key.isEmpty() -> list(
                request.url.queryParameter("prefix").orEmpty(),
                request.url.queryParameter("delimiter"),
            )

            else -> read(key, request.headers["Range"])
        }
    }

    private fun list(prefix: String, delimiter: String?): MockResponse {
        val under = objects.filterKeys { it.startsWith(prefix) }
        val folders = if (delimiter == null) {
            emptyList()
        } else {
            under.keys.map { it.removePrefix(prefix) }.filter { '/' in it }
                .map { prefix + it.substringBefore('/') + "/" }.distinct()
        }
        val files = under.filterKeys { delimiter == null || '/' !in it.removePrefix(prefix) }
        return MockResponse.Builder().body(listing(folders, files.mapValues { it.value.size.toLong() })).build()
    }

    private fun read(key: String, range: String?): MockResponse {
        val bytes = objects[key] ?: return notFound("NoSuchKey")
        val start = range?.substringAfter("bytes=")?.substringBefore('-')?.toIntOrNull() ?: 0
        val end = range?.substringAfter('-')?.toIntOrNull()?.plus(1)?.coerceAtMost(bytes.size) ?: bytes.size
        return MockResponse.Builder()
            .code(HTTP_PARTIAL)
            .addHeader("Content-Range", "bytes $start-${end - 1}/${bytes.size}")
            .body(Buffer().write(bytes.copyOfRange(start, end)))
            .build()
    }

    private fun notFound(code: String) = error(HTTP_NOT_FOUND, code)

    private fun error(status: Int, code: String) =
        MockResponse.Builder().code(status).body("<Error><Code>$code</Code></Error>").build()

    private companion object {
        const val HTTP_PARTIAL = 206
        const val HTTP_NOT_FOUND = 404
        const val HTTP_SERVER_ERROR = 500
    }
}
