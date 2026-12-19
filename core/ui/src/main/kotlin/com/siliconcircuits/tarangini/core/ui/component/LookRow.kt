/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.siliconcircuits.tarangini.core.ui.R
import com.siliconcircuits.tarangini.core.ui.theme.AppText
import com.siliconcircuits.tarangini.core.ui.theme.IconSize
import com.siliconcircuits.tarangini.core.ui.theme.Radii

/**
 * One row of a list in the look of the app: a tile at the start, the title with a line under it,
 * and room for a button after it. The row is one button that does [onClick]; TalkBack names that
 * with [clickLabel].
 *
 * @param lead the tile at the start, such as [AlbumArt] or [IconTile]
 * @param meta a short value in digits, such as "4:05", or null. With [metaInline] it ends the line
 *   under the title ("Ravi Shankar · 4:05"); else it stands at the end of the row
 * @param isCurrent true for the row of the song that plays: it is lit
 * @param dimmed true for a row that cannot be used now: the title takes the quiet colour of the line under it
 * @param bars true to show the three level bars before the title of the row that plays
 * @param columns more texts after the title, each in its own column, as in the songs table of a
 *   tablet; the [meta] then has a fixed width so the columns line up
 * @param titleMarks small icons after the title, such as the heart and the cloud
 * @param mark a small icon at the start of the line under the title, such as the download mark;
 *   it takes no width from the end of the row
 * @param titleMatch character ranges of the title to mark, as a search does for the words found
 * @param subMatch the same for the start of the line under the title
 * @param onLongClick what a long press does, or null for nothing
 * @param end a button after the row, such as a menu, or nothing
 */
@Composable
fun LookRow(
    title: String,
    sub: String?,
    onClick: () -> Unit,
    clickLabel: String,
    lead: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    meta: String? = null,
    isCurrent: Boolean = false,
    dimmed: Boolean = false,
    columns: List<String> = emptyList(),
    mark: (@Composable () -> Unit)? = null,
    metaInline: Boolean = false,
    bars: Boolean = false,
    titleMarks: (@Composable RowScope.() -> Unit)? = null,
    titleMatch: List<IntRange> = emptyList(),
    subMatch: List<IntRange> = emptyList(),
    onLongClick: (() -> Unit)? = null,
    end: @Composable () -> Unit = {},
) {
    val colours = MaterialTheme.colorScheme
    // With a large font the time gets a line of its own under the text, so it is never split and
    // the title keeps the whole width of the row.
    val inline = metaInline && columns.isEmpty() && rowTextLines() == 1
    val stacked = metaInline && columns.isEmpty() && !inline
    // Every row is set in from the edges of its card, as the row that plays has a ground of its own.
    // The content stays where a card with no inset would put it.
    val ground = if (isCurrent) {
        Modifier.clip(
            MaterialTheme.shapes.medium,
        ).background(colours.secondaryContainer)
    } else {
        Modifier
    }
    Row(
        modifier = modifier.padding(horizontal = RowInset).then(ground),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = RowHeight)
                .combinedClickable(onClickLabel = clickLabel, onClick = onClick, onLongClick = onLongClick)
                .padding(start = RowStart - RowInset, top = 8.dp, bottom = 8.dp, end = RowEnd - RowInset),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RowGap),
        ) {
            lead()
            val titleWeight = if (columns.isEmpty()) 1f else TITLE_COLUMN
            Column(Modifier.weight(titleWeight)) {
                TitleLine(title, isCurrent, dimmed, bars, titleMarks, titleMatch)
                if (hasSubLine(sub, mark, inline, meta)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        mark?.invoke()
                        SubLine(sub, if (inline) meta else null, colours.onSurfaceVariant, subMatch)
                    }
                }
                if (stacked) TrailingTime(meta, inTable = false)
            }
            columns.forEach { text ->
                Text(
                    text = text,
                    modifier = Modifier.weight(OTHER_COLUMN),
                    style = AppText.rowSub,
                    color = colours.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!inline && !stacked) EndTime(meta, inTable = columns.isNotEmpty())
        }
        end()
    }
}

private fun hasSubLine(sub: String?, mark: (@Composable () -> Unit)?, inline: Boolean, meta: String?): Boolean =
    sub != null || mark != null || (inline && meta != null)

