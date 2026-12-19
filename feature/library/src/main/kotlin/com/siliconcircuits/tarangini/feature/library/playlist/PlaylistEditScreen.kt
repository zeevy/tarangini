/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library.playlist

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.siliconcircuits.tarangini.core.domain.model.PlaylistSong
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.core.ui.component.AlbumArt
import com.siliconcircuits.tarangini.core.ui.component.DialogAction
import com.siliconcircuits.tarangini.core.ui.component.LookRow
import com.siliconcircuits.tarangini.core.ui.component.MessageState
import com.siliconcircuits.tarangini.core.ui.component.ReorderState
import com.siliconcircuits.tarangini.core.ui.component.ThemedAlertDialog
import com.siliconcircuits.tarangini.core.ui.component.dragToMove
import com.siliconcircuits.tarangini.core.ui.component.rememberReorderState
import com.siliconcircuits.tarangini.core.ui.theme.IconSize
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.feature.library.R
import com.siliconcircuits.tarangini.feature.library.component.DetailScaffold
import com.siliconcircuits.tarangini.feature.library.component.ListBody
import com.siliconcircuits.tarangini.feature.library.permission.AudioPermissionGate

/** The screen that changes one playlist. It lists files of the phone, so it sits behind the audio permission. */
@Composable
internal fun PlaylistEditScreen(onClose: () -> Unit, modifier: Modifier = Modifier) {
    AudioPermissionGate(modifier = modifier) { LoadedPlaylistEdit(onClose) }
}

@Composable
private fun LoadedPlaylistEdit(onClose: () -> Unit, viewModel: PlaylistEditViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val actions = remember(viewModel) {
        PlaylistEditActions(
            onTick = viewModel::tick,
            onMove = viewModel::move,
            onRemove = viewModel::removeTicked,
            onSave = viewModel::save,
            onRetry = viewModel::load,
        )
    }
    val close by rememberUpdatedState(onClose)
    // Also on a return to the screen: a close asked for while the app was left is not acted on.
    LifecycleResumeEffect(state.isSaved) {
        if (state.isSaved) close()
        onPauseOrDispose {}
    }
    PlaylistEditContent(state, actions, onClose)
}

/** The songs of a playlist with a tick box each, to move or to take out. Leaving with changes asks first. */
@Composable
internal fun PlaylistEditContent(
    state: PlaylistEditState,
    actions: PlaylistEditActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var asking by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = state.isChanged) { asking = true }
    DetailScaffold(
        title = stringResource(R.string.playlist_edit_title),
        onBack = { if (state.isChanged) asking = true else onBack() },
        modifier = modifier,
        actions = {
            TextButton(onClick = actions.onSave, enabled = state.isChanged) {
                Text(stringResource(R.string.playlist_save))
            }
        },
        hero = { TickedBar(state.ticked.size, actions.onRemove) },
    ) {
        ListBody(state.isLoading, failed = state.failed, onRetry = actions.onRetry) {
            if (state.rows.isEmpty()) {
                MessageState(
                    title = stringResource(R.string.playlist_empty_title),
                    text = stringResource(R.string.playlist_empty_text),
                    icon = painterResource(CoreUiR.drawable.ic_queue),
                )
            } else {
                EditList(state, actions)
            }
        }
    }
    if (asking) {
        DiscardQuestion(onDiscard = onBack) { asking = false }
    }
}

@Composable
private fun TickedBar(ticked: Int, onRemove: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = Spacing.small),
        horizontalArrangement = Arrangement.spacedBy(Spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.playlist_edit_ticked, ticked),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = onRemove, enabled = ticked > 0) { Text(stringResource(R.string.playlist_edit_remove)) }
    }
}

@Composable
private fun EditList(state: PlaylistEditState, actions: PlaylistEditActions) {
    val list = rememberLazyListState()
    val reorder = rememberReorderState(list) { from, to ->
        actions.onMove(from, to)
        true
    }
    LazyColumn(state = list, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 4.dp)) {
        items(count = state.rows.size, key = { state.rows[it].itemId }) { at ->
            val place = state.rows[at]
            val dragged = reorder.draggedKey == place.itemId
            EditRow(
                place = place,
                ticked = place.itemId in state.ticked,
                moves = rowMoves(at, state.rows.lastIndex, actions.onMove),
                onTick = { actions.onTick(place.itemId) },
                // A row under the finger follows the finger, not the slide, and lies over the others.
                modifier = (if (dragged) Modifier.zIndex(1f) else Modifier.animateItem())
                    .draggedLook(place.itemId, reorder),
            )
        }
    }
}

@Composable
private fun Modifier.draggedLook(key: Long, reorder: ReorderState): Modifier {
    val dragged = reorder.draggedKey == key
    val lifted = Modifier
        .shadow(4.dp, MaterialTheme.shapes.medium)
        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
    return dragToMove(key, reorder)
        .graphicsLayer { translationY = if (dragged) reorder.offset else 0f }
        .then(if (dragged) lifted else Modifier)
}

// The "Move up" and "Move down" of a row for a screen reader, as a drag needs sight.
@Composable
private fun rowMoves(at: Int, last: Int, onMove: (Int, Int) -> Unit): List<CustomAccessibilityAction> {
    val up = stringResource(R.string.playlist_move_up)
    val down = stringResource(R.string.playlist_move_down)
    return buildList {
        if (at > 0) add(CustomAccessibilityAction(up) { onMove(at, at - 1).let { true } })
        if (at < last) add(CustomAccessibilityAction(down) { onMove(at, at + 1).let { true } })
    }
}

@Composable
private fun EditRow(
    place: PlaylistSong,
    ticked: Boolean,
    moves: List<CustomAccessibilityAction>,
    onTick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LookRow(
        title = place.song.title,
        sub = place.song.artist.ifEmpty { stringResource(CoreUiR.string.unknown_artist) },
        onClick = onTick,
        clickLabel = stringResource(if (ticked) R.string.playlist_edit_unselect else R.string.playlist_edit_select),
        lead = {
            // These join the row, so a screen reader says and does them on the row itself.
            Row(
                modifier = Modifier.semantics {
                    role = Role.Checkbox
                    toggleableState = ToggleableState(ticked)
                    customActions = moves
                },
                horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = ticked, onCheckedChange = null)
                AlbumArt(place.song.artworkUri)
            }
        },
        modifier = modifier,
    ) {
        Icon(
            painterResource(CoreUiR.drawable.ic_drag_handle),
            contentDescription = null,
            modifier = Modifier.padding(horizontal = Spacing.gap).size(IconSize.action),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DiscardQuestion(onDiscard: () -> Unit, onDismiss: () -> Unit) {
    ThemedAlertDialog(
        title = stringResource(R.string.playlist_edit_discard_title),
        onDismiss = onDismiss,
        confirm = DialogAction(stringResource(R.string.playlist_edit_discard), {
            onDismiss()
            onDiscard()
        }),
        dismissLabel = stringResource(R.string.playlist_edit_keep),
        destructive = true,
    ) { Text(stringResource(R.string.playlist_edit_discard_text)) }
}
