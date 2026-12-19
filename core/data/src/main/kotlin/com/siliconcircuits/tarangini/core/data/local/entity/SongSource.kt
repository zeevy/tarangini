/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.local.entity

/** Where a song file lives. The name is stored in the database, so a name never changes. */
internal enum class SongSource {
    /** A file on the phone, found through MediaStore. */
    LOCAL,

    /**
     * A file of a storage source other than the phone, such as a cloud storage. Its source id is
     * its whole `StorageAddress`, so it is also its media address.
     */
    STORAGE,
}
