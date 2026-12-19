/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.player.queue

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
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
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.ui.zIndex
import com.siliconcircuits.tarangini.core.domain.model.PlaybackItem
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.core.ui.component.AlbumArt
import com.siliconcircuits.tarangini.core.ui.component.ContentCard
import com.siliconcircuits.tarangini.core.ui.component.ListHeader
import com.siliconcircuits.tarangini.core.ui.component.LookRow
import com.siliconcircuits.tarangini.core.ui.component.MessageState
import com.siliconcircuits.tarangini.core.ui.component.ReorderState
import com.siliconcircuits.tarangini.core.ui.component.dragToMove
import com.siliconcircuits.tarangini.core.ui.component.formatDuration
import com.siliconcircuits.tarangini.core.ui.component.rememberReorderState
import com.siliconcircuits.tarangini.core.ui.theme.AppText
import com.siliconcircuits.tarangini.core.ui.theme.IconSize
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.core.ui.theme.Touch
import com.siliconcircuits.tarangini.feature.player.R
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.launch

/**
 * Up next: a header with the songs left and their time, Save as a playlist and Clear the queue, then
 * the whole queue in a card. The songs before the one that plays are above it; the list scrolls to
 * the song that plays and keeps it at the top, and the songs after it follow. A swipe to the left
 * takes a song out; a hold and a drag moves it. With shuffle on the rows follow the order the player
 * picked, and a move changes that order.
 *
 * @param hidden the place of a song that was taken out and can still come back with Undo
 */
