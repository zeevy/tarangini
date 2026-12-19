/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

@file:Suppress("MatchingDeclarationName")

package com.siliconcircuits.tarangini.core.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.siliconcircuits.tarangini.core.domain.download.DownloadState
import com.siliconcircuits.tarangini.core.domain.download.SongDownload
import com.siliconcircuits.tarangini.core.domain.download.canDownload
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.ui.R
import com.siliconcircuits.tarangini.core.ui.theme.IconSize
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import kotlinx.coroutines.launch

/**
 * What the song menu can do for one song. A null entry is left out of the menu.
 *
 * @property onAddToPlaylist opens the "Add to playlist" dialog; null when there is no playlist work
 * @property onDownload downloads the song, or removes or cancels its download
 * @property onGoToAlbum opens the album of the song
 * @property onGoToArtist opens the artist of the song
 * @property onDetails opens "Song details"
 */
internal class SongMenuActions(
    val onPlayNext: () -> Unit,
    val onAddToQueue: () -> Unit,
    val onToggleFavourite: () -> Unit,
    val onAddToPlaylist: (() -> Unit)? = null,
    val onDownload: (() -> Unit)? = null,
    val onGoToAlbum: (() -> Unit)? = null,
    val onGoToArtist: (() -> Unit)? = null,
    val onDetails: (() -> Unit)? = null,
    val extras: List<SongMenuExtra> = emptyList(),
)

/** A line a screen adds to the menu of a song, such as "Remove from playlist". */
@Immutable
class SongMenuExtra(@param:DrawableRes val icon: Int, val label: String, val onClick: () -> Unit)

