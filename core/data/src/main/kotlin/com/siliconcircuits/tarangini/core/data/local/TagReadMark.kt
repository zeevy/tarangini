/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.local

/**
 * The marks a scan writes into the change time of a song whose tags it has to read again, or gave up
 * on. No real file has a change time below zero, so a mark is never taken for one. The numbers are
 * saved in the database and must not change.
 *
 * A file whose tags cannot be read is marked after the first and the second failed try, so the next
 * scan reads them again. After the third it is given up: the mark then holds the listing time of the
 * file, so a scan can tell that the file has not changed since. A new time reads the file again from
 * the first try.
 */
internal object TagReadMark {
    /** A song whose genre tag was never read, because it was saved before the app read genres. */
    const val GENRE_NOT_READ = -1L

    private const val FAILED_ONCE = -2L
    private const val FAILED_TWICE = -3L

    // A given up mark is at or below this minus the time, so it never meets the marks above.
    private const val GIVEN_UP_OFFSET = 10L

    /** True when [changeTime] is a mark and not a time. */
    fun isMark(changeTime: Long): Boolean = changeTime < 0

    /** The mark of a file given up while the listing showed [listed] as its change time. */
    fun givenUp(listed: Long): Long = -listed - GIVEN_UP_OFFSET

    /** The mark of a file whose tags failed again, from the [stored] change time and the [listed] one. */
    fun afterFailure(stored: Long?, listed: Long): Long = when (stored) {
        FAILED_ONCE -> FAILED_TWICE
        FAILED_TWICE -> givenUp(listed)
        else -> FAILED_ONCE
    }
}
