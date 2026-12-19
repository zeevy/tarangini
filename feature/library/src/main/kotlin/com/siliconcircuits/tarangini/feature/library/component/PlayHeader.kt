/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.core.ui.component.HeaderTitle
import com.siliconcircuits.tarangini.core.ui.component.ListMenuItem
import com.siliconcircuits.tarangini.core.ui.component.ListPlayButtons
import com.siliconcircuits.tarangini.core.ui.component.ListPlayHeader
import com.siliconcircuits.tarangini.core.ui.component.LocalAppMessages
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.feature.library.R
import com.siliconcircuits.tarangini.feature.library.countText
import com.siliconcircuits.tarangini.feature.library.list.ListPlay
import com.siliconcircuits.tarangini.feature.library.list.PagedItems
import kotlinx.coroutines.flow.Flow

/**
 * Says "Added to queue" in the app's snackbar each time [added] gives a count. Every list screen with
 * play keys calls this once.
 */
@Composable
internal fun AddedToQueueMessage(added: Flow<Int>) {
    val context = LocalContext.current
    val messages = rememberUpdatedState(LocalAppMessages.current)
    LaunchedEffect(added) {
        added.collect { count ->
            messages.value.show(context.resources.getQuantityString(R.plurals.list_added_to_queue, count, count))
        }
    }
}

/** The menu of the play keys of a list: it has "Add to queue", and the [extra] lines of the screen. */
@Composable
internal fun playMenu(play: ListPlay, extra: List<ListMenuItem> = emptyList()): List<ListMenuItem> =
    listOf(ListMenuItem(stringResource(R.string.list_add_to_queue), play.onAddToQueue)) + extra

/**
 * The top of a screen that lists songs: the display with the [title] and the facts of the songs, and
 * the play keys. A list with no songs shows the display alone, with no count and no keys.
 */
@Composable
internal fun PlayHeader(
    title: String,
    songs: PagedItems<Song>,
    play: ListPlay,
    modifier: Modifier = Modifier,
    canPlay: Boolean = songs.items.isNotEmpty(),
    extraMenu: List<ListMenuItem> = emptyList(),
    playLabel: String = stringResource(CoreUiR.string.list_header_play),
    shuffleLabel: String = stringResource(CoreUiR.string.list_header_shuffle),
    menuLabel: String = stringResource(CoreUiR.string.list_header_more),
    withQueue: Boolean = true,
    notes: List<String> = emptyList(),
    lead: (@Composable () -> Unit)? = null,
) {
    AddedToQueueMessage(play.added)
    val menu = if (withQueue) playMenu(play, extraMenu) else extraMenu
    if (canPlay) {
        ListPlayHeader(
            title = title,
            subtitle = songFacts(songs),
            onPlay = play.onPlay,
            onShuffle = play.onShuffle,
            modifier = modifier,
            menu = menu,
            playLabel = playLabel,
            shuffleLabel = shuffleLabel,
            menuLabel = menuLabel,
            notes = notes,
            lead = lead,
        )
    } else {
        // No songs: the name shows alone, and only the menu button is left, if there is a menu.
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.gap)) {
            HeaderTitle(title, notes = notes, lead = lead)
            if (extraMenu.isNotEmpty()) {
                ListPlayButtons({
                }, {}, menu = extraMenu, menuLabel = menuLabel, playable = false)
            }
        }
    }
}

/** The play keys alone, for a list that sits in a card under its own count, such as Recent. */
@Composable
internal fun PlayKeys(play: ListPlay, modifier: Modifier = Modifier) {
    AddedToQueueMessage(play.added)
    ListPlayButtons(play.onPlay, play.onShuffle, modifier, menu = playMenu(play))
}

/**
 * "6 songs · 38 min". The whole length is known only once every song is read; until then the count has
 * a plus, so a long list does not read as 100 songs.
 */
@Composable
internal fun songFacts(songs: PagedItems<Song>): String {
    val count = countText(R.plurals.library_count_songs, total = null, list = songs)
    // With no known length (no songs, or songs with no duration) only the count is shown.
    val length = if (songs.hasMore) "" else lengthText(songs.items.sumOf { it.durationMs })
    return if (length.isEmpty()) count else stringResource(R.string.album_facts, count, length)
}

/** A length in whole minutes, such as "38 min" or "1 h 5 min". It is empty for no length. */
@Composable
internal fun lengthText(durationMs: Long): String {
    if (durationMs <= 0) return ""
    val minutes = maxOf(1, (durationMs / MS_PER_MINUTE).toInt())
    return if (minutes < MINUTES_PER_HOUR) {
        stringResource(R.string.length_minutes, minutes)
    } else {
        stringResource(R.string.length_hours, minutes / MINUTES_PER_HOUR, minutes % MINUTES_PER_HOUR)
    }
}

private const val MS_PER_MINUTE = 60_000L
private const val MINUTES_PER_HOUR = 60
