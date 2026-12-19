/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library.playlist

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.siliconcircuits.tarangini.core.domain.model.PlaylistSong
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.core.ui.component.DialogAction
import com.siliconcircuits.tarangini.core.ui.component.ListMenuItem
import com.siliconcircuits.tarangini.core.ui.component.MessageState
import com.siliconcircuits.tarangini.core.ui.component.PlaylistNameDialog
import com.siliconcircuits.tarangini.core.ui.component.SongMenuExtra
import com.siliconcircuits.tarangini.core.ui.component.SongRow
import com.siliconcircuits.tarangini.core.ui.component.SongRowActions
import com.siliconcircuits.tarangini.core.ui.component.ThemedAlertDialog
import com.siliconcircuits.tarangini.feature.library.R
import com.siliconcircuits.tarangini.feature.library.component.DetailScaffold
import com.siliconcircuits.tarangini.feature.library.component.ListBody
import com.siliconcircuits.tarangini.feature.library.component.PagedColumn
import com.siliconcircuits.tarangini.feature.library.component.PlayHeader
import com.siliconcircuits.tarangini.feature.library.list.ListPlay
import com.siliconcircuits.tarangini.feature.library.list.PagedItems
import com.siliconcircuits.tarangini.feature.library.permission.AudioPermissionGate

/** The screen of one playlist. It lists files of the phone, so it sits behind the audio permission. */
@Composable
internal fun PlaylistScreen(onBack: () -> Unit, onEdit: () -> Unit, modifier: Modifier = Modifier) {
    AudioPermissionGate(modifier = modifier) { LoadedPlaylist(onBack, onEdit) }
}

@Composable
private fun LoadedPlaylist(onBack: () -> Unit, onEdit: () -> Unit, viewModel: PlaylistViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val songs by viewModel.songs.state.collectAsStateWithLifecycle()
    val actions = remember(viewModel) {
        PlaylistActions(
            onPlay = viewModel::play,
            onShuffle = viewModel::shuffle,
            onRename = viewModel::rename,
            onDelete = viewModel::delete,
            onRemove = viewModel::remove,
            onEdit = onEdit,
            onMore = viewModel.songs::loadMore,
            onRetry = viewModel.songs::refresh,
            onDownload = viewModel.downloads.takeIf { it.isAvailable }?.let { it::downloadAll },
            onRemoveDownloads = viewModel.downloads.takeIf { it.isAvailable }?.let { it::removeAll },
        )
    }
    // A playlist that is gone has no screen. This also closes it after its own "Delete".
    val close by rememberUpdatedState(onBack)
    LaunchedEffect(state.isGone) { if (state.isGone) close() }
    val exported by viewModel.export.result.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(PLAYLIST_FILE_TYPE)) { file ->
        file?.let { viewModel.export.to(it.toString()) }
    }
    val files = PlaylistFileActions(
        exported = exported,
        // A phone with no file picker gets no crash: nothing opens.
        onExport = { runCatching { picker.launch("${state.name}.m3u") } },
        onClose = viewModel.export::close,
    )
    PlaylistContent(state.name, songs, actions, onBack, files = files, songActions = viewModel.songActions)
}

/** The songs of a playlist in order, with Play, Shuffle and a menu in the top bar. */
@Composable
internal fun PlaylistContent(
    name: String,
    songs: PagedItems<PlaylistSong>,
    actions: PlaylistActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    files: PlaylistFileActions = PlaylistFileActions(),
    songActions: SongRowActions = SongRowActions(onPlay = {}, onPlayNext = {}, onAddToQueue = {}),
) {
    PlaylistFileResult(files)
    var renaming by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val items = PagedItems(
        items = songs.items.map { it.song },
        isLoading = songs.isLoading,
        hasMore = songs.hasMore,
        failed = songs.failed,
    )
    DetailScaffold(
        title = stringResource(R.string.detail_playlist),
        onBack = onBack,
        modifier = modifier,
        actions = {
            if (songs.items.isNotEmpty()) {
                TextButton(onClick = actions.onEdit) { Text(stringResource(R.string.playlist_edit)) }
            }
        },
        hero = {
            PlayHeader(
                title = name,
                songs = items,
                play = ListPlay(onPlay = { actions.onPlay(null) }, onShuffle = actions.onShuffle),
                extraMenu = playlistMenu(items.items.isNotEmpty(), actions, files.onExport, { renaming = true }) {
                    deleting = true
                },
                playLabel = stringResource(R.string.playlist_play),
                shuffleLabel = stringResource(R.string.playlist_shuffle),
                menuLabel = stringResource(R.string.playlist_menu),
                withQueue = false,
            )
        },
    ) {
        ListBody(songs.isLoading, failed = songs.failed && songs.items.isEmpty(), onRetry = actions.onRetry) {
            if (songs.items.isEmpty()) {
                MessageState(
                    title = stringResource(R.string.playlist_empty_title),
                    text = stringResource(R.string.playlist_empty_text),
                    icon = painterResource(CoreUiR.drawable.ic_queue),
                )
            } else {
                PagedColumn(list = songs, key = PlaylistSong::itemId, onLoadMore = actions.onMore) { place ->
                    // A tap plays from this place, also when the same song is in the playlist twice.
                    val rowActions = remember(songActions, place.itemId) {
                        songActions.playingWith { actions.onPlay(place) }
                    }
                    SongRow(place.song, rowActions, menuExtras = placeMenu(place, actions))
                }
            }
        }
    }
    if (renaming) {
        PlaylistNameDialog(
            title = stringResource(R.string.playlist_rename),
            confirmLabel = stringResource(R.string.playlist_save),
            onConfirm = actions.onRename,
            onDismiss = { renaming = false },
            initial = name,
        )
    }
    if (deleting) DeleteQuestion(name, actions.onDelete) { deleting = false }
}

@Composable
private fun placeMenu(place: PlaylistSong, actions: PlaylistActions): List<SongMenuExtra> = listOf(
    SongMenuExtra(CoreUiR.drawable.ic_delete, stringResource(R.string.playlist_remove)) { actions.onRemove(place) },
)

// The lines of the header menu. The questions they open are shown by the screen.
@Composable
private fun playlistMenu(
    hasSongs: Boolean,
    actions: PlaylistActions,
    onExport: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
): List<ListMenuItem> = buildList {
    add(ListMenuItem(stringResource(R.string.playlist_rename), onRename))
    if (hasSongs) {
        add(ListMenuItem(stringResource(R.string.playlist_export), onExport))
        actions.onDownload?.let { add(ListMenuItem(stringResource(R.string.playlist_download), it)) }
        actions.onRemoveDownloads?.let { add(ListMenuItem(stringResource(R.string.playlist_remove_downloads), it)) }
    }
    add(ListMenuItem(stringResource(R.string.playlist_delete), onDelete))
}

@Composable
private fun DeleteQuestion(name: String, onDelete: () -> Unit, onDismiss: () -> Unit) {
    ThemedAlertDialog(
        title = stringResource(R.string.playlist_delete),
        onDismiss = onDismiss,
        confirm = DialogAction(stringResource(R.string.playlist_delete_confirm), {
            onDismiss()
            onDelete()
        }),
        destructive = true,
    ) { Text(stringResource(R.string.playlist_delete_question, name)) }
}
