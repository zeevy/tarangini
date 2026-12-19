/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.siliconcircuits.tarangini.core.domain.download.DownloadState
import com.siliconcircuits.tarangini.core.domain.download.SongDownload
import com.siliconcircuits.tarangini.core.domain.download.canDownload
import com.siliconcircuits.tarangini.core.domain.model.Album
import com.siliconcircuits.tarangini.core.domain.model.Artist
import com.siliconcircuits.tarangini.core.domain.model.Folder
import com.siliconcircuits.tarangini.core.domain.model.Genre
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.ui.R
import com.siliconcircuits.tarangini.core.ui.extension.LocalArtistPhotos
import com.siliconcircuits.tarangini.core.ui.theme.Spacing

/**
 * One song in a list: the cover, the title with small marks (a heart for a favourite, a cloud
 * for a cloud song), the artist and the length, and the menu button. A tap plays it; the menu button
 * or a long press opens the song menu. Every list of songs uses this row, so a song looks and
 * behaves the same everywhere. The row of the song that plays is lit and has level bars. While the
 * phone is offline, a cloud song that is not downloaded is dimmed and says so; a tap still tries it.
 *
 * @param inTable true in the songs table of a wide screen: the artist and the album then stand in
 *   columns of their own, under the titles of [SongTableHeader]
 * @param titleMatch ranges of the title to mark, as the words a search found
 * @param artistMatch ranges of the artist to mark
 * @param ofAlbum true on the screen of an album: there is no cover and no artist, only the track number
 *   (or the level bars while it plays), the title and the length
 * @param number the number shown at the start of a row of an album
 */
@Composable
fun SongRow(
    song: Song,
    actions: SongRowActions,
    modifier: Modifier = Modifier,
    inTable: Boolean = false,
    titleMatch: List<IntRange> = emptyList(),
    artistMatch: List<IntRange> = emptyList(),
    ofAlbum: Boolean = false,
    number: Int? = null,
    handle: (@Composable () -> Unit)? = null,
    menuExtras: List<SongMenuExtra> = emptyList(),
) {
    val artist = song.artist.ifEmpty { stringResource(R.string.unknown_artist) }
    val favourites by actions.favourites.collectAsState()
    val isFavourite = song.id in favourites
    val playing by actions.playing.collectAsState()
    val download = actions.downloads?.let { pick -> pick.states.collectAsState().value[song.mediaUri] }
    var menuShown by rememberSaveable { mutableStateOf(false) }
    // Every cloud song has the mark, so a person sees which songs need the network.
    val cloud = actions.downloads != null && canDownload(song)
    val offline by actions.offline.collectAsState()
    val missing = offline && cloud && download?.state != DownloadState.DONE
    val second = secondLine(artist, missing, alone = inTable || ofAlbum, artistMatch)
    // A dimmed row has the cloud with a line through it under the title; a running or failed download stays.
    val cloudMark = cloud && (!missing || download != null)
    LookRow(
        title = song.title,
        sub = second.text,
        onClick = { actions.onPlay(song) },
        clickLabel = stringResource(R.string.action_play),
        lead = {
            if (ofAlbum) {
                TrackNumber(number, isCurrent = song.mediaUri == playing)
            } else {
                AlbumArt(
                    artworkUri = song.artworkUri,
                    modifier = if (missing) Modifier.alpha(DIMMED_COVER) else Modifier,
                    size = ROW_COVER,
                )
            }
        },
        modifier = modifier,
        meta = formatDuration(song.durationMs).ifEmpty { null },
        isCurrent = song.mediaUri == playing,
        columns = if (inTable) listOf(artist, song.album) else emptyList(),
        metaInline = true,
        bars = !ofAlbum,
        dimmed = missing,
        mark = if (missing) {
            { OfflineMark() }
        } else {
            null
        },
        titleMarks = titleMarks(isFavourite, cloudMark, download),
        titleMatch = titleMatch,
        subMatch = second.match,
        onLongClick = { menuShown = true },
    ) {
        handle?.invoke()
        SongMenuButton(song, onOpen = { menuShown = true })
    }
    SongMenuSheet(song, actions, menuShown, menuExtras) { menuShown = false }
}

/**
 * One album in a list: the cover tile, the title, the artist and how many songs. A tap opens it.
 * [titleMatch] and [artistMatch] are the ranges to mark, as the words a search found.
 */
@Composable
fun AlbumRow(
    album: Album,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    titleMatch: List<IntRange> = emptyList(),
    artistMatch: List<IntRange> = emptyList(),
) {
    val title = album.title.ifEmpty { stringResource(R.string.unknown_album) }
    val artist = album.artist.ifEmpty { stringResource(R.string.unknown_artist) }
    val count = pluralStringResource(R.plurals.song_count, album.songCount, album.songCount)
    LookRow(
        title = title,
        sub = stringResource(R.string.row_two_parts, artist, count),
        onClick = onClick,
        clickLabel = stringResource(R.string.action_open),
        lead = { AlbumArt(artworkUri = album.artworkUri) },
        modifier = modifier,
        titleMatch = titleMatch,
        subMatch = artistMatch,
    ) { OpenArrow() }
}

/**
 * One album as a card of a grid: a large cover, the title, and the artist with the song count. A tap opens it.
 * The card takes the width it is given.
 */
