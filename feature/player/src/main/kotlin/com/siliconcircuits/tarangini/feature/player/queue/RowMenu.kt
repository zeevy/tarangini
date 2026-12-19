/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.player.queue

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.siliconcircuits.tarangini.core.domain.model.PlaybackItem
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.core.ui.component.AlbumArt
import com.siliconcircuits.tarangini.core.ui.component.LookRow
import com.siliconcircuits.tarangini.core.ui.component.SongMenuExtra
import com.siliconcircuits.tarangini.core.ui.component.SongMenuSheet
import com.siliconcircuits.tarangini.core.ui.component.formatDuration
import com.siliconcircuits.tarangini.feature.player.R
import kotlinx.coroutines.launch

/**
 * The button at the end of a queue row. For a song of the library it opens the song sheet of the
 * Library with the queue lines (Move up, Move down, Remove) added. A stream, or an item the library
 * does not know, opens a small menu with the queue lines only.
 */
@Composable
internal fun RowMenu(item: PlaybackItem, title: String, moves: RowMoves?, onRemove: (() -> Unit)?, menu: QueueMenu?) {
    var open by remember { mutableStateOf(false) }
    // The song is looked up when the menu opens: a queue item holds only the address it plays from.
    var looked by remember { mutableStateOf(false) }
    var song by remember { mutableStateOf<Song?>(null) }
    LaunchedEffect(open) {
        if (open) {
            song = menu?.songOf?.invoke(item)
            looked = true
        } else {
            // Forget the song on close, so the next open reads it again and never shows an old copy.
            looked = false
            song = null
        }
    }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.size(width = MenuWidth, height = 48.dp)) {
            Icon(
                painterResource(CoreUiR.drawable.ic_more),
                contentDescription = stringResource(CoreUiR.string.song_menu, title),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val found = song
        if (menu != null && found != null) {
            SongMenuSheet(found, menu.actions, open && looked, queueLines(moves, onRemove)) { open = false }
        } else {
            QueueLinesMenu(open && looked, moves, onRemove) { open = false }
        }
    }
}

/** The queue lines as extra lines of the song sheet. */
@Composable
private fun queueLines(moves: RowMoves?, onRemove: (() -> Unit)?): List<SongMenuExtra> {
    val up = stringResource(R.string.queue_move_up)
    val down = stringResource(R.string.queue_move_down)
    val remove = stringResource(R.string.queue_remove)
    return buildList {
        if (moves?.canUp == true) add(SongMenuExtra(CoreUiR.drawable.ic_chevron_up, up, moves.onUp))
        if (moves?.canDown == true) add(SongMenuExtra(CoreUiR.drawable.ic_chevron_down, down, moves.onDown))
        if (onRemove != null) add(SongMenuExtra(CoreUiR.drawable.ic_delete, remove, onRemove))
    }
}

@Composable
private fun QueueLinesMenu(expanded: Boolean, moves: RowMoves?, onRemove: (() -> Unit)?, onDismiss: () -> Unit) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        queueLines(moves, onRemove).forEach { line ->
            DropdownMenuItem(
                text = { Text(line.label) },
                onClick = {
                    onDismiss()
                    line.onClick()
                },
            )
        }
    }
}

@Composable
internal fun rowActions(moves: RowMoves?, onRemove: (() -> Unit)?): List<CustomAccessibilityAction> {
    val up = stringResource(R.string.queue_move_up)
    val down = stringResource(R.string.queue_move_down)
    val remove = stringResource(R.string.queue_remove)
    return buildList {
        if (moves?.canUp == true) add(CustomAccessibilityAction(up) { moves.onUp().let { true } })
        if (moves?.canDown == true) add(CustomAccessibilityAction(down) { moves.onDown().let { true } })
        if (onRemove != null) add(CustomAccessibilityAction(remove) { onRemove().let { true } })
    }
}
