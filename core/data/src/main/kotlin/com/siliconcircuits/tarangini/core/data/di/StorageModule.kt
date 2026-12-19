/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.di

import com.siliconcircuits.tarangini.core.data.repository.DefaultDownloadSettings
import com.siliconcircuits.tarangini.core.data.storage.DefaultArtistPhotos
import com.siliconcircuits.tarangini.core.domain.download.DownloadSettings
import com.siliconcircuits.tarangini.core.domain.library.ArtistPhotos
import com.siliconcircuits.tarangini.core.domain.storage.StorageProvider
import com.siliconcircuits.tarangini.core.domain.storage.StorageSources
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds
import javax.inject.Singleton

/** Makes the registry of the storage sources. Each module adds its `StorageProvider` with `@IntoSet`. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class StorageModule {
    @Multibinds
    abstract fun storageProviders(): Set<StorageProvider>

    @Binds
    abstract fun downloadSettings(settings: DefaultDownloadSettings): DownloadSettings

    @Binds
    abstract fun artistPhotos(photos: DefaultArtistPhotos): ArtistPhotos

    companion object {
        // The domain module is plain Kotlin with no injection library, so the registry is made here.
        @Provides
        @Singleton
        fun storageSources(providers: Set<@JvmSuppressWildcards StorageProvider>): StorageSources =
            StorageSources(providers)
    }
}
