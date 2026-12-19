/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.testing.storage

import com.siliconcircuits.tarangini.core.domain.storage.StorageSource

/** The fake keeps the rules of a real source, so tests that use it say true things. */
class FakeStorageSourceContractTest : StorageSourceContract() {
    private val source = FakeStorageSource()

    override fun sourceWith(files: Map<String, ByteArray>): StorageSource = source.apply {
        files.forEach { (path, bytes) -> put(path, bytes) }
    }

    override fun removeFile(name: String) = source.remove(name)

    override fun makeUnreadable() {
        source.failing = true
    }
}
