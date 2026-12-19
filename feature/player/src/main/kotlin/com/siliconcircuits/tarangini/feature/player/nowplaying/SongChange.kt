/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.player.nowplaying

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset

/**
 * Shows [content] for [target], and slides to the new one when the song changes: in from the right for a
 * later step in the order of play, from the left for an earlier one. The same song with new values is drawn in
 * place. The system setting that turns animations off turns this off too.
 *
 * @param song what makes two targets the same song
 * @param step the place of a target in the order of play, from 0
 * @param size how many songs that order has
 */
@Composable
internal fun <T> SongChange(
    target: T,
    song: (T) -> Any?,
    step: (T) -> Int,
    size: (T) -> Int,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit,
) {
    AnimatedContent(
        targetState = target,
        modifier = modifier,
        contentKey = song,
        transitionSpec = {
            val side = slideSide(step(initialState), step(targetState), size(targetState))
            val move = tween<IntOffset>(CHANGE_MS, easing = FastOutSlowInEasing)
            (slideInHorizontally(move) { side * it / SHARE } + fadeIn(tween(CHANGE_MS))) togetherWith
                (slideOutHorizontally(move) { -side * it / SHARE } + fadeOut(tween(CHANGE_MS / 2)))
        },
        label = "song",
    ) { content(it) }
}

/**
 * 1 for a change forward, -1 for one back. From the last song to the first is forward, as the Next key
 * does that with repeat all on.
 */
internal fun slideSide(from: Int, to: Int, size: Int): Int {
    val wraps = size > 2 && kotlin.math.abs(to - from) == size - 1
    return if ((to >= from) != wraps) 1 else -1
}

/** How long the change of song takes. */
private const val CHANGE_MS = 350

/** The slide covers this part of the width, the fade does the rest. */
private const val SHARE = 3
