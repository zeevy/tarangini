/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.search

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.siliconcircuits.tarangini.core.domain.model.SearchPlace
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.core.ui.theme.Touch

/** The field in a pill: a back button, the text, and a button that clears it. */
@Composable
internal fun SearchField(
    text: String,
    onTextChange: (String) -> Unit,
    onSearchKey: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val label = stringResource(R.string.search_field)
    val colours = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.bodyLarge.copy(color = colours.onSurface)
    // The person opened this screen to type, so the field has the cursor from the start. Coming
    // back from an album with a text in the field, the results matter and the keyboard stays away.
    LaunchedEffect(Unit) { if (text.isEmpty()) focus.requestFocus() }
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        color = colours.surfaceContainerHigh,
        contentColor = colours.onSurface,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
            IconButton(onClick = onBack, modifier = Modifier.size(Touch.target)) {
                Icon(painterResource(CoreUiR.drawable.ic_back), stringResource(CoreUiR.string.action_back))
            }
            BasicTextField(
                value = text,
                onValueChange = onTextChange,
                // The hint is gone once a text is typed, so a screen reader gets a name that stays.
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = PILL_HEIGHT)
                    .padding(horizontal = Spacing.small)
                    .focusRequester(focus)
                    .semantics { contentDescription = label },
                textStyle = style,
                cursorBrush = SolidColor(colours.primary),
                singleLine = true,
                // The results are there already, so the search key keeps the text and closes the keyboard.
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        onSearchKey()
                        keyboard?.hide()
                    },
                ),
                decorationBox = { field ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (text.isEmpty()) {
                            Text(
                                stringResource(R.string.search_hint),
                                color = colours.onSurfaceVariant,
                                style = style,
                            )
                        }
                        field()
                    }
                },
            )
            if (text.isNotEmpty()) {
                IconButton(onClick = { onTextChange("") }, modifier = Modifier.size(Touch.target)) {
                    Icon(painterResource(CoreUiR.drawable.ic_close), stringResource(R.string.search_clear))
                }
            }
        }
    }
}

/** The chips that pick which group of results shows: all, songs, albums or artists. */
@Composable
internal fun KindChips(kind: SearchKind, onPick: (SearchKind) -> Unit, modifier: Modifier = Modifier) {
    val name = stringResource(R.string.search_kinds)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .selectableGroup()
            .semantics { contentDescription = name },
        horizontalArrangement = Arrangement.spacedBy(Spacing.small),
    ) {
        SearchKind.entries.forEach { entry ->
            PickChip(text = stringResource(titleOf(entry)), selected = entry == kind, onClick = { onPick(entry) })
        }
    }
}

/** The chips that narrow the songs. They scroll, so all four fit a narrow screen with a large font. */
@Composable
internal fun PlaceChips(place: SearchPlace, onPick: (SearchPlace) -> Unit, modifier: Modifier = Modifier) {
    val name = stringResource(R.string.search_places)
    val lit = remember { BringIntoViewRequester() }
    // With a large font the last chips are off the screen, so the lit one scrolls into sight.
    LaunchedEffect(place) { lit.bringIntoView() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .selectableGroup()
            .semantics { contentDescription = name },
        horizontalArrangement = Arrangement.spacedBy(Spacing.small),
    ) {
        SearchPlace.entries.forEach { entry ->
            PickChip(
                text = stringResource(titleOf(entry)),
                selected = entry == place,
                onClick = { onPick(entry) },
                modifier = if (entry == place) Modifier.bringIntoViewRequester(lit) else Modifier,
            )
        }
    }
}

@Composable
private fun PickChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text, maxLines = 1) },
        modifier = modifier,
        leadingIcon = if (selected) {
            {
                Icon(
                    painter = painterResource(CoreUiR.drawable.ic_check),
                    contentDescription = null,
                    modifier = Modifier.size(FilterChipDefaults.IconSize),
                )
            }
        } else {
            null
        },
    )
}

private fun titleOf(kind: SearchKind): Int = when (kind) {
    SearchKind.ALL -> R.string.search_kind_all
    SearchKind.SONGS -> R.string.search_kind_songs
    SearchKind.ALBUMS -> R.string.search_kind_albums
    SearchKind.ARTISTS -> R.string.search_kind_artists
}

private fun titleOf(place: SearchPlace): Int = when (place) {
    SearchPlace.ALL -> R.string.search_place_all
    SearchPlace.PHONE -> R.string.search_place_phone
    SearchPlace.CLOUD -> R.string.search_place_cloud
    SearchPlace.DOWNLOADED -> R.string.search_place_downloaded
}

private val PILL_HEIGHT = 56.dp