// The title with the bars of a playing song before it and the marks after it.
@Composable
private fun TitleLine(
    title: String,
    isCurrent: Boolean,
    dimmed: Boolean,
    bars: Boolean,
    marks: (@Composable RowScope.() -> Unit)?,
    match: List<IntRange>,
) {
    val colours = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (isCurrent && bars) PlayingBars()
        Text(
            text = marked(title, match),
            modifier = Modifier.weight(1f, fill = false),
            style = AppText.rowTitle,
            color = when {
                isCurrent -> colours.onSecondaryContainer
                dimmed -> colours.onSurfaceVariant
                else -> colours.onSurface
            },
            maxLines = rowTextLines(),
            overflow = TextOverflow.Ellipsis,
        )
        marks?.invoke(this)
    }
}

// The time at the end of the row. In a table a row with no time keeps its place, so the columns stay in line.
@Composable
private fun EndTime(meta: String?, inTable: Boolean) {
    if (meta == null && inTable) Spacer(Modifier.width(TimeColumn)) else TrailingTime(meta, inTable)
}

// The time at the end of the row, or under the text with a large font. In a table it has a column of its own.
@Composable
private fun TrailingTime(meta: String?, inTable: Boolean) {
    meta?.let {
        Text(
            text = it,
            modifier = if (inTable) Modifier.widthIn(min = TimeColumn) else Modifier,
            style = AppText.monoLabel,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            maxLines = 1,
        )
    }
}

// The line under the title: the text, then the time in digits after a dot. When the line is too
// narrow the text shrinks and gets its dots; the time keeps its whole width.
@Composable
private fun SubLine(sub: String?, time: String?, color: Color, match: List<IntRange>) {
    if (sub == null && time == null) return
    val mark = matchStyle()
    Row {
        if (sub != null) {
            val text = buildAnnotatedString {
                append(sub)
                match.forEach { range -> markRange(range, sub.length, mark) }
            }
            Text(
                text = text,
                modifier = Modifier.weight(1f, fill = false),
                style = AppText.rowSub,
                color = color,
                maxLines = rowTextLines(),
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (time != null) {
            val text = buildAnnotatedString {
                if (sub != null) append(" \u00B7 ")
                append(time)
            }
            Text(text = text, style = AppText.rowSub, color = color, maxLines = 1, softWrap = false)
        }
    }
}

/** Three bars of different heights before the title of the song that plays. */
@Composable
fun PlayingBars(modifier: Modifier = Modifier) {
    val colour = MaterialTheme.colorScheme.primary
    Row(
        modifier = modifier.height(14.dp).clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        listOf(6.dp, 14.dp, 9.dp).forEach { height ->
            Box(Modifier.size(width = 3.dp, height = height).background(colour, RoundedCornerShape(Radii.tiny)))
        }
    }
}

/**
 * A small tile with an icon on the accent tint, for a row that is not a song: a genre, a folder,
 * a playlist. With [round] and no icon it shows the [initials], as for an artist, and [photo] over them.
 */
@Composable
fun IconTile(
    icon: Painter?,
    modifier: Modifier = Modifier,
    initials: String = "",
    round: Boolean = false,
    photo: String? = null,
) {
    val colours = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .size(TileSize)
            .clip(if (round) CircleShape else MaterialTheme.shapes.small)
            .background(colours.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(IconSize.action),
                tint = colours.onSecondaryContainer,
            )
        } else {
            Text(
                text = initials,
                color = colours.onSecondaryContainer,
                style = MaterialTheme.typography.titleSmall,
            )
        }
        TilePhoto(photo)
    }
}

/** The arrow at the end of a row that opens a list. The whole row is the button, so it says nothing. */
@Composable
fun OpenArrow(modifier: Modifier = Modifier) {
    Box(modifier.width(40.dp).heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
        Icon(
            painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Up to two first letters of the words of [name], such as "MR" for "Morning Ragas". Signs before a letter
 * are skipped ("'Baava'Boys" gives "B").
 */
fun initialsOf(name: String): String = name.split(' ')
    .mapNotNull { word -> word.firstOrNull { it.isLetterOrDigit() } }
    .take(2)
    .joinToString("") { it.uppercase() }
    // A name of signs only ("+") shows its first sign, so its tile is never empty.
    .ifEmpty { name.trim().take(1) }

/** The side of a tile at the start of a row. */
val TileSize = 40.dp

private val RowHeight = 64.dp
private val RowInset = 4.dp

// The edges and the gap inside a row. The header of the songs table uses them too, to line up.
internal val RowStart = 16.dp
internal val RowEnd = 4.dp
internal val RowGap = 16.dp

/** The width of one icon button at the end of a row: the heart or the menu. */
internal val ButtonWidth = 48.dp

// The share of the width of the title and of each other column in a table row.
internal const val TITLE_COLUMN = 2f
internal const val OTHER_COLUMN = 1.3f

/** The width of the time at the end of a table row: room for "1:02:03". */
internal val TimeColumn = 60.dp
