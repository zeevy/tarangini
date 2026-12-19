/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.di

import com.siliconcircuits.tarangini.core.data.local.TaranginiDatabase
import com.siliconcircuits.tarangini.core.data.local.dao.SearchDao
import com.siliconcircuits.tarangini.core.data.repository.DefaultRecentSearches
import com.siliconcircuits.tarangini.core.data.repository.DefaultSearchRepository
import com.siliconcircuits.tarangini.core.domain.repository.SearchRepository
import com.siliconcircuits.tarangini.core.domain.search.RecentSearches
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** What the search of the library needs. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class SearchModule {
    @Binds
    abstract fun searchRepository(repository: DefaultSearchRepository): SearchRepository

    @Binds
    abstract fun recentSearches(searches: DefaultRecentSearches): RecentSearches

    companion object {
        @Provides
        fun searchDao(database: TaranginiDatabase): SearchDao = database.searchDao()
    }
}
