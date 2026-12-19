/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.siliconcircuits.tarangini.core.domain.download.SongDownload
import com.siliconcircuits.tarangini.core.ui.R

/**
 * The line under the title of a song row.
 *
 * @property text the words, or null for no line
 * @property match the ranges of [text] to mark
 */
internal class SongRowSecondLine(val text: String?, val match: List<IntRange>)

/**
 * The line of a song by [artist]. With [alone] the artist has no place in it, as in a table and on the
 * screen of an album. A [missing] song says that it is not downloaded. [artistMatch] counts from the
 * start of the artist, so it moves with the artist.
 */
@Composable
internal fun secondLine(
    artist: String,
    missing: Boolean,
    alone: Boolean,
    artistMatch: List<IntRange>,
): SongRowSecondLine = when {
    alone -> SongRowSecondLine(
        if (missing) stringResource(R.string.song_not_downloaded) else null,
        emptyList(),
    )

    missing -> {
        val text = stringResource(R.string.song_not_downloaded_by, artist)
        val at = text.indexOf(artist).coerceAtLeast(0)
        SongRowSecondLine(text, artistMatch.map { it.first + at..it.last + at })
    }

    else -> SongRowSecondLine(artist, artistMatch)
}

/** The cloud with a line through it, before "Not downloaded". The words say it, so it has no description. */
@Composable
internal fun OfflineMark(modifier: Modifier = Modifier) {
    Icon(
        painter = painterResource(R.drawable.ic_cloud_off),
        contentDescription = null,
        modifier = modifier.size(OFFLINE_MARK),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** The heart and the cloud after the title of a song row, or null for neither. */
internal fun titleMarks(
    isFavourite: Boolean,
    cloud: Boolean,
    download: SongDownload?,
): (@Composable RowScope.() -> Unit)? = if (isFavourite || cloud) {
    {
        if (isFavourite) LikedMark()
        if (cloud) DownloadMark(download)
    }
} else {
    null
}

private val OFFLINE_MARK = 16.dp
