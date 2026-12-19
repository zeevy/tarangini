/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlin.math.abs
import kotlinx.coroutines.flow.collectLatest

/**
 * Follows one row of a list while a finger drags it up or down.
 *
 * The dragged row is drawn at the place of the finger. When its middle passes into another row, the
 * two change places in the list through [onSwap], and the drawing offset is corrected so that the
 * row stays under the finger. While the row is held at the top or the bottom edge the list scrolls
 * under it.
 *
 * It assumes rows of about the same height. Make it with [rememberReorderState] and put
 * [dragToMove] on each row that can move.
 *
 * @param onSwap asks to exchange the rows at two places of the list; false when they stay as they are
 */
@Stable
class ReorderState internal constructor(
    private val list: LazyListState,
    private val onSwap: (from: Int, to: Int) -> Boolean,
) {
    /** The key of the row that is dragged, or null. */
    var draggedKey by mutableStateOf<Any?>(null)
        private set

    /** How far the dragged row is drawn from its place in the list, in pixels. */
    var offset by mutableFloatStateOf(0f)
        private set

    /** True while the row is held at an edge and the list may have more to show there. */
    internal var atEdge by mutableStateOf(false)
        private set

    /** The place the dragged row has after the last swap. The list has it there one frame later. */
    private var placeAfterSwap: Int? = null

    /** How far the finger is from where the drag started. It says which edge the finger went to. */
    private var travel = 0f

    internal fun start(key: Any) {
        draggedKey = key
        offset = 0f
        travel = 0f
        placeAfterSwap = null
    }

    internal fun dragBy(pixels: Float) {
        offset += pixels
        travel += pixels
        val dragged = dragged() ?: return
        swap(dragged)
        atEdge = edgePush(dragged) != 0f
    }

    internal fun end() {
        draggedKey = null
        offset = 0f
        atEdge = false
        placeAfterSwap = null
    }

    /** Scrolls the list, faster the further the row is past the edge, until it has no more to show. */
    internal suspend fun scrollAtEdge() {
        var last = withFrameNanos { it }
        while (atEdge) {
            val now = withFrameNanos { it }
            val seconds = (now - last) / NANOS_PER_SECOND
            last = now
            // Null until the list has laid the last swap out: then this waits for the next frame.
            dragged()?.let { if (!swap(it)) scroll(it, seconds) }
        }
    }

    private suspend fun scroll(dragged: LazyListItemInfo, seconds: Float) {
        val step = edgePush(dragged) * dragged.size * ROWS_PER_SECOND * seconds
        // A row that cannot pass its neighbour falls behind the finger: then the list stays, so the place of
        // the row never leaves the screen.
        val near = abs(middleOf(dragged) - dragged.offset - dragged.size / 2f) <= dragged.size
        val scrolled = if (near) list.scrollBy(step) else 0f
        offset += scrolled
        atEdge = scrolled != 0f
    }

    // Until the list has laid the last swap out, its places are the old ones.
    private fun dragged(): LazyListItemInfo? = list.layoutInfo.visibleItemsInfo
        .firstOrNull { it.key == draggedKey }
        ?.takeIf { placeAfterSwap == null || it.index == placeAfterSwap }

    // The middle of the row as it is drawn, held inside the list: a finger past an end means the row there.
    private fun middleOf(dragged: LazyListItemInfo): Float {
        val end = list.layoutInfo.viewportEndOffset - list.layoutInfo.afterContentPadding
        return (dragged.offset + offset + dragged.size / 2f).coerceIn(1f, maxOf(1f, end - 1f))
    }

    /** Changes places with the row under the middle of [dragged]. False when there is none that lets it. */
    private fun swap(dragged: LazyListItemInfo): Boolean {
        val middle = middleOf(dragged)
        val first = list.firstVisibleItemIndex
        val firstOffset = list.firstVisibleItemScrollOffset
        // A header that stays at the top lies over another row, so every row under the middle is asked.
        val over = list.layoutInfo.visibleItemsInfo.firstOrNull {
            val under = it.key != draggedKey && middle > it.offset && middle < it.offset + it.size
            under && onSwap(dragged.index, it.index)
        } ?: return false
        placeAfterSwap = over.index
        // The place of the dragged row moved by the height of the row it passed.
        offset += if (over.index > dragged.index) -over.size else over.size
        // The list follows its first row by key. When that row changes places, the list must not go with it.
        if (first == dragged.index || first == over.index) list.requestScrollToItem(first, firstOffset)
        return true
    }

    /**
     * How hard the row pushes against the edge the finger went to: -1 to 0 at the top, 0 to 1 at the
     * bottom, as a part of its height.
     */
    private fun edgePush(dragged: LazyListItemInfo): Float {
        val size = dragged.size.toFloat()
        val top = dragged.offset + offset
        val near = size * EDGE_PART
        val layout = list.layoutInfo
        val past = when {
            travel < -near -> -(layout.viewportStartOffset + near - top).coerceIn(0f, size)
            travel > near -> (top + size - (layout.viewportEndOffset - near)).coerceIn(0f, size)
            else -> 0f
        }
        return past / size
    }

    private companion object {
        /** A row this close to an edge, as a part of its height, scrolls the list. */
        const val EDGE_PART = 0.25f

        /** The speed of the scroll when the row is a whole height past the edge. */
        const val ROWS_PER_SECOND = 10f

        const val NANOS_PER_SECOND = 1_000_000_000f
    }
}

/** A [ReorderState] for [list] that scrolls it at its edges. [onSwap] may change on each call. */
@Composable
fun rememberReorderState(list: LazyListState, onSwap: (from: Int, to: Int) -> Boolean): ReorderState {
    val swap by rememberUpdatedState(onSwap)
    val reorder = remember(list) { ReorderState(list) { from, to -> swap(from, to) } }
    LaunchedEffect(reorder) {
        snapshotFlow { reorder.atEdge }.collectLatest { if (it) reorder.scrollAtEdge() }
    }
    return reorder
}

/** A hold and then a drag moves the row with [key]; the hold gives a short vibration. */
@Composable
fun Modifier.dragToMove(key: Any, reorder: ReorderState): Modifier {
    val haptics = LocalHapticFeedback.current
    return pointerInput(key) {
        detectDragGesturesAfterLongPress(
            onDragStart = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                reorder.start(key)
            },
            onDrag = { change, amount ->
                change.consume()
                reorder.dragBy(amount.y)
            },
            onDragEnd = reorder::end,
            onDragCancel = reorder::end,
        )
    }
}
