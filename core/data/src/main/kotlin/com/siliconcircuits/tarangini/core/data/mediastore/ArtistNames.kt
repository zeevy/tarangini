/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.mediastore

import com.siliconcircuits.tarangini.core.data.scan.artistNames as namesInTag

/**
 * The name under which the database step that fills the single artists calls the parser. A step is
 * never edited, so this stays here. New code calls the one in the scan package.
 */
internal fun artistNames(tag: String?): List<String> = namesInTag(tag)
