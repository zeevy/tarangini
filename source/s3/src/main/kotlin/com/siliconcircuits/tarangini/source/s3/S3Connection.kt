/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.source.s3

/**
 * One S3 bucket the person reads songs from.
 *
 * @property region the AWS region, such as `ap-south-1`
 * @property endpoint the host of another S3 service (Cloudflare R2, MinIO, Wasabi) with an optional
 *   port, or null for AWS. It is always reached over HTTPS
 * @property folder the folder in the bucket that holds the songs, or empty for the whole bucket
 */
internal data class S3Connection(
    val bucket: String,
    val region: String,
    val endpoint: String?,
    val folder: String,
    val accessKeyId: String,
    val secretAccessKey: String,
) {
    /** The secret is never part of a log line or an error text. */
    override fun toString() = "S3Connection(bucket=$bucket, region=$region, endpoint=$endpoint, folder=$folder)"
}

/** The first part of a connection that has the wrong form, or null when every part is right. */
internal fun S3Connection.problem(): S3Field? = problems().firstOrNull()

/** Every part of a connection that has the wrong form, in the order of the form. */
internal fun S3Connection.problems(): List<S3Field> = buildList {
    if (!bucket.matches(BUCKET)) add(S3Field.BUCKET)
    if (!region.matches(REGION)) add(S3Field.REGION)
    if (endpoint != null && !endpoint.matches(ENDPOINT)) add(S3Field.ENDPOINT)
    if (folder.length > MAX_FOLDER || folder.startsWith("/") || folder.any { it.isISOControl() }) add(S3Field.FOLDER)
    if (!accessKeyId.matches(ACCESS_KEY)) add(S3Field.ACCESS_KEY)
    val badSecret = secretAccessKey.isEmpty() || secretAccessKey.length > MAX_SECRET ||
        secretAccessKey.any { it.isWhitespace() }
    if (badSecret) add(S3Field.SECRET)
}

/** A part of the connection form. */
internal enum class S3Field { BUCKET, REGION, ENDPOINT, FOLDER, ACCESS_KEY, SECRET }

// The rules of S3 for bucket names, and plain forms for the rest, so nothing odd reaches a URL.
private val BUCKET = Regex("[a-z0-9][a-z0-9.-]{1,61}[a-z0-9]")
private val REGION = Regex("[a-z0-9-]{1,32}")
private val ENDPOINT = Regex("[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)+(:[0-9]{1,5})?")
private val ACCESS_KEY = Regex("[A-Za-z0-9]{16,128}")
private const val MAX_FOLDER = 512
private const val MAX_SECRET = 128