@Composable
internal fun UpNextCard(
    state: QueueUiState,
    actions: QueueActions,
    list: LazyListState,
    modifier: Modifier = Modifier,
    hidden: Int? = null,
) {
    val current = state.currentIndex
    // A queue can hold many thousand songs: these walks run once per queue state, not on every redraw.
    val rows = remember(state, hidden) { queuePlaces(state).filter { it != hidden } }
    val (left, leftMs) = remember(rows, current, state.items) {
        val after = rows.drop(rows.indexOf(current) + 1)
        after.size to after.sumOf { state.items[it].durationMs ?: 0L }
    }
    val canChange = current != null && state.items.getOrNull(current)?.isStream == false
    Column(modifier) {
        if (current == null) {
            // An empty queue is a message with no header, so the words are not said twice.
            ContentCard(Modifier.fillMaxSize()) {
                MessageState(
                    title = stringResource(R.string.queue_empty_title),
                    text = stringResource(R.string.queue_empty_text),
                    icon = painterResource(CoreUiR.drawable.ic_queue),
                )
            }
        } else {
            val live = state.items.getOrNull(current)?.isStream == true
            val big = LocalDensity.current.fontScale >= BIG_FONT
            val summary = if (live) {
                stringResource(R.string.up_next_live)
            } else if (left == 0) {
                stringResource(R.string.up_next_last)
            } else {
                pluralStringResource(R.plurals.up_next_songs, left, left, formatDuration(leftMs).ifEmpty { "0:00" })
            }
            ListHeader(
                title = stringResource(R.string.up_next_title),
                modifier = Modifier.padding(end = Spacing.screenMargin),
                // With a large font the count has a line of its own, as beside the title it has no room.
                sub = if (big) "" else summary,
            ) {
                if (canChange) {
                    ToolButton(CoreUiR.drawable.ic_add, stringResource(R.string.up_next_save), actions.onSave)
                    ToolButton(CoreUiR.drawable.ic_clear_queue, stringResource(R.string.up_next_clear), actions.onClear)
                }
            }
            if (big) {
                androidx.compose.material3.Text(
                    text = summary,
                    modifier = Modifier.padding(horizontal = Spacing.medium),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ContentCard(Modifier.fillMaxSize()) {
                UpNextList(state, rows, actions, list, canMove = canChange)
            }
        }
    }
}

@Composable
private fun ToolButton(icon: Int, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(Touch.target)) {
        Icon(painterResource(icon), contentDescription = label, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The place of every song of the queue, played ones too, in the order they play. */
internal fun queuePlaces(state: QueueUiState): List<Int> {
    if (state.currentIndex?.takeIf { it in state.items.indices } == null) return emptyList()
    return state.playOrder?.filter { it in state.items.indices } ?: state.items.indices.toList()
}

@Composable
private fun UpNextList(
    state: QueueUiState,
    rows: List<Int>,
    actions: QueueActions,
    list: LazyListState,
    canMove: Boolean,
) {
    val playingAt = rows.indexOf(state.currentIndex)
    if (playingAt < 0) return
    val playing = rows[playingAt]
    val places by rememberUpdatedState(rows)
    // The list hands the places of the rows on screen, in the order of rows; the queue needs places in the queue.
    val reorder = rememberReorderState(list) { from, to ->
        // The song that plays stays where it is: nothing moves onto it or away from it.
        val a = places.getOrNull(from)?.takeIf { it != state.currentIndex }
        val b = places.getOrNull(to)?.takeIf { it != state.currentIndex }
        if (a != null && b != null) actions.onMove(a, b)
        a != null && b != null
    }
    // The keys change only with the queue; a long queue would build thousands of strings on every frame.
    val keys = remember(state.items) { rowKeys(state.items) }
    // The song that plays is the top row. The list only scrolls on a change of song, so nothing is
    // taken away: the songs before it stay above, a scroll up away. The first time it jumps there.
    val shown = remember(list) { mutableStateOf(false) }
    LaunchedEffect(keys[playing]) {
        if (shown.value) list.glideTo(playingAt) else list.scrollToItem(playingAt)
        shown.value = true
    }
    LazyColumn(state = list, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 4.dp)) {
        items(count = playingAt, key = { keys[rows[it]] }) { row ->
            OtherRow(state, rows, row, keys, reorder, canMove, actions)
        }
        // Rows slide to their new place with animateItem, so a change of song never jumps.
        stickyHeader(key = keys[playing]) {
            UpNextRow(
                playing,
                state.items[playing],
                isCurrent = true,
                onPlay = {},
                // The ground hides the rows that scroll under the row that plays.
                modifier = Modifier.animateItem().background(MaterialTheme.colorScheme.surfaceContainerLow),
            )
        }
        items(count = rows.size - playingAt - 1, key = { keys[rows[playingAt + 1 + it]] }) { row ->
            OtherRow(state, rows, playingAt + 1 + row, keys, reorder, canMove, actions)
        }
    }
}

/**
 * Scrolls to the row at [index], slow at first, then fast, then slow. A far row is first brought near,
 * so the list never draws hundreds of rows on the way.
 */
private suspend fun LazyListState.glideTo(index: Int) {
    val away = index - firstVisibleItemIndex
    if (abs(away) > GLIDE_ROWS) scrollToItem((index - GLIDE_ROWS * away.sign).coerceAtLeast(0))
    val rows = index - firstVisibleItemIndex
    val height = layoutInfo.visibleItemsInfo.lastOrNull()?.size ?: 0
    val time = GLIDE_MS + abs(rows).coerceAtMost(GLIDE_ROWS) * GLIDE_MS_PER_ROW
    animateScrollBy((rows * height - firstVisibleItemScrollOffset).toFloat(), tween(time, easing = FastOutSlowInEasing))
    // The rows are not all of one height, so the end is set to the exact row.
    scrollToItem(index)
}

/** The most rows a glide goes over. */
private const val GLIDE_ROWS = 30
private const val GLIDE_MS = 350
private const val GLIDE_MS_PER_ROW = 20

/** Every row but the song that plays: [row] is its place in [rows]. */
@Composable
private fun LazyItemScope.OtherRow(
    state: QueueUiState,
    rows: List<Int>,
    row: Int,
    keys: List<Any>,
    reorder: ReorderState,
    canMove: Boolean,
    actions: QueueActions,
) {
    val place = rows[row]
    val key = keys[place]
    val dragged = reorder.draggedKey == key
    // A song moves by a step only past another song that does not play.
    val current = state.currentIndex
    val up = rows.getOrNull(row - 1)?.takeIf { it != current }
    val down = rows.getOrNull(row + 1)?.takeIf { it != current }
    // A row under the finger follows the finger, not the slide.
    RemovableRow(
        onRemove = { actions.onRemove(place) },
        // The dragged row is drawn over the others, also over the song that stays at the top.
        modifier = if (dragged) Modifier.zIndex(1f) else Modifier.animateItem(),
    ) {
        UpNextRow(
            place,
            state.items[place],
            isCurrent = false,
            onPlay = { actions.onPlay(place) },
            modifier = Modifier
                .then(if (canMove) Modifier.dragToMove(key, reorder) else Modifier)
                .graphicsLayer { translationY = if (dragged) reorder.offset else 0f }
                .then(if (dragged) Modifier.shadow(4.dp, MaterialTheme.shapes.extraSmall) else Modifier),
            moves = if (canMove) {
                RowMoves(up != null, down != null, { up?.let { actions.onMove(place, it) } }, {
                    down?.let { actions.onMove(place, it) }
                })
            } else {
                null
            },
            onRemove = { actions.onRemove(place) },
            menu = actions.menu,
        )
    }
}

/** A row that a swipe to the left takes out. Behind it the danger colour says Remove. */
@Composable
private fun RemovableRow(onRemove: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val swipe = rememberSwipeToDismissBoxState()
    val colours = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    SwipeToDismissBox(
        state = swipe,
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        onDismiss = {
            if (it == SwipeToDismissBoxValue.EndToStart) onRemove()
            // The row is kept by its key; it must stand in place when Undo brings it back.
            scope.launch { swipe.snapTo(SwipeToDismissBoxValue.Settled) }
        },
        backgroundContent = {
            // Drawn only during a swipe: at rest it would show at the round corners of the row.
            if (swipe.dismissDirection != SwipeToDismissBoxValue.EndToStart) return@SwipeToDismissBox
            Row(
                modifier = Modifier.fillMaxSize().background(colours.error, MaterialTheme.shapes.extraSmall),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.width(88.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        painterResource(CoreUiR.drawable.ic_delete),
                        null,
                        Modifier.size(IconSize.inline),
                        colours.onError,
                    )
                    Text(
                        stringResource(R.string.queue_remove_short),
                        style = MaterialTheme.typography.labelSmall,
                        color = colours.onError,
                    )
                }
            }
        },
        content = { content() },
    )
}

/** Up and down moves of a row for TalkBack, as a drag needs sight. */
internal class RowMoves(val canUp: Boolean, val canDown: Boolean, val onUp: () -> Unit, val onDown: () -> Unit)

/** One song of the queue as a song row: cover, title, artist and length, and a menu for the moves. */
@Composable
private fun UpNextRow(
    index: Int,
    item: PlaybackItem,
    isCurrent: Boolean,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
    moves: RowMoves? = null,
    onRemove: (() -> Unit)? = null,
    menu: QueueMenu? = null,
) {
    val title = item.title ?: stringResource(R.string.up_next_no_title)
    val spoken = listOfNotNull(
        stringResource(R.string.up_next_place, index + 1),
        stringResource(R.string.queue_playing_now).takeIf { isCurrent },
    ).joinToString(", ")
    val actions = rowActions(moves, onRemove)
    LookRow(
        title = title,
        sub = item.artist,
        onClick = onPlay,
        clickLabel = stringResource(CoreUiR.string.action_play),
        lead = { AlbumArt(item.artworkUri) },
        modifier = modifier.semantics {
            stateDescription = spoken
            if (actions.isNotEmpty()) customActions = actions
        },
        meta = item.durationMs?.let(::formatDuration),
        isCurrent = isCurrent,
        metaInline = true,
        bars = true,
    ) {
        if (isCurrent) {
            // The song that plays has no menu: its heart is on the player card. The room stays, so rows line up.
            Spacer(Modifier.width(MenuWidth))
        } else {
            RowMenu(item, title, moves, onRemove, menu)
        }
    }
}

/**
 * A key for each place that stays with its song when songs move: the id of the song and how often
 * it came before in the queue, as the same song can be in a queue twice.
 */
private fun rowKeys(items: List<PlaybackItem>): List<String> {
    val seen = HashMap<String, Int>()
    return items.map { item ->
        val count = seen.merge(item.id, 1, Int::plus) ?: 1
        "${item.id}#$count"
    }
}

internal val MenuWidth = 48.dp

private const val BIG_FONT = 1.5f
