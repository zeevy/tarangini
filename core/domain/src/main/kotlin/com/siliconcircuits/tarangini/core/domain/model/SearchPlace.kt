/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.model

/** Where the songs of a search come from. */
enum class SearchPlace {
    /** Every song of the library. */
    ALL,

    /** Only songs that are files on the phone. */
    PHONE,

    /** Only songs of a cloud storage, downloaded or not. */
    CLOUD,

    /** Only cloud songs that are downloaded, so they play with no network. */
    DOWNLOADED,
}
