/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.backup

/**
 * The copy of the backup that Android takes into the person's Google backup, when that is on in the
 * phone's settings. It is the same text as a backup file. After a new install Android puts the copy
 * back, and the app restores it once it has read the songs of the phone.
 */
interface PhoneBackup {
    /** Follows the scans of the library: each one restores a copy that was put back, or writes a new one. */
    fun start()

    /** Writes the copy again, for example when the person leaves the app. Returns at once. */
    fun saveSoon()
}
