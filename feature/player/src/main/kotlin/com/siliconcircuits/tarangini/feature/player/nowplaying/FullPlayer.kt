/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.player.nowplaying

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.core.ui.component.AlbumArt
import com.siliconcircuits.tarangini.core.ui.component.PlaylistPick
import com.siliconcircuits.tarangini.core.ui.component.ScreenHeader
import com.siliconcircuits.tarangini.core.ui.component.formatDuration
import com.siliconcircuits.tarangini.core.ui.theme.IconSize
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.core.ui.theme.Touch
import com.siliconcircuits.tarangini.feature.player.R
import com.siliconcircuits.tarangini.feature.player.lyrics.LyricsViewModel

/**
 * The full player: a big cover, the song with the heart, the seek slider and the keys, then more
 * from the artist and the album, and the details of the song.
 */
@Composable
internal fun FullPlayerScreen(
    onClose: () -> Unit,
    targets: PlayerTargets,
    modifier: Modifier = Modifier,
    viewModel: NowPlayingViewModel = hiltViewModel(),
    lyricsViewModel: LyricsViewModel = hiltViewModel(),
    detailsViewModel: SongDetailsViewModel = hiltViewModel(),
    sourceViewModel: SourceCardViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val details by detailsViewModel.details.collectAsStateWithLifecycle()
    val lyrics by lyricsViewModel.state.collectAsStateWithLifecycle()
    FullPlayerContent(
        state = state,
        actions = NowPlayingActions(
            onTogglePlay = viewModel::togglePlay,
            onNext = viewModel::next,
            onPrevious = viewModel::previous,
            onSeek = viewModel::seekTo,
            onSeekBy = viewModel::seekBy,
            onToggleShuffle = viewModel::toggleShuffle,
            onCycleRepeat = viewModel::cycleRepeat,
            onToggleFavourite = viewModel::toggleFavourite,
        ),
        options = viewModel.options.copy(onOpenCarMode = targets.onOpenCarMode),
        playlists = viewModel.playlistPick,
        lyrics = lyrics,
        onClose = onClose,
        modifier = modifier,
        details = details,
        onOpenAlbum = targets.onOpenAlbum,
        onOpenArtist = targets.onOpenArtist,
        onPlayMore = { index, fromAlbum -> details?.let { detailsViewModel.playMore(it, index, fromAlbum) } },
        onRemoveDownload = { details?.let { sourceViewModel.removeDownload(it.song) } },
    )
}

/** The full player as it is drawn, with no view model, so tests can show every state. */
@Composable
internal fun FullPlayerContent(
    state: NowPlayingUiState?,
    actions: NowPlayingActions,
    options: PlaybackOptionActions,
    playlists: PlaylistPick?,
    lyrics: String?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    details: SongDetails? = null,
    onOpenAlbum: (id: Long, title: String, artist: String) -> Unit = { _, _, _ -> },
    onOpenArtist: (id: Long, name: String) -> Unit = { _, _ -> },
    onPlayMore: (index: Int, fromAlbum: Boolean) -> Unit = { _, _ -> },
    onRemoveDownload: () -> Unit = {},
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .windowInsetsPadding(WindowInsets.statusBars),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = FullWidth)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = Spacing.large),
            verticalArrangement = Arrangement.spacedBy(Spacing.gap),
        ) {
            ScreenHeader(
                title = state?.let { albumLineOf(it) }.orEmpty().ifEmpty { stringResource(R.string.player_nothing) },
                modifier = Modifier.padding(horizontal = Spacing.screenMargin),
                onBack = onClose,
            ) {
                PlaybackOptionsMenu(state = state, actions = options, playlists = playlists, lyrics = lyrics) { open ->
                    IconButton(onClick = open, modifier = Modifier.size(Touch.target)) {
                        Icon(painterResource(CoreUiR.drawable.ic_more), stringResource(R.string.now_playing_options))
                    }
                }
            }
            // A song with no album of the library has no album to open.
            val viewAlbum = state?.albumId?.takeIf { it > 0 }?.let { id ->
                { onOpenAlbum(id, state.album.orEmpty(), state.artist.orEmpty()) }
            }
            Column(
                Modifier.padding(horizontal = Spacing.screenMargin + 8.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.gap),
            ) {
                AlbumArt(
                    artworkUri = state?.artworkUri,
                    size = Dp.Unspecified,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.extraLarge),
                )
                FullTitle(state, details, onOpenArtist, actions.onToggleFavourite)
                if (state != null) {
                    SeekRow(state, actions)
                    ControlRow(state, actions, large = true)
                }
            }
            if (details != null) {
                MoreFromRow(
                    name = details.song.artist.ifEmpty { stringResource(CoreUiR.string.unknown_artist) },
                    songs = details.more,
                    second = { it.album.ifEmpty { stringResource(CoreUiR.string.unknown_album) } },
                    onPlay = { onPlayMore(it, false) },
                    onViewAll = { onOpenArtist(details.song.artistId, details.song.artist) },
                )
                // The album page is the View all of the album row, the same as "View album" below.
                MoreFromRow(
                    name = details.song.album.ifEmpty { stringResource(CoreUiR.string.unknown_album) },
                    songs = details.albumMore,
                    // Every song of the row is of this album, so its length says more than the album name.
                    second = { formatDuration(it.durationMs) },
                    onPlay = { onPlayMore(it, true) },
                    onViewAll = { viewAlbum?.invoke() },
                    viewAllLabel = stringResource(R.string.full_view_album),
                )
            }
            SongDetailsCard(details, state?.format, viewAlbum, onRemoveDownload)
        }
    }
}

/** The song with the cloud mark of its place, the artist that opens the artist page, and the heart. */
@Composable
private fun FullTitle(
    state: NowPlayingUiState?,
    details: SongDetails?,
    onOpenArtist: (id: Long, name: String) -> Unit,
    onToggleFavourite: () -> Unit,
) {
    val colours = MaterialTheme.colorScheme
    val place = details?.place?.takeIf { it != SongPlace.PHONE }
    val artist = state?.artist
    // Only a song of the library has an artist page to open.
    val openArtist = details?.song?.takeIf {
        artist != null && it.artistId > 0
    }?.let { { onOpenArtist(it.artistId, it.artist) } }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // A song in the cloud, or one that is downloaded from it, carries its mark by the title.
                place?.let {
                    val downloaded = it == SongPlace.DOWNLOADED
                    Icon(
                        painter = painterResource(
                            if (downloaded) CoreUiR.drawable.ic_cloud_done else CoreUiR.drawable.ic_cloud,
                        ),
                        contentDescription = stringResource(
                            if (downloaded) R.string.full_place_downloaded else R.string.full_place_cloud,
                        ),
                        modifier = Modifier.size(IconSize.inline),
                        tint = colours.onSurfaceVariant,
                    )
                }
                Text(
                    text = state?.title ?: stringResource(R.string.player_nothing),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colours.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (artist != null) {
                Box(
                    modifier = Modifier
                        .heightIn(min = Touch.target)
                        .then(
                            if (openArtist !=
                                null
                            ) {
                                Modifier.clickable(role = Role.Button, onClick = openArtist)
                            } else {
                                Modifier
                            },
                        ),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = artist,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colours.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        state?.isFavourite?.let { HeartButton(it, onToggleFavourite) }
    }
}

private val FullWidth = 560.dp
