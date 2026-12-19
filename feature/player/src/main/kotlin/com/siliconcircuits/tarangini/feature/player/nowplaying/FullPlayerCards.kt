/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.player.nowplaying

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.domain.model.SongFormat
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.core.ui.component.AlbumArt
import com.siliconcircuits.tarangini.core.ui.component.ContentCard
import com.siliconcircuits.tarangini.core.ui.component.DetailLine
import com.siliconcircuits.tarangini.core.ui.component.addedText
import com.siliconcircuits.tarangini.core.ui.component.formatDuration
import com.siliconcircuits.tarangini.core.ui.component.playedText
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.core.ui.theme.Touch
import com.siliconcircuits.tarangini.feature.player.R

/**
 * "More from" the artist or the album of the song: a row of up to 20 other songs to scroll, and
 * a link ("View all" or "View album", see [viewAllLabel]) for the page of the artist or the album.
 * A tap on a song plays the row from that song.
 * It shows nothing when there is no other song.
 *
 * @param name the artist or the album, shown after "More from"
 * @param second the second line of a song: the album in the artist row, the length in the album row
 * @param onPlay plays the row from the song at the given place
 * @param viewAllLabel the words of the link at the top right
 * @param onViewAll opens the page of the artist or the album
 */
@Composable
internal fun MoreFromRow(
    name: String,
    songs: List<Song>,
    second: @Composable (Song) -> String,
    onPlay: (index: Int) -> Unit,
    onViewAll: () -> Unit,
    modifier: Modifier = Modifier,
    viewAllLabel: String = stringResource(R.string.full_view_all),
) {
    if (songs.isEmpty()) return
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.padding(start = Spacing.medium, end = Spacing.screenMargin),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.full_more_from, name),
                modifier = Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Box(
                modifier = Modifier
                    .heightIn(min = Touch.target)
                    .clickable(role = Role.Button, onClick = onViewAll)
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = viewAllLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                )
            }
        }
        // A lazy row: 20 covers are read only as they scroll into view.
        LazyRow(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = Spacing.screenMargin),
            horizontalArrangement = Arrangement.spacedBy(Spacing.gap),
        ) {
            itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
                SongCover(song, second(song)) { onPlay(index) }
            }
        }
    }
}

@Composable
private fun SongCover(song: Song, second: String, onClick: () -> Unit) {
    val title = song.title.ifEmpty { stringResource(CoreUiR.string.unknown_title) }
    Column(
        modifier = Modifier
            .width(COVER)
            .clickable(
                role = Role.Button,
                onClickLabel = stringResource(R.string.full_play_song, title),
                onClick = onClick,
            ),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AlbumArt(song.artworkUri, size = COVER)
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = second,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * "Song details": the format as tiles, the source row of a song from the cloud, then length, album,
 * artist, track, genre, year, where the file is, how often it played and when it was added.
 * A line with no value is left out. The album line
 * opens the album when [onViewAlbum] is given.
 */
@Composable
internal fun SongDetailsCard(
    details: SongDetails?,
    format: SongFormat?,
    onViewAlbum: (() -> Unit)?,
    onRemoveDownload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (details == null) return
    val song = details.song
    val track = song.trackNumber?.let { number ->
        details.trackTotal?.takeIf { it >= number }
            ?.let { stringResource(R.string.full_track_of, number, it) } ?: number.toString()
    }.orEmpty()
    val place = stringResource(
        when (details.place) {
            SongPlace.PHONE -> R.string.full_place_phone
            SongPlace.CLOUD -> R.string.full_place_cloud
            SongPlace.DOWNLOADED -> R.string.full_place_downloaded
        },
    )
    // A line with no value is left out.
    val lines = listOf(
        DetailText(stringResource(R.string.full_detail_length), formatDuration(song.durationMs), null),
        DetailText(stringResource(R.string.full_detail_album), song.album, onViewAlbum),
        DetailText(stringResource(R.string.full_detail_artist), song.artist, null),
        DetailText(stringResource(R.string.full_detail_track), track, null),
        DetailText(stringResource(R.string.full_detail_genre), details.genres.joinToString(", "), null),
        DetailText(stringResource(R.string.full_detail_year), song.year?.toString().orEmpty(), null),
        DetailText(stringResource(R.string.full_detail_place), place, null),
        DetailText(stringResource(CoreUiR.string.song_played), details.plays?.let { playedText(it) }.orEmpty(), null),
        DetailText(stringResource(CoreUiR.string.song_added), addedText(song.dateAdded), null),
    ).filter { it.value.isNotEmpty() }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = stringResource(R.string.full_details_title),
            modifier = Modifier.padding(horizontal = Spacing.medium).semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        ContentCard(Modifier.padding(horizontal = Spacing.screenMargin)) {
            Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                FormatTiles(format)
                SourceCard(details.place, onRemoveDownload)
                if (details.place !=
                    SongPlace.PHONE
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                lines.forEach { DetailLine(it.label, it.value, onClick = it.onClick) }
            }
        }
    }
}

/** The text of one line of the details. */
private class DetailText(val label: String, val value: String, val onClick: (() -> Unit)?)

private val COVER = 120.dp
