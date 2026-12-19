/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.siliconcircuits.tarangini.core.ui.R

/**
 * The cover picture of a song or an album, as a square with round corners.
 * While the picture loads, and when there is none, it shows the app mark on a tinted tile, so every
 * place that shows a cover looks finished with or without a picture.
 *
 * The picture is decoration next to the title and is not read out. It is
 * loaded in the size of the square, so a list row never holds a large
 * picture in memory.
 *
 * @param artworkUri where the picture is asked for, or null to show the app mark only
 * @param size the side of the square, from [AlbumArtSize]; [Dp.Unspecified] lets [modifier] set it.
 *   A square up to the size of a list row has smaller corners
 */
@Composable
fun AlbumArt(artworkUri: String?, modifier: Modifier = Modifier, size: Dp = AlbumArtSize.List) {
    val colours = MaterialTheme.colorScheme
    val small = size != Dp.Unspecified && size <= AlbumArtSize.List
    BoxWithConstraints(
        modifier = modifier
            .then(if (size == Dp.Unspecified) Modifier else Modifier.size(size))
            .clip(if (small) MaterialTheme.shapes.small else MaterialTheme.shapes.medium)
            .background(colours.primaryContainer)
            // The mark only stands in for a picture; the row says the name already.
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_app_mark),
            contentDescription = null,
            modifier = Modifier.size(minOf(maxWidth, maxHeight) * MARK_SHARE),
            tint = colours.onPrimaryContainer,
        )
        if (artworkUri != null) {
            // The picture lies over the tile. Until it is there, and when it fails, it draws nothing.
            AsyncImage(
                model = artworkUri,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

/** The sizes a cover picture is shown in. A screen that needs another size adds it here. */
object AlbumArtSize {
    /** In a row of a list. */
    val List = TileSize

    /** In the header of the album screen. */
    val Header = 112.dp
}

private const val MARK_SHARE = 0.46f
