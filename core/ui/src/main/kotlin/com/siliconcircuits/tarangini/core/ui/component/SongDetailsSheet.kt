/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.domain.model.SongPlays
import com.siliconcircuits.tarangini.core.ui.R
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import kotlin.coroutines.cancellation.CancellationException

/** "Song details" of the song menu as a bottom sheet. [readPlays] is asked once for the song. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SongDetailsSheet(song: Song, readPlays: (suspend (Song) -> SongPlays)?, onDismiss: () -> Unit) {
    val plays by produceState<SongPlays?>(null, song.id) {
        value = runCatching { readPlays?.invoke(song) }
            .onFailure { if (it is CancellationException) throw it }
            .getOrNull()
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        SongDetailsContent(song, plays)
    }
}

/** The sheet as it is drawn. A line with no value is left out; [plays] is null until it is read. */
@Composable
internal fun SongDetailsContent(song: Song, plays: SongPlays?, modifier: Modifier = Modifier) {
    val lines = listOf(
        stringResource(R.string.song_detail_title) to song.title,
        stringResource(R.string.song_detail_artist) to song.artist,
        stringResource(R.string.song_detail_album) to song.album,
        stringResource(R.string.song_detail_length) to formatDuration(song.durationMs),
        stringResource(R.string.song_played) to plays?.let { playedText(it) }.orEmpty(),
        stringResource(R.string.song_added) to addedText(song.dateAdded),
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = Spacing.medium)
            .padding(bottom = Spacing.medium),
    ) {
        Text(
            text = stringResource(R.string.song_details),
            modifier = Modifier.padding(vertical = Spacing.small).semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
        )
        lines.filter { it.second.isNotEmpty() }.forEach { (label, value) -> DetailLine(label, value) }
    }
}
