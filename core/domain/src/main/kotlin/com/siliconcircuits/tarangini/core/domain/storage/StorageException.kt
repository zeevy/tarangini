/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.storage

import java.io.IOException

/**
 * A storage source refused a request for a known [problem]. It is an [IOException], so code that
 * only knows "cannot be read now" still keeps the songs and tries again later.
 *
 * The message must never hold a key, a token or a signed address: the player may log it.
 */
class StorageException(val problem: StorageProblem, message: String, cause: Throwable? = null) :
    IOException(message, cause)

/** The problem of the first [StorageException] in this failure or its causes, or null when there is none. */
fun Throwable.storageProblem(): StorageProblem? =
    generateSequence(this) { it.cause }.take(MAX_CAUSES).filterIsInstance<StorageException>().firstOrNull()?.problem

// A cause chain can loop; ten steps is far more than any real chain.
private const val MAX_CAUSES = 10