/** The button at the end of a song row. It opens the song menu through [onOpen]. */
@Composable
internal fun SongMenuButton(song: Song, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onOpen, modifier = modifier.size(width = MENU_WIDTH, height = 48.dp)) {
        Icon(
            painter = painterResource(R.drawable.ic_more),
            contentDescription = stringResource(R.string.song_menu, song.title),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * The song menu of [song] as a bottom sheet while [shown] is true. Every action closes the sheet
 * first, so the result is in view.
 */
@Composable
fun SongMenuSheet(
    song: Song,
    actions: SongRowActions,
    shown: Boolean,
    extras: List<SongMenuExtra> = emptyList(),
    onDismiss: () -> Unit,
) {
    // The dialog lives out here: it must stay after the sheet has gone.
    var adding by rememberSaveable { mutableStateOf(false) }
    var details by rememberSaveable { mutableStateOf(false) }
    if (shown) {
        SongMenuSheetBody(song, actions, extras, onDismiss, { adding = true }, { details = true })
    }
    if (details) SongDetailsSheet(song, actions.plays) { details = false }
    actions.playlists?.takeIf { adding }?.let { pick -> AddToPlaylistDialog(pick, song.id) { adding = false } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SongMenuSheetBody(
    song: Song,
    actions: SongRowActions,
    extras: List<SongMenuExtra>,
    onDismiss: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDetails: () -> Unit,
) {
    val favourites by actions.favourites.collectAsState()
    val download = actions.downloads?.states?.collectAsState()?.value?.get(song.mediaUri)
    val links = LocalSongLinks.current
    // The menu opens fully, so every entry is in view on a small screen too.
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close: (() -> Unit) -> () -> Unit = { then ->
        {
            scope.launch { sheet.hide() }.invokeOnCompletion {
                onDismiss()
                then()
            }
        }
    }
    val isFavourite = song.id in favourites
    val menu = SongMenuActions(
        onPlayNext = close { actions.onPlayNext(song) },
        onAddToQueue = close { actions.onAddToQueue(song) },
        onToggleFavourite = close { actions.onSetFavourite(song, !isFavourite) },
        onAddToPlaylist = actions.playlists?.let { close(onAddToPlaylist) },
        onDownload = actions.downloads?.takeIf { canDownload(song) }?.let { downloads ->
            val remove = download != null && download.state != DownloadState.FAILED
            close { if (remove) downloads.onRemove(song) else downloads.onDownload(song) }
        },
        onGoToAlbum = links?.takeIf { song.albumId > 0 }?.let { link -> close { link.onOpenAlbum(song) } },
        onGoToArtist = links?.takeIf { song.artistId > 0 }?.let { link -> close { link.onOpenArtist(song) } },
        onDetails = actions.plays?.let { close(onDetails) },
        extras = extras.map { SongMenuExtra(it.icon, it.label, close(it.onClick)) },
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        SongMenuContent(song, isFavourite, download, menu)
    }
}

/** The sheet as it is drawn: the song, a line, then one row for each action. */
@Composable
internal fun SongMenuContent(song: Song, isFavourite: Boolean, download: SongDownload?, actions: SongMenuActions) {
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        SongMenuColumn(song, isFavourite, download, actions)
    }
}

@Composable
private fun SongMenuColumn(song: Song, isFavourite: Boolean, download: SongDownload?, actions: SongMenuActions) {
    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(bottom = Spacing.medium),
    ) {
        SongMenuHeader(song, isFavourite, download)
        HorizontalDivider(Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
        MenuLine(R.drawable.ic_play_next, stringResource(R.string.song_play_next), actions.onPlayNext)
        MenuLine(R.drawable.ic_queue, stringResource(R.string.song_add_to_queue), actions.onAddToQueue)
        MenuLine(
            icon = if (isFavourite) R.drawable.ic_favourite_filled else R.drawable.ic_favourite,
            label = stringResource(if (isFavourite) R.string.song_unlike else R.string.song_like),
            onClick = actions.onToggleFavourite,
        )
        actions.onAddToPlaylist?.let {
            MenuLine(R.drawable.ic_playlist_add, stringResource(R.string.song_add_to_playlist), it)
        }
        actions.onDownload?.let {
            val (label, icon) = when {
                download == null || download.state == DownloadState.FAILED ->
                    R.string.song_download_offline to R.drawable.ic_download

                download.state == DownloadState.DONE -> R.string.song_remove_download to R.drawable.ic_delete

                else -> R.string.song_cancel_download to R.drawable.ic_close
            }
            MenuLine(icon, stringResource(label), it)
        }
        actions.onGoToAlbum?.let {
            MenuLine(R.drawable.ic_album, stringResource(R.string.song_go_to_album), it)
        }
        actions.onGoToArtist?.let {
            MenuLine(R.drawable.ic_person, stringResource(R.string.song_go_to_artist), it)
        }
        actions.onDetails?.let {
            MenuLine(R.drawable.ic_info, stringResource(R.string.song_details), it)
        }
        actions.extras.forEach { MenuLine(it.icon, it.label, it.onClick) }
    }
}

@Composable
private fun SongMenuHeader(song: Song, isFavourite: Boolean, download: SongDownload?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = HEADER_HEIGHT)
            .padding(horizontal = Spacing.medium, vertical = Spacing.small),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
    ) {
        AlbumArt(song.artworkUri, size = HEADER_COVER)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = song.title,
                    modifier = Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isFavourite) LikedMark()
                if (download != null) DownloadMark(download)
            }
            Text(
                text = song.artist.ifEmpty { stringResource(R.string.unknown_artist) },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MenuLine(icon: Int, label: String, onClick: () -> Unit) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = LINE_HEIGHT)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.medium, vertical = Spacing.small),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
    ) {
        Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(IconSize.action), tint = quiet)
        Text(text = label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
    }
}

/** The small heart after the title of a song that is a favourite. It is a mark, not a button. */
@Composable
internal fun LikedMark(modifier: Modifier = Modifier) {
    Icon(
        painter = painterResource(R.drawable.ic_favourite_filled),
        contentDescription = stringResource(R.string.song_liked),
        tint = MaterialTheme.colorScheme.primary,
        modifier = modifier.size(14.dp),
    )
}

private val MENU_WIDTH = 48.dp
private val HEADER_HEIGHT = 64.dp
private val HEADER_COVER = 48.dp
private val LINE_HEIGHT = 56.dp
