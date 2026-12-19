/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library.history

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.core.ui.component.MessageState
import com.siliconcircuits.tarangini.core.ui.component.SongRow
import com.siliconcircuits.tarangini.core.ui.component.SongRowActions
import com.siliconcircuits.tarangini.feature.library.R
import com.siliconcircuits.tarangini.feature.library.component.CountedCard
import com.siliconcircuits.tarangini.feature.library.component.ListBody
import com.siliconcircuits.tarangini.feature.library.component.PagedColumn
import com.siliconcircuits.tarangini.feature.library.component.PlayKeys
import com.siliconcircuits.tarangini.feature.library.countText
import com.siliconcircuits.tarangini.feature.library.list.ListPlay
import com.siliconcircuits.tarangini.feature.library.list.PagedItems

/** The Recent, Most played or Never played page of the Library tab. */
@Composable
internal fun HistoryTab(
    list: HistoryList,
    modifier: Modifier = Modifier,
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    val part = viewModel.part(list)
    val songs by part.songs.state.collectAsStateWithLifecycle()
    HistoryContent(
        list = list,
        songs = songs,
        songActions = part.songActions,
        play = part.play,
        modifier = modifier,
        onRetry = part.songs::refresh,
        onLoadMore = part.songs::loadMore,
    )
}

/** A history list on a list card with Play all, Shuffle and Add to queue at its top, or a text while it is empty. */
@Composable
internal fun HistoryContent(
    list: HistoryList,
    songs: PagedItems<Song>,
    songActions: SongRowActions,
    play: ListPlay,
    modifier: Modifier = Modifier,
    onRetry: () -> Unit = {},
    onLoadMore: () -> Unit = {},
) {
    CountedCard(
        count = countText(R.plurals.library_count_songs, total = null, songs),
        modifier = modifier,
        // An empty list shows no count.
        top = songs.items.isNotEmpty() || songs.isLoading,
    ) {
        if (songs.items.isNotEmpty()) PlayKeys(play, Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
        ListBody(songs.isLoading, failed = songs.failed && songs.items.isEmpty(), onRetry = onRetry) {
            if (songs.items.isEmpty()) {
                MessageState(
                    title = stringResource(list.emptyTitle()),
                    text = stringResource(
                        if (list ==
                            HistoryList.NEVER_PLAYED
                        ) {
                            R.string.history_never_text
                        } else {
                            R.string.history_empty_text
                        },
                    ),
                    icon = painterResource(CoreUiR.drawable.ic_music_note),
                )
            } else {
                PagedColumn(list = songs, key = Song::id, onLoadMore = onLoadMore) { SongRow(it, songActions) }
            }
        }
    }
}

private fun HistoryList.emptyTitle(): Int = when (this) {
    HistoryList.RECENT -> R.string.history_recent_empty
    HistoryList.MOST_PLAYED -> R.string.history_most_empty
    HistoryList.NEVER_PLAYED -> R.string.history_never_empty
}
