/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.storage

/**
 * Gives the storage sources of one kind, such as one for each S3 account. A module adds its
 * provider to the Hilt set with `@IntoSet`.
 *
 * Every source needs an id of its own, as the order of the providers is not fixed. A provider must
 * keep listing a source that is not ready, such as one whose sign-in is still loading: the next scan
 * takes the songs of a source that is not listed out of the library.
 */
fun interface StorageProvider {
    /** The sources of this kind as they are now. It is asked often, so it must not block. */
    fun sources(): List<StorageSource>
}
