/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight

/** [text] with the character ranges of [match] marked, as the words that a search found. */
@Composable
internal fun marked(text: String, match: List<IntRange>): AnnotatedString {
    if (match.isEmpty()) return AnnotatedString(text)
    val mark = matchStyle()
    return buildAnnotatedString {
        append(text)
        match.forEach { range -> markRange(range, text.length, mark) }
    }
}

@Composable
internal fun matchStyle(): SpanStyle =
    SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)

// A range outside the text is ignored, so a stale range can never crash a row.
internal fun AnnotatedString.Builder.markRange(range: IntRange, length: Int, style: SpanStyle) {
    if (range.first >= 0 && range.last < length && !range.isEmpty()) addStyle(style, range.first, range.last + 1)
}
