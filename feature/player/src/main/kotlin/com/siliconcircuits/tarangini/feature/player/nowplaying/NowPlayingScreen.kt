/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.player.nowplaying

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.core.ui.component.LocalAppMessages
import com.siliconcircuits.tarangini.core.ui.component.PlaylistNameDialog
import com.siliconcircuits.tarangini.core.ui.component.PlaylistPick
import com.siliconcircuits.tarangini.core.ui.component.ScreenHeader
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.core.ui.theme.Touch
import com.siliconcircuits.tarangini.feature.player.R
import com.siliconcircuits.tarangini.feature.player.lyrics.LyricsViewModel
import com.siliconcircuits.tarangini.feature.player.queue.PendingRemoval
import com.siliconcircuits.tarangini.feature.player.queue.QueueActions
import com.siliconcircuits.tarangini.feature.player.queue.QueueNotice
import com.siliconcircuits.tarangini.feature.player.queue.QueueUiState
import com.siliconcircuits.tarangini.feature.player.queue.QueueViewModel
import com.siliconcircuits.tarangini.feature.player.queue.UpNextCard
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Where the player leads to in other parts of the app.
 *
 * @property onOpenAlbum opens an album by its id, title and artist
 * @property onOpenFullPlayer opens the full player
 * @property onOpenCarMode opens car mode
 * @property onOpenArtist opens the page of an artist by its id and name, inside the Library tab
 */
data class PlayerTargets(
    val onOpenSearch: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onOpenLibrary: () -> Unit = {},
    val onOpenAlbum: (id: Long, title: String, artist: String) -> Unit = { _, _, _ -> },
    val onOpenArtist: (id: Long, name: String) -> Unit = { _, _ -> },
    val onOpenFullPlayer: () -> Unit = {},
    val onOpenCarMode: () -> Unit = {},
)

/** The player tab: the player card and Up next. */
@Composable
internal fun NowPlayingScreen(
    targets: PlayerTargets,
    modifier: Modifier = Modifier,
    viewModel: NowPlayingViewModel = hiltViewModel(),
    lyricsViewModel: LyricsViewModel = hiltViewModel(),
    queueViewModel: QueueViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val queue by queueViewModel.state.collectAsStateWithLifecycle()
    val removal by queueViewModel.pendingRemoval.collectAsStateWithLifecycle()
    val lyrics by lyricsViewModel.state.collectAsStateWithLifecycle()
    NowPlayingContent(
        state = state,
        actions = NowPlayingActions(
            onTogglePlay = viewModel::togglePlay,
            onNext = viewModel::next,
            onPrevious = viewModel::previous,
            onSeek = viewModel::seekTo,
            onSeekBy = viewModel::seekBy,
            onToggleShuffle = viewModel::toggleShuffle,
            onCycleRepeat = viewModel::cycleRepeat,
            onToggleFavourite = viewModel::toggleFavourite,
        ),
        targets = targets,
        modifier = modifier,
        queue = queue,
        queueActions = QueueActions(
            onPlay = queueViewModel::playAt,
            onMove = queueViewModel::move,
            onRemove = queueViewModel::remove,
            onClear = queueViewModel::clear,
            menu = queueViewModel.menu,
        ),
        player = PlayerExtras(
            playlists = viewModel.playlistPick,
            options = viewModel.options.copy(onOpenSettings = targets.onOpenSettings),
            lyrics = lyrics,
            removal = removal,
            onUndoRemove = queueViewModel::undoRemove,
            onSaveQueue = queueViewModel::saveAsPlaylist,
            notices = queueViewModel.notice,
            onShuffleAll = queueViewModel::shuffleAll,
        ),
    )
}

/** The parts of the player that come with their own view models. */
internal data class PlayerExtras(
    val playlists: PlaylistPick? = null,
    val options: PlaybackOptionActions = PlaybackOptionActions(),
    val lyrics: String? = null,
    val removal: PendingRemoval? = null,
    val onUndoRemove: () -> Unit = {},
    val onSaveQueue: (String) -> Unit = {},
    val notices: Flow<QueueNotice> = emptyFlow(),
    val onShuffleAll: () -> Unit = {},
)

/** The player as it is drawn, with no view model, so tests can show every state. */
@Composable
internal fun NowPlayingContent(
    state: NowPlayingUiState?,
    actions: NowPlayingActions,
    modifier: Modifier = Modifier,
    targets: PlayerTargets = PlayerTargets(),
    queue: QueueUiState = QueueUiState(),
    queueActions: QueueActions = QueueActions({}, { _, _ -> }, {}),
    player: PlayerExtras = PlayerExtras(),
) {
    var saving by rememberSaveable { mutableStateOf(false) }
    QueueMessages(player)
    androidx.compose.foundation.layout.Box(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer),
    ) {
        CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.onSurface,
        ) {
            PlayerColumn(
                state,
                actions,
                targets,
                PlayerQueue(
                    queue,
                    queueActions.copy(onSave = {
                        saving = true
                    }),
                ),
                player,
            )
        }
    }
    if (saving) {
        PlaylistNameDialog(
            title = stringResource(R.string.up_next_save),
            confirmLabel = stringResource(R.string.up_next_save_confirm),
            onConfirm = {
                saving = false
                player.onSaveQueue(it)
            },
            onDismiss = { saving = false },
        )
    }
}

