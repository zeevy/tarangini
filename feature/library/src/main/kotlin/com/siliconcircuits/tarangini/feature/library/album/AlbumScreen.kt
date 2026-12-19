/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library.album

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.core.ui.component.AlbumArt
import com.siliconcircuits.tarangini.core.ui.component.AlbumArtSize
import com.siliconcircuits.tarangini.core.ui.component.ListPlayButtons
import com.siliconcircuits.tarangini.core.ui.component.SongRow
import com.siliconcircuits.tarangini.core.ui.component.SongRowActions
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.feature.library.R
import com.siliconcircuits.tarangini.feature.library.component.AddedToQueueMessage
import com.siliconcircuits.tarangini.feature.library.component.DetailScaffold
import com.siliconcircuits.tarangini.feature.library.component.HeaderMenu
import com.siliconcircuits.tarangini.feature.library.component.HeaderSearch
import com.siliconcircuits.tarangini.feature.library.component.ListBody
import com.siliconcircuits.tarangini.feature.library.component.PagedColumn
import com.siliconcircuits.tarangini.feature.library.component.playMenu
import com.siliconcircuits.tarangini.feature.library.component.songFacts
import com.siliconcircuits.tarangini.feature.library.list.ListPlay
import com.siliconcircuits.tarangini.feature.library.list.PagedItems
import com.siliconcircuits.tarangini.feature.library.permission.AudioPermissionGate

/** The screen of one album. */
@Composable
internal fun AlbumScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onSearch: () -> Unit = {},
    onSettings: () -> Unit = {},
) {
    AudioPermissionGate(modifier = modifier) { LoadedAlbum(onBack, onSearch, onSettings) }
}

@Composable
private fun LoadedAlbum(
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    viewModel: AlbumViewModel = hiltViewModel(),
) {
    val songs by viewModel.songs.state.collectAsStateWithLifecycle()
    AlbumContent(
        title = viewModel.title,
        artist = viewModel.artist,
        songs = songs,
        songActions = viewModel.songActions,
        onMoreSongs = viewModel.songs::loadMore,
        onRetry = viewModel.songs::refresh,
        onBack = onBack,
        play = viewModel.play,
        onSearch = onSearch,
        onSettings = onSettings,
    )
}

/**
 * The album: a card with its cover, name, artist, year and length and the Play, Shuffle and More
 * buttons, then its songs on a list card, with no cover and no artist on a row.
 */
@Composable
internal fun AlbumContent(
    title: String,
    artist: String,
    songs: PagedItems<Song>,
    songActions: SongRowActions,
    onMoreSongs: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    play: ListPlay = ListPlay(),
    onSearch: (() -> Unit)? = null,
    onSettings: (() -> Unit)? = null,
) {
    val name = title.ifEmpty { stringResource(CoreUiR.string.unknown_album) }
    DetailScaffold(
        title = stringResource(R.string.album_title),
        onBack = onBack,
        modifier = modifier,
        actions = {
            onSearch?.let { HeaderSearch(it) }
            onSettings?.let { HeaderMenu(it) }
        },
        hero = {
            AlbumHero(
                name = name,
                artist = artist.ifEmpty { stringResource(CoreUiR.string.unknown_artist) },
                songs = songs,
                play = play,
            )
        },
    ) {
        ListBody(songs.isLoading, failed = songs.failed && songs.items.isEmpty(), onRetry = onRetry) {
            PagedColumn(songs, Song::id, onMoreSongs) { song ->
                // The number is the place in the list: a track tag can hold the disc as well.
                SongRow(song, songActions, ofAlbum = true, number = songs.items.indexOf(song) + 1)
            }
        }
    }
}

@Composable
private fun AlbumHero(name: String, artist: String, songs: PagedItems<Song>, play: ListPlay) {
    val hasSongs = songs.items.isNotEmpty()
    val year = songs.items.firstNotNullOfOrNull { it.year }
    AddedToQueueMessage(play.added)
    val colours = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
        // The cover is 112 dp as in the design, and a third of the width on a narrower phone.
        val cover = minOf(AlbumArtSize.Header, LocalConfiguration.current.screenWidthDp.dp * COVER_SHARE)
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AlbumArt(artworkUri = songs.items.firstOrNull()?.artworkUri, size = cover)
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (year != null) {
                        stringResource(R.string.album_kind_year, year)
                    } else {
                        stringResource(R.string.album_kind)
                    },
                    color = colours.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                )
                Text(
                    text = name,
                    modifier = Modifier.semantics { heading() },
                    color = colours.onSurface,
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = artist,
                    color = colours.onSurfaceVariant,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (hasSongs) {
                    Text(
                        text = songFacts(songs),
                        color = colours.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
        // The buttons are the ones of every list screen. They stay out of an album with no songs.
        if (hasSongs) ListPlayButtons(play.onPlay, play.onShuffle, menu = playMenu(play))
    }
}

private const val COVER_SHARE = 0.34f
