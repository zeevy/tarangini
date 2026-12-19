/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

// This module gives the S3 code its dispatcher, so everything else can have it injected.
@file:Suppress("ForbiddenImport")

package com.siliconcircuits.tarangini.source.s3

import com.siliconcircuits.tarangini.core.domain.storage.StorageProvider
import com.siliconcircuits.tarangini.core.ui.extension.CloudSetup
import com.siliconcircuits.tarangini.core.ui.extension.SettingsExtension
import com.siliconcircuits.tarangini.source.s3.S3Connections
import com.siliconcircuits.tarangini.source.s3.S3StorageSource
import com.siliconcircuits.tarangini.source.s3.cloud.KeystoreSealer
import com.siliconcircuits.tarangini.source.s3.cloud.Sealer
import com.siliconcircuits.tarangini.source.s3.setup.S3CloudSetup
import com.siliconcircuits.tarangini.source.s3.setup.S3SettingsExtension
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/** Adds the S3 source, its Settings rows and its button of the first screens to the app. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class S3Module {
    @Binds
    @IntoSet
    abstract fun s3Settings(rows: S3SettingsExtension): SettingsExtension

    @Binds
    @IntoSet
    abstract fun s3CloudSetup(setup: S3CloudSetup): CloudSetup

    companion object {
        // The alias of the S3 secret never changes, or the saved connection could not be opened.
        @Provides
        fun sealer(): Sealer = KeystoreSealer(S3Connections.KEY_ALIAS)

        @Provides
        @S3Io
        fun s3Io(): CoroutineDispatcher = Dispatchers.IO

        // The one S3 source is given also with no connection, so its saved songs are kept.
        @Provides
        @IntoSet
        fun s3Storage(source: S3StorageSource): StorageProvider = StorageProvider { listOf(source) }
    }
}
