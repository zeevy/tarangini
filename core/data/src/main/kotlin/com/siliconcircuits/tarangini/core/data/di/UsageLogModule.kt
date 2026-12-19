/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.di

import com.siliconcircuits.tarangini.core.data.diagnostics.DefaultUsageLog
import com.siliconcircuits.tarangini.core.domain.diagnostics.UsageLog
import com.siliconcircuits.tarangini.core.domain.diagnostics.UsageLogWriter
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds
import javax.inject.Singleton

/** The usage log and its writers. The set is empty unless the debug build adds a writer. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class UsageLogModule {
    @Multibinds
    abstract fun writers(): Set<UsageLogWriter>

    companion object {
        @Provides
        @Singleton
        fun usageLog(writers: Set<@JvmSuppressWildcards UsageLogWriter>): UsageLog = DefaultUsageLog(writers)
    }
}