/** Up next and what can be done with it. */
private class PlayerQueue(val state: QueueUiState, val actions: QueueActions)

/** The top bar, the card and Up next under it. */
@Composable
private fun PlayerColumn(
    state: NowPlayingUiState?,
    actions: NowPlayingActions,
    targets: PlayerTargets,
    queue: PlayerQueue,
    player: PlayerExtras,
) {
    val list = rememberLazyListState()
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
        // A wide and low window, as a phone on its side or a tablet held flat, has the card and Up
        // next side by side. A tall wide one, as a tablet held upright, has a bigger cover.
        val wide = maxWidth >= WideWindow
        if (wide && maxWidth > maxHeight) {
            SideBySide(state, actions, targets, queue, player, list, tablet = maxWidth >= TabletWindow)
            return@BoxWithConstraints
        }
        val cover = if (wide && maxHeight >= TallWindow) LARGE_COVER else PHONE_COVER
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = Spacing.screenMargin),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val width = Modifier.widthIn(max = WidestCard).fillMaxWidth()
            PlayerTopBar(targets, width)
            // The card never takes more than most of the height, so Up next always shows a few rows.
            PlayerCard(
                state,
                actions,
                StartActions(player.onShuffleAll, targets.onOpenLibrary),
                targets.onOpenFullPlayer,
                width.heightIn(max = this@BoxWithConstraints.maxHeight * CARD_SHARE),
                coverSize = cover,
                onRetry = actions.onTogglePlay,
            )
            UpNextCard(queue.state, queue.actions, list, width.weight(1f), hidden = player.removal?.index)
        }
    }
}

/** The card at the left, Up next at the right, for a wide and low window. */
@Composable
private fun SideBySide(
    state: NowPlayingUiState?,
    actions: NowPlayingActions,
    targets: PlayerTargets,
    queue: PlayerQueue,
    player: PlayerExtras,
    list: LazyListState,
    tablet: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = Spacing.screenMargin),
        horizontalArrangement = Arrangement.spacedBy(Spacing.gap),
    ) {
        Column(Modifier.weight(1f).fillMaxHeight()) {
            PlayerTopBar(targets)
            PlayerCard(
                state,
                actions,
                StartActions(player.onShuffleAll, targets.onOpenLibrary),
                targets.onOpenFullPlayer,
                coverSize = if (tablet) LARGE_COVER else PHONE_COVER,
                onRetry = actions.onTogglePlay,
                extra = { if (tablet && state != null) FormatTiles(state.format) },
            )
        }
        UpNextCard(
            queue.state,
            queue.actions,
            list,
            Modifier.weight(1f).fillMaxHeight(),
            hidden = player.removal?.index,
        )
    }
}

/** Removed with Undo, and what Save as a playlist did. */
@Composable
private fun QueueMessages(player: PlayerExtras) {
    val messages = LocalAppMessages.current
    val removedText = player.removal?.let {
        stringResource(
            R.string.up_next_removed,
            it.title ?: stringResource(R.string.up_next_no_title),
        )
    }
    val undo = stringResource(R.string.up_next_undo)
    LaunchedEffect(player.removal) {
        if (removedText != null) messages.show(removedText, undo, player.onUndoRemove)
    }
    val saved = stringResource(R.string.up_next_saved, "%s")
    val notSaved = stringResource(R.string.up_next_not_saved)
    LaunchedEffect(player.notices) {
        player.notices.collect { notice ->
            messages.show(
                when (notice) {
                    is QueueNotice.Saved -> saved.replace("%s", notice.name)
                    QueueNotice.NotSaved -> notSaved
                },
            )
        }
    }
}

/** The logo and name of the app, with Search and Settings at the end. */
@Composable
private fun PlayerTopBar(targets: PlayerTargets, modifier: Modifier = Modifier) {
    ScreenHeader(
        title = stringResource(R.string.player_header),
        modifier = modifier,
        logo = CoreUiR.drawable.ic_logo,
    ) {
        TopBarButton(CoreUiR.drawable.ic_search, stringResource(CoreUiR.string.action_search), targets.onOpenSearch)
        TopBarButton(
            CoreUiR.drawable.ic_settings,
            stringResource(CoreUiR.string.action_settings),
            targets.onOpenSettings,
        )
    }
}

@Composable
private fun TopBarButton(icon: Int, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(Touch.target)) {
        Icon(painterResource(icon), contentDescription = label)
    }
}

private val WidestCard = 560.dp

// From this width the player uses the room beside or above the card.
private val WideWindow = 600.dp

// From this height a wide window is held upright, as a tablet in portrait.
private val TallWindow = 840.dp

// From this width the side by side card has the large cover and the format tiles.
private val TabletWindow = 840.dp
private val PHONE_COVER: Dp = 72.dp
private val LARGE_COVER: Dp = 120.dp
private const val CARD_SHARE = 0.72f
