/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.player.nowplaying

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.siliconcircuits.tarangini.core.domain.model.PlaybackError
import com.siliconcircuits.tarangini.core.domain.model.SleepState
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.core.ui.theme.IconSize
import com.siliconcircuits.tarangini.feature.player.R

/** The status chips that are on, each as the text on the chip and the words for a screen reader. */
@Composable
internal fun statusTagsOf(state: NowPlayingUiState): List<Pair<String, String>> = buildList {
    if (state.sleep != SleepState.Off) {
        add(stringResource(R.string.player_tag_sleep) to stringResource(R.string.player_tag_sleep_spoken))
    }
    if (state.speed != 1f && !state.isLive) {
        val speed = stringResource(R.string.now_playing_speed_value, state.speed.toString().removeSuffix(".0"))
        add(speed to stringResource(R.string.player_tag_speed_spoken, speed))
    }
}

/** The sleep timer and speed chips under the title, each only while it is on. */
@Composable
internal fun StatusChips(tags: List<Pair<String, String>>, modifier: Modifier = Modifier) {
    if (tags.isEmpty()) return
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        tags.forEach { (text, _) ->
            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.secondaryContainer) {
                Text(
                    text = text,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Why the item does not play, with a Try again button that plays it again. */
@Composable
internal fun ErrorLine(error: PlaybackError, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val colour = MaterialTheme.colorScheme.error
    val text = stringResource(
        when (error) {
            PlaybackError.NETWORK -> R.string.player_error_network
            PlaybackError.FILE_NOT_AVAILABLE -> R.string.player_error_file
            PlaybackError.CANNOT_PLAY -> R.string.player_error_cannot_play
            PlaybackError.SIGN_IN_NEEDED -> R.string.player_error_sign_in
            PlaybackError.NOT_ALLOWED -> R.string.player_error_not_allowed
            PlaybackError.UNKNOWN -> R.string.player_error_unknown
        },
    )
    Row(
        modifier = modifier.heightIn(min = 32.dp).semantics { liveRegion = LiveRegionMode.Assertive },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(painterResource(CoreUiR.drawable.ic_warning), null, Modifier.size(IconSize.inline), colour)
        Text(
            text = text,
            modifier = Modifier.weight(1f, fill = false),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = colour,
        )
        TextButton(onClick = onRetry) {
            Text(stringResource(R.string.player_try_again), style = MaterialTheme.typography.labelLarge)
        }
    }
}
