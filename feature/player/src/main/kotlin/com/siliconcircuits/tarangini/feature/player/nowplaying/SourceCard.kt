/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.player.nowplaying

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.core.ui.theme.IconSize
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.feature.player.R

/**
 * Where the file of the song is, for a song from a cloud storage: a row with a round icon and one
 * line of text. A downloaded song has a "Remove download" button: it deletes the copy on the phone and
 * never the file in the storage. A song of the phone has no source row, as there is nothing to say.
 *
 * @param place where the file is
 * @param onRemoveDownload removes the download of the song
 */
@Composable
internal fun SourceCard(place: SongPlace, onRemoveDownload: () -> Unit, modifier: Modifier = Modifier) {
    if (place == SongPlace.PHONE) return
    val downloaded = place == SongPlace.DOWNLOADED
    val colours = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
    ) {
        Box(
            Modifier.size(40.dp).background(colours.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(
                    if (downloaded) CoreUiR.drawable.ic_cloud_done else CoreUiR.drawable.ic_cloud,
                ),
                contentDescription = null,
                modifier = Modifier.size(IconSize.action),
                tint = colours.onPrimaryContainer,
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.full_source_title),
                style = MaterialTheme.typography.titleSmall,
                color = colours.onSurface,
            )
            Text(
                text = stringResource(if (downloaded) R.string.full_source_downloaded else R.string.full_source_cloud),
                style = MaterialTheme.typography.bodyMedium,
                color = colours.onSurfaceVariant,
            )
            if (downloaded) {
                // No side padding, so the label starts where the text above it starts.
                TextButton(onClick = onRemoveDownload, contentPadding = PaddingValues(vertical = 8.dp)) {
                    Text(stringResource(R.string.full_source_remove))
                }
            }
        }
    }
}
