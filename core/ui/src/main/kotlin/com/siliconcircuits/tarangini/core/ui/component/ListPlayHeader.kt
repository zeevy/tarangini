/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

// The file is named for its main composable, ListPlayHeader.
@file:Suppress("MatchingDeclarationName")

package com.siliconcircuits.tarangini.core.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.siliconcircuits.tarangini.core.ui.R
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.core.ui.theme.Touch

/** One line of the menu of a [ListPlayHeader]. */
@Immutable
class ListMenuItem(val label: String, val onClick: () -> Unit, val enabled: Boolean = true)

/**
 * The buttons that start a list: Play (filled), Shuffle (tonal) and a menu button. Album, Artist,
 * Folder, Genre, Playlist, Favourites and the history lists all use this row, so a list starts the
 * same way on every screen. The menu button is left out when [menu] is empty, and Play and Shuffle
 * when [playable] is false. A screen reader says [playLabel] and [shuffleLabel], which can name the
 * list; the buttons show the short words.
 */
@Composable
fun ListPlayButtons(
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
    menu: List<ListMenuItem> = emptyList(),
    playLabel: String = stringResource(R.string.list_header_play),
    shuffleLabel: String = stringResource(R.string.list_header_shuffle),
    menuLabel: String = stringResource(R.string.list_header_more),
    playable: Boolean = true,
) {
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (playable) {
            Button(
                onClick = onPlay,
                modifier = Modifier.weight(1f).heightIn(min = Touch.target).semantics {
                    contentDescription = playLabel
                },
                contentPadding = ButtonPadding,
            ) { ButtonWords(R.drawable.ic_play, stringResource(R.string.list_header_play)) }
            FilledTonalButton(
                onClick = onShuffle,
                modifier = Modifier.weight(1f).heightIn(min = Touch.target).semantics {
                    contentDescription = shuffleLabel
                },
                contentPadding = ButtonPadding,
            ) { ButtonWords(R.drawable.ic_shuffle, stringResource(R.string.list_header_shuffle)) }
        } else {
            Spacer(Modifier.weight(1f))
        }
        if (menu.isNotEmpty()) ListMenu(menu, menuLabel)
    }
}

// The icon and the word of a button. A screen reader gets the label of the button in place of them.
@Composable
private fun ButtonWords(@DrawableRes icon: Int, word: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ButtonDefaults.IconSpacing),
    ) {
        // With a large font the word needs the whole width of the button.
        if (rowTextLines() == 1) {
            Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
        }
        Text(word, modifier = Modifier.clearAndSetSemantics {}, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ListMenu(menu: List<ListMenuItem>, label: String) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.size(Touch.target)) {
            Icon(painterResource(R.drawable.ic_more), contentDescription = label)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            menu.forEach { item ->
                DropdownMenuItem(
                    text = { Text(item.label) },
                    enabled = item.enabled,
                    onClick = {
                        open = false
                        item.onClick()
                    },
                )
            }
        }
    }
}

/**
 * The name at the top of a list screen, with the [subtitle] under it and then the small [notes], each
 * on a line of its own. A picture given as [lead] stands before the texts.
 */
@Composable
fun HeaderTitle(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String = "",
    notes: List<String> = emptyList(),
    lead: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        lead?.invoke()
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                modifier = Modifier.semantics { heading() },
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            notes.forEach {
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * The top of a list screen: the [title] and the [subtitle] ("12 songs · 48:10") on the left, and on the
 * right small icon keys for Play, Shuffle and the [menu]. A screen with no songs does not show it.
 * [notes] and [lead] are those of [HeaderTitle].
 */
@Composable
fun ListPlayHeader(
    title: String,
    subtitle: String,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
    menu: List<ListMenuItem> = emptyList(),
    playLabel: String = stringResource(R.string.list_header_play),
    shuffleLabel: String = stringResource(R.string.list_header_shuffle),
    menuLabel: String = stringResource(R.string.list_header_more),
    notes: List<String> = emptyList(),
    lead: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HeaderTitle(title, Modifier.weight(1f), subtitle = subtitle, notes = notes, lead = lead)
        FilledIconButton(onClick = onPlay, modifier = Modifier.size(Touch.target)) {
            Icon(painterResource(R.drawable.ic_play), contentDescription = playLabel)
        }
        FilledTonalIconButton(onClick = onShuffle, modifier = Modifier.size(Touch.target)) {
            Icon(painterResource(R.drawable.ic_shuffle), contentDescription = shuffleLabel)
        }
        if (menu.isNotEmpty()) ListMenu(menu, menuLabel)
    }
}

private val ButtonPadding = PaddingValues(horizontal = 8.dp)
