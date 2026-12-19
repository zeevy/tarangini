/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.kept

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSink
import androidx.media3.datasource.DataSpec
import java.io.IOException

/**
 * Writes the copy of a song, and gives up quietly when [sink] cannot, such as on a full phone.
 * The copy is then not whole and is removed. The music must not stop for it.
 *
 * @param refuses true for a load that must not be written at all
 */
// The data source classes of Media3 are API that may still change.
@OptIn(UnstableApi::class)
internal class SparingDataSink(private val sink: DataSink, private val refuses: (DataSpec) -> Boolean = { false }) :
    DataSink {
    private var broken = false

    override fun open(dataSpec: DataSpec) {
        broken = refuses(dataSpec)
        if (!broken) attempt { sink.open(dataSpec) }
    }

    override fun write(buffer: ByteArray, offset: Int, length: Int) {
        if (!broken) attempt { sink.write(buffer, offset, length) }
    }

    override fun close() = attempt { sink.close() }

    // The failure only means there is no copy of this song, and there is nobody to tell.
    @Suppress("SwallowedException")
    private fun attempt(write: () -> Unit) {
        try {
            write()
        } catch (failure: IOException) {
            broken = true
        }
    }
}
