/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.debug

import com.siliconcircuits.tarangini.core.domain.storage.StorageSource
import com.siliconcircuits.tarangini.core.testing.storage.StorageSourceContract
import java.io.File
import org.junit.Rule
import org.junit.rules.TemporaryFolder

/** The debug folder keeps the rules of a cloud source, so a run on the phone tells the truth about one. */
class DebugFolderSourceContractTest : StorageSourceContract() {
    @get:Rule
    val folder = TemporaryFolder()

    private val root by lazy { File(folder.root, "debug-storage") }

    override fun sourceWith(files: Map<String, ByteArray>): StorageSource {
        files.forEach { (path, bytes) ->
            File(root, path).apply { parentFile?.mkdirs() }.writeBytes(bytes)
        }
        return DebugFolderSource(root)
    }

    override fun removeFile(name: String) {
        File(root, name).delete()
    }

    override fun makeUnreadable() {
        root.deleteRecursively()
    }
}
