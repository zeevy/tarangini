/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.settings.stats

import android.text.format.Formatter
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.siliconcircuits.tarangini.core.domain.stats.DataTotals
import com.siliconcircuits.tarangini.feature.settings.R
import java.text.NumberFormat

/** Text of the numbers on the Your stats page. */
internal fun DataTotals.hasBytes() = streamedLifetime.totalBytes + downloadedLifetime.totalBytes > 0

/** The number with the thousands mark of the language of the phone. */
internal fun number(count: Int): String = NumberFormat.getIntegerInstance().format(count)

/** A size as "1.2 GB" or "350 MB". */
@Composable
internal fun size(bytes: Long): String = Formatter.formatShortFileSize(LocalContext.current, bytes)

/** A time as "126 h 40 min", or "35 min" under an hour. */
@Composable
internal fun duration(ms: Long): String {
    val minutes = ms / MS_PER_MINUTE
    val hours = minutes / MINUTES_PER_HOUR
    return if (hours == 0L) {
        stringResource(R.string.stats_duration_minutes, minutes.toInt())
    } else {
        stringResource(
            R.string.stats_duration_hours,
            NumberFormat.getIntegerInstance().format(hours),
            (minutes % MINUTES_PER_HOUR).toInt(),
        )
    }
}

private const val MS_PER_MINUTE = 60_000L
private const val MINUTES_PER_HOUR = 60L
