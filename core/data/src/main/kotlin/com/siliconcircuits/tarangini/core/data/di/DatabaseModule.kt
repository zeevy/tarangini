/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.di

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.siliconcircuits.tarangini.core.data.local.TaranginiDatabase
import com.siliconcircuits.tarangini.core.data.local.dao.FavouriteDao
import com.siliconcircuits.tarangini.core.data.local.dao.FolderDao
import com.siliconcircuits.tarangini.core.data.local.dao.HistoryDao
import com.siliconcircuits.tarangini.core.data.local.dao.LetterDao
import com.siliconcircuits.tarangini.core.data.local.dao.LibraryDao
import com.siliconcircuits.tarangini.core.data.local.dao.PlaylistDao
import com.siliconcircuits.tarangini.core.data.local.dao.QueueDao
import com.siliconcircuits.tarangini.core.data.local.dao.ReportDao
import com.siliconcircuits.tarangini.core.data.local.dao.StationDao
import com.siliconcircuits.tarangini.core.data.local.dao.StationStreamDao
import com.siliconcircuits.tarangini.core.data.local.dao.StatsDao
import com.siliconcircuits.tarangini.core.data.local.dao.UsageDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
@Suppress("TooManyFunctions") // One function for each DAO of the database.
internal object DatabaseModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): TaranginiDatabase = TaranginiDatabase.MIGRATIONS
        .fold(Room.databaseBuilder<TaranginiDatabase>(context, TaranginiDatabase.FILE_NAME)) { builder, step ->
            builder.addMigrations(step)
        }
        .setDriver(AndroidSQLiteDriver())
        .build()

    @Provides
    fun favouriteDao(database: TaranginiDatabase): FavouriteDao = database.favouriteDao()

    @Provides
    fun statsDao(database: TaranginiDatabase): StatsDao = database.statsDao()

    @Provides
    fun usageDao(database: TaranginiDatabase): UsageDao = database.usageDao()

    @Provides
    fun reportDao(database: TaranginiDatabase): ReportDao = database.reportDao()

    @Provides
    fun folderDao(database: TaranginiDatabase): FolderDao = database.folderDao()

    @Provides
    fun historyDao(database: TaranginiDatabase): HistoryDao = database.historyDao()

    @Provides
    fun libraryDao(database: TaranginiDatabase): LibraryDao = database.libraryDao()

    @Provides
    fun letterDao(database: TaranginiDatabase): LetterDao = database.letterDao()

    @Provides
    fun playlistDao(database: TaranginiDatabase): PlaylistDao = database.playlistDao()

    @Provides
    fun queueDao(database: TaranginiDatabase): QueueDao = database.queueDao()

    @Provides
    fun stationDao(database: TaranginiDatabase): StationDao = database.stationDao()

    @Provides
    fun stationStreamDao(database: TaranginiDatabase): StationStreamDao = database.stationStreamDao()
}
