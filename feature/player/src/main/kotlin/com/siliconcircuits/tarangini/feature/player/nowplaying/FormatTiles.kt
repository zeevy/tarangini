/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.player.nowplaying

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.siliconcircuits.tarangini.core.domain.model.SongFormat
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.feature.player.R
import java.text.NumberFormat

/**
 * The format of a song as up to three tiles on the ground of the card: the codec, the bitrate and the
 * sample rate with the channels under it. A tile with no value is left out, and a null [format]
 * shows nothing.
 */
@Composable
internal fun FormatTiles(format: SongFormat?, modifier: Modifier = Modifier) {
    if (format == null) return
    val codec = format.codec?.takeIf { it.isNotBlank() }
    val kbps = format.bitrateKbps
    val hertz = format.sampleRateHz
    if (codec == null && kbps == null && hertz == null) return
    val tiles = buildList {
        if (codec != null) add(Tile(codec, null, stringResource(R.string.full_tile_format)))
        if (kbps != null) {
            add(
                Tile(
                    kbps.toString(),
                    stringResource(R.string.full_unit_kbps),
                    stringResource(R.string.full_tile_bitrate),
                ),
            )
        }
        if (hertz != null) {
            val label = format.channels?.let { channelsText(it) } ?: stringResource(R.string.full_tile_rate)
            add(Tile(kiloHertz(hertz), stringResource(R.string.full_unit_khz), label))
        }
    }
    // From font scale 1.5 three tiles do not fit side by side, so they stack and use the full width.
    if (LocalDensity.current.fontScale >= STACK_FONT_SCALE) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            tiles.forEach { FormatTile(it, Modifier.fillMaxWidth()) }
        }
    } else {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            tiles.forEach { FormatTile(it, Modifier.weight(1f)) }
        }
    }
}

/** The text of one tile. */
private class Tile(val value: String, val unit: String?, val label: String)

@Composable
private fun FormatTile(tile: Tile, modifier: Modifier = Modifier) {
    val colours = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .background(colours.surfaceContainer, MaterialTheme.shapes.medium)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
            Text(
                text = tile.value,
                style = MaterialTheme.typography.titleMedium,
                color = colours.onSurface,
                maxLines = 1,
            )
            tile.unit?.let {
                Text(
                    text = it,
                    modifier = Modifier.padding(bottom = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = colours.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        Text(
            text = tile.label,
            style = MaterialTheme.typography.labelMedium,
            color = colours.onSurfaceVariant,
            maxLines = 2,
        )
    }
}

@Composable
private fun channelsText(channels: Int): String = when (channels) {
    1 -> stringResource(CoreUiR.string.format_mono)

    2 -> stringResource(CoreUiR.string.format_stereo)

    // Six channels are almost always 5.1, as in the one line format text.
    SURROUND_CHANNELS -> stringResource(CoreUiR.string.format_surround)

    else -> pluralStringResource(CoreUiR.plurals.format_channels, channels, channels)
}

// 44,100 Hz is "44.1", 48,000 Hz is "48": as many decimals as the rate has.
private fun kiloHertz(hertz: Int): String = NumberFormat.getNumberInstance().apply {
    maximumFractionDigits = KHZ_DECIMALS
    isGroupingUsed = false
}.format(hertz / HZ_PER_KHZ)

private const val STACK_FONT_SCALE = 1.5f
private const val SURROUND_CHANNELS = 6
private const val KHZ_DECIMALS = 3
private const val HZ_PER_KHZ = 1000.0
