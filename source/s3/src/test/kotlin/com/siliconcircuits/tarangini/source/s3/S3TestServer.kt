/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.source.s3

import java.time.Instant
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient

/** A connection that passes every check. */
internal val testConnection = S3Connection(
    bucket = "songs",
    region = "ap-south-1",
    endpoint = null,
    folder = "",
    accessKeyId = "AKIAIOSFODNN7EXAMPLE",
    secretAccessKey = "wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY",
)

/** A client of [connection] that calls [server] over plain HTTP, with the bucket in the path. */
internal fun MockWebServer.client(connection: S3Connection = testConnection) = S3Client(
    connection,
    OkHttpClient(),
    S3Client.BucketBase("http", hostName, port, "/${connection.bucket}"),
    clock = { Instant.parse("2026-12-04T10:00:00Z") },
)

/** A ListObjectsV2 answer with these folders and files (key to size). */
internal fun listing(folders: List<String>, files: Map<String, Long>, nextToken: String? = null) = buildString {
    append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
    append("<ListBucketResult xmlns=\"http://s3.amazonaws.com/doc/2006-03-01/\">")
    append("<Name>songs</Name><IsTruncated>${nextToken != null}</IsTruncated>")
    nextToken?.let { append("<NextContinuationToken>$it</NextContinuationToken>") }
    files.forEach { (key, size) ->
        append("<Contents><Key>$key</Key><LastModified>2026-11-01T08:30:00.000Z</LastModified>")
        append("<ETag>&quot;x&quot;</ETag><Size>$size</Size><StorageClass>STANDARD</StorageClass></Contents>")
    }
    folders.forEach { append("<CommonPrefixes><Prefix>$it</Prefix></CommonPrefixes>") }
    append("</ListBucketResult>")
}
