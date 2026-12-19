/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library.artist

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.siliconcircuits.tarangini.core.domain.model.Album
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.core.ui.component.AlbumRow
import com.siliconcircuits.tarangini.core.ui.component.ArtistTile
import com.siliconcircuits.tarangini.core.ui.component.SectionTitle
import com.siliconcircuits.tarangini.core.ui.component.SongRow
import com.siliconcircuits.tarangini.core.ui.component.SongRowActions
import com.siliconcircuits.tarangini.core.ui.component.initialsOf
import com.siliconcircuits.tarangini.core.ui.extension.LocalArtistPhotos
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.feature.library.R
import com.siliconcircuits.tarangini.feature.library.component.DetailScaffold
import com.siliconcircuits.tarangini.feature.library.component.ListBody
import com.siliconcircuits.tarangini.feature.library.component.PagedColumn
import com.siliconcircuits.tarangini.feature.library.component.PlayHeader
import com.siliconcircuits.tarangini.feature.library.countText
import com.siliconcircuits.tarangini.feature.library.list.ListPlay
import com.siliconcircuits.tarangini.feature.library.list.PagedItems
import com.siliconcircuits.tarangini.feature.library.permission.AudioPermissionGate

/** The screen of one artist. */
@Composable
internal fun ArtistScreen(onBack: () -> Unit, onOpenAlbum: (Album) -> Unit, modifier: Modifier = Modifier) {
    AudioPermissionGate(modifier = modifier) { LoadedArtist(onBack, onOpenAlbum) }
}

@Composable
private fun LoadedArtist(
    onBack: () -> Unit,
    onOpenAlbum: (Album) -> Unit,
    viewModel: ArtistViewModel = hiltViewModel(),
) {
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val songs by viewModel.songs.state.collectAsStateWithLifecycle()
    ArtistContent(
        name = viewModel.name,
        albums = albums,
        songs = songs,
        songActions = viewModel.songActions,
        onMoreSongs = viewModel.songs::loadMore,
        onRetry = viewModel.songs::refresh,
        onOpenAlbum = onOpenAlbum,
        onBack = onBack,
        play = viewModel.play,
    )
}

@Composable
internal fun ArtistContent(
    name: String,
    albums: List<Album>,
    songs: PagedItems<Song>,
    songActions: SongRowActions,
    onMoreSongs: () -> Unit,
    onRetry: () -> Unit,
    onOpenAlbum: (Album) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    play: ListPlay = ListPlay(),
) {
    // A low screen, as a phone on its side or with a large font, has no room for a header that stays:
    // it then scrolls away with the list.
    val low = LocalConfiguration.current.screenHeightDp / LocalDensity.current.fontScale < LOW_SCREEN_DP
    val hero: @Composable () -> Unit = { ArtistHero(name, songs, play) }
    DetailScaffold(
        title = stringResource(R.string.detail_artist),
        onBack = onBack,
        modifier = modifier,
        hero = hero.takeUnless { low },
    ) {
        ListBody(songs.isLoading, failed = songs.failed && songs.items.isEmpty(), onRetry = onRetry) {
            PagedColumn(
                list = songs,
                key = Song::id,
                onLoadMore = onMoreSongs,
                header = {
                    if (low) item(key = "hero") { Box(Modifier.padding(Spacing.medium)) { hero() } }
                    if (albums.isNotEmpty()) {
                        item(key = "albums") { SectionTitle(stringResource(CoreUiR.string.section_albums)) }
                        // An album and a song can have the same number, so the album keys get a name in front.
                        items(items = albums, key = { "album-${it.id}" }) { album ->
                            AlbumRow(album, onClick = { onOpenAlbum(album) })
                        }
                    }
                    item(key = "songs") { SectionTitle(stringResource(CoreUiR.string.section_songs)) }
                },
            ) { SongRow(it, songActions) }
        }
    }
}

/** The play header of the artist, with the photo and its author and licence when the person keeps one. */
@Composable
private fun ArtistHero(name: String, songs: PagedItems<Song>, play: ListPlay) {
    val photo = LocalArtistPhotos.current[name]
    // Each on a line of its own, so a long author does not push the licence out of sight.
    val credit = listOfNotNull(photo?.author, photo?.licence).filter { it.isNotEmpty() }
    val title = name.ifEmpty { stringResource(CoreUiR.string.unknown_artist) }
    PlayHeader(
        title = title,
        songs = songs,
        play = play,
        notes = credit.mapIndexed { index, text ->
            if (index == 0) stringResource(R.string.artist_photo_credit, text) else text
        },
        lead = photo?.let { { ArtistTile(initialsOf(title), it.uri, PhotoSize) } },
    )
}

private val PhotoSize = 96.dp

// Under this height, counted in text of the normal size, the header of the screen does not stay.
private const val LOW_SCREEN_DP = 480
