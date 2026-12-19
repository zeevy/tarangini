/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.source.s3.setup

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.siliconcircuits.tarangini.core.domain.storage.StorageException
import com.siliconcircuits.tarangini.core.domain.storage.StorageProblem
import com.siliconcircuits.tarangini.source.s3.S3Client
import com.siliconcircuits.tarangini.source.s3.S3Connection
import com.siliconcircuits.tarangini.source.s3.S3Field
import com.siliconcircuits.tarangini.source.s3.S3HttpException
import com.siliconcircuits.tarangini.source.s3.problems
import java.io.FileNotFoundException
import java.io.IOException

/** What the buttons and fields of the setup do. */
internal class S3SetupActions(
    val setBucket: (String) -> Unit,
    val findRegion: () -> Unit,
    val next: () -> Unit,
    val back: () -> Unit,
    val goTo: (S3Step) -> Unit,
    val finish: () -> Unit,
)

/** The three steps of the setup. */
internal enum class S3Step { BUCKET, KEY, TEST }

/** Why a test failed. [fault] is the step that holds the thing to fix. */
internal enum class S3Cause(val fault: S3Step) {
    /** S3 has no such bucket (404). */
    NO_BUCKET(S3Step.BUCKET),

    /** The bucket is there but refuses the key (403). */
    KEY_REFUSED(S3Step.KEY),

    /** No answer came: the address, the region or the network. */
    NO_ANSWER(S3Step.BUCKET),
}

/** What the app knows of the region of the bucket. */
internal sealed interface S3Region {
    /** Not asked yet. */
    data object Idle : S3Region

    data object Detecting : S3Region

    data class Found(val code: String) : S3Region

    /** S3 gave none, so the person picks it. */
    data object NotFound : S3Region
}

/** The test of the third step. */
internal sealed interface S3Test {
    data object Idle : S3Test

    data object Running : S3Test

    /** Both checks passed and the connection is saved. */
    data object Passed : S3Test

    /** [bucketReached] is true when the bucket answered, so only the key is at fault. */
    data class Failed(val cause: S3Cause, val bucketReached: Boolean) : S3Test
}

/** What the setup screen shows, apart from the texts of [S3Form]. */
internal data class S3SetupState(
    val other: Boolean = false,
    val editing: Boolean = false,
    val step: S3Step = S3Step.BUCKET,
    val region: S3Region = S3Region.Idle,
    val test: S3Test = S3Test.Idle,
    /** True after a tap on Next with a wrong part, so the fields tell what is wrong. */
    val showWrong: Boolean = false,
)

/** The texts of the form. Each is plain Compose state, as the text fields need. */
internal class S3Form(connection: S3Connection?) {
    var bucket by mutableStateOf(connection?.bucket.orEmpty())
    var region by mutableStateOf(connection?.region ?: "ap-south-1")
    var endpoint by mutableStateOf(connection?.endpoint.orEmpty())
    var folder by mutableStateOf(connection?.folder.orEmpty())
    var accessKeyId by mutableStateOf(connection?.accessKeyId.orEmpty())

    // The secret is never shown again and never saved with the screen: an empty field keeps the saved one.
    var secret by mutableStateOf("")
    private var kept = connection?.secretAccessKey.orEmpty()

    /** True when a key is saved, so the secret field may stay empty. */
    val hasSavedKey: Boolean get() = kept.isNotEmpty()

    /** The connection of the form. The service address counts only for [other]. */
    fun toConnection(other: Boolean) = S3Connection(
        bucket = bucket.trim(),
        region = region.trim(),
        endpoint = if (other) endpoint.trim().ifEmpty { null } else null,
        folder = folder.trim().trim('/'),
        accessKeyId = accessKeyId.trim(),
        secretAccessKey = secret.ifEmpty { kept },
    )

    /** The parts with the wrong form. For another service the address is needed. */
    fun invalid(other: Boolean): Set<S3Field> {
        val wrong = toConnection(other).problems().toMutableSet()
        if (other && endpoint.isBlank()) wrong += S3Field.ENDPOINT
        return wrong
    }

    /** After a save: the typed secret becomes the saved one and the field is empty again. */
    fun keepSecret() {
        kept = secret.ifEmpty { kept }
        secret = ""
    }
}

/** The result of the test of [connection]: one listing of the folder, as the scan makes. */
internal fun S3Client.test(folder: String): S3Test = try {
    list(if (folder.isEmpty()) "" else "$folder/", maxPages = 1)
    S3Test.Passed
} catch (@Suppress("SwallowedException") failure: FileNotFoundException) {
    // The text of an S3 answer is never shown: it can name parts of the request.
    S3Test.Failed(S3Cause.NO_BUCKET, bucketReached = false)
} catch (@Suppress("SwallowedException") failure: StorageException) {
    // A refused key means the bucket answered. A limit says nothing about the key: try again later.
    if (failure.problem == StorageProblem.LIMIT) {
        S3Test.Failed(S3Cause.NO_ANSWER, bucketReached = false)
    } else {
        S3Test.Failed(S3Cause.KEY_REFUSED, bucketReached = true)
    }
} catch (@Suppress("SwallowedException") failure: S3HttpException) {
    // A refusal with no S3 code still means something answered for the bucket and refused the key.
    if (failure.code == HTTP_UNAUTHORIZED || failure.code == HTTP_FORBIDDEN) {
        S3Test.Failed(S3Cause.KEY_REFUSED, bucketReached = true)
    } else {
        S3Test.Failed(S3Cause.NO_ANSWER, bucketReached = false)
    }
} catch (@Suppress("SwallowedException") failure: IOException) {
    S3Test.Failed(S3Cause.NO_ANSWER, bucketReached = false)
}

private const val HTTP_UNAUTHORIZED = 401
private const val HTTP_FORBIDDEN = 403