@Composable
fun AlbumTile(album: Album, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val title = album.title.ifEmpty { stringResource(R.string.unknown_album) }
    val artist = album.artist.ifEmpty { stringResource(R.string.unknown_artist) }
    val count = pluralStringResource(R.plurals.song_count, album.songCount, album.songCount)
    ContentCard(modifier) {
        Column(
            Modifier
                .clickable(onClickLabel = stringResource(R.string.action_open), onClick = onClick)
                .padding(start = Spacing.small, end = Spacing.small, top = Spacing.small, bottom = Spacing.gap),
        ) {
            AlbumArt(
                artworkUri = album.artworkUri,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                size = Dp.Unspecified,
            )
            Text(
                text = title,
                modifier = Modifier.padding(start = Spacing.small, end = Spacing.small, top = Spacing.gap),
                style = MaterialTheme.typography.titleMedium,
                maxLines = rowTextLines(),
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.row_two_parts, artist, count),
                modifier = Modifier.padding(horizontal = Spacing.small),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = rowTextLines(),
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * One artist in a list: a round tile with the photo or the first letters, the name and how many songs.
 * A tap opens the artist. [nameMatch] is the range of the name to mark, as the words a search found.
 */
@Composable
fun ArtistRow(
    artist: Artist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    nameMatch: List<IntRange> = emptyList(),
) {
    val name = artist.name.ifEmpty { stringResource(R.string.unknown_artist) }
    val photos = LocalArtistPhotos.current
    LookRow(
        title = name,
        sub = pluralStringResource(R.plurals.song_count, artist.songCount, artist.songCount),
        onClick = onClick,
        clickLabel = stringResource(R.string.action_open),
        lead = {
            IconTile(icon = null, initials = initialsOf(name), round = true, photo = photos[artist.name]?.uri)
        },
        modifier = modifier,
        titleMatch = nameMatch,
    ) { OpenArrow() }
}

/**
 * One artist as a full width card: a square tile on the left, the name and how many songs on the right.
 * A tap opens the artist. The tile has the photo the person keeps for the artist, or the first letters.
 * It never has the cover of an album: that often shows the actors of a film, not the singer.
 */
@Composable
fun ArtistCard(artist: Artist, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val name = artist.name.ifEmpty { stringResource(R.string.unknown_artist) }
    ContentCard(modifier.fillMaxWidth().padding(vertical = ArtistCardGap)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = stringResource(R.string.action_open), onClick = onClick)
                .padding(Spacing.small),
            horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ArtistTile(initialsOf(name), LocalArtistPhotos.current[artist.name]?.uri, ArtistPhotoSize)
            Column(Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = rowTextLines(),
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = listOf(
                        pluralStringResource(R.plurals.song_count, artist.songCount, artist.songCount),
                        pluralStringResource(R.plurals.album_count, artist.albumCount, artist.albumCount),
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = rowTextLines(),
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** The side of the letter tile of an artist card. */
private val ArtistPhotoSize = 56.dp

/** The space above and below each artist card, so two cards do not touch. */
private val ArtistCardGap = 4.dp

/** One genre in a list: the name and how many songs. A tap opens the genre. */
@Composable
fun GenreRow(genre: Genre, onClick: () -> Unit, modifier: Modifier = Modifier) {
    LookRow(
        title = genre.name.ifEmpty { stringResource(R.string.unknown_genre) },
        sub = pluralStringResource(R.plurals.song_count, genre.songCount, genre.songCount),
        onClick = onClick,
        clickLabel = stringResource(R.string.action_open),
        lead = { IconTile(painterResource(R.drawable.ic_music_note)) },
        modifier = modifier,
    ) { OpenArrow() }
}

/** One folder in a list. A tap opens it. */
@Composable
fun FolderRow(folder: Folder, onClick: () -> Unit, modifier: Modifier = Modifier) {
    LookRow(
        title = folder.name,
        sub = null,
        onClick = onClick,
        clickLabel = stringResource(R.string.action_open),
        lead = { IconTile(painterResource(R.drawable.ic_folder)) },
        modifier = modifier,
    ) { OpenArrow() }
}

// Only the cover is faded. The texts keep a colour with enough contrast.
private const val DIMMED_COVER = 0.4f

// The track number of a row of an album, in a column of its own; the bars take its place while it plays.
@Composable
private fun TrackNumber(number: Int?, isCurrent: Boolean) {
    Box(Modifier.width(TRACK_COLUMN), contentAlignment = Alignment.Center) {
        when {
            isCurrent -> PlayingBars()

            number != null -> Text(
                text = number.toString(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

private val TRACK_COLUMN = 24.dp

/** A text of a row. A long one is cut with dots after the lines [rowTextLines] allows. */
@Composable
internal fun OneLine(text: String) {
    Text(text = text, maxLines = rowTextLines(), overflow = TextOverflow.Ellipsis)
}

/** A row with no colour of its own, so the background of the screen shows through the list. */
@Composable
internal fun clearRowColors(): ListItemColors = ListItemDefaults.colors(containerColor = Color.Transparent)

// The same size as the letter tiles of the other rows, so every list lines up.
private val ROW_COVER = TileSize
