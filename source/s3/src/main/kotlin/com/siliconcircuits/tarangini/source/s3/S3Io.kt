/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.source.s3

import javax.inject.Qualifier

/** The dispatcher for network and file work of the S3 source. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
internal annotation class S3Io
