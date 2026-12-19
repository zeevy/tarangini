/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import com.siliconcircuits.tarangini.core.domain.download.DownloadState
import com.siliconcircuits.tarangini.core.domain.download.SongDownload
import com.siliconcircuits.tarangini.core.domain.download.SongDownloads
import com.siliconcircuits.tarangini.core.domain.library.SongRowSources
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.ui.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * What the rows of cloud songs need for downloads. A list gets it only when there is a cloud
 * storage, so a phone with only its own songs sees no download entry anywhere.
 *
 * @property states the downloads by media address
 * @property onDownload downloads the song to the phone
 * @property onRemove removes the download of the song; the song stays in the library
 */
class DownloadPick(
    val states: StateFlow<Map<String, SongDownload>>,
    val onDownload: (Song) -> Unit,
    val onRemove: (Song) -> Unit,
)

/**
 * The pick for a screen whose work runs in [scope], or null when there is no cloud storage and so
 * nothing to download. A download that cannot be started leaves the row as it was.
 */
fun SongDownloads.pickIn(scope: CoroutineScope): DownloadPick? = if (isAvailable) {
    DownloadPick(
        states = states().stateIn(scope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), emptyMap()),
        onDownload = { song -> scope.launch { attempt { download(listOf(song)) } } },
        onRemove = { song -> scope.launch { attempt { remove(listOf(song)) } } },
    )
} else {
    null
}

/**
 * True while the phone has no network that reaches the internet, for a screen whose work runs in
 * [scope]. With no cloud storage it stays false, as every song is on the phone then.
 */
fun SongRowSources.offlineIn(scope: CoroutineScope): StateFlow<Boolean> = if (downloads.isAvailable) {
    network.changes()
        .map { !it }
        .stateIn(scope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), !network.isOnline())
} else {
    MutableStateFlow(false)
}

/**
 * The small mark of a cloud song, at the start of the line under the title: a grey cloud while the
 * song is only in the cloud, the download arrow while it downloads, and a cloud in the accent colour
 * with a tick once it is on the phone. It is a mark, not a button: the menu of the row holds the
 * actions. It grows with the font size, so it stays as high as the text next to it.
 *
 * @param download the download of the song, or null when it was never downloaded
 */
@Composable
internal fun DownloadMark(download: SongDownload?, modifier: Modifier = Modifier) {
    val size = with(LocalDensity.current) { DOWNLOAD_MARK.toDp() }
    val done = download?.state == DownloadState.DONE
    val failed = download?.state == DownloadState.FAILED
    Icon(
        painter = painterResource(
            when {
                download == null -> R.drawable.ic_cloud
                done -> R.drawable.ic_cloud_done
                failed -> R.drawable.ic_warning
                else -> R.drawable.ic_download
            },
        ),
        contentDescription = stringResource(
            when {
                download == null -> R.string.song_in_cloud
                done -> R.string.song_downloaded
                failed -> R.string.song_download_failed
                else -> R.string.song_downloading
            },
            download?.percent ?: 0,
        ),
        // The accent as ink: the bright fill colour is too faint as an icon on a white list in Day.
        tint = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.size(size),
    )
}

/** The size of the download mark: the line height of the small text it stands next to. */
internal val DOWNLOAD_MARK = 16.sp
