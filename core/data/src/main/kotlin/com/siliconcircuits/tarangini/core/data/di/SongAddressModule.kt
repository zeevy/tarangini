/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.di

import com.siliconcircuits.tarangini.core.data.local.TaranginiDatabase
import com.siliconcircuits.tarangini.core.data.local.dao.ListAddressDao
import com.siliconcircuits.tarangini.core.data.local.dao.SongAddressDao
import com.siliconcircuits.tarangini.core.data.repository.DefaultSongAddresses
import com.siliconcircuits.tarangini.core.domain.library.SongAddresses
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** The media addresses of whole song lists, for Play all, Shuffle and the car. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class SongAddressModule {
    @Binds
    abstract fun songAddresses(addresses: DefaultSongAddresses): SongAddresses

    companion object {
        @Provides
        fun songAddressDao(database: TaranginiDatabase): SongAddressDao = database.songAddressDao()

        @Provides
        fun listAddressDao(database: TaranginiDatabase): ListAddressDao = database.listAddressDao()
    }
}
