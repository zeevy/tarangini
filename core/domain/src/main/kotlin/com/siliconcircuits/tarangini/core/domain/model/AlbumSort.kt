/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.model

/** The order of the albums list. */
enum class AlbumSort {
    /** By title, A to Z. */
    TITLE,

    /** The album with the newest file first. */
    RECENTLY_ADDED,
}
