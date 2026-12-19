/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.local.migration

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Version 6 to 7: the counters of the Your stats screen.
 *
 * Two new tables and one new column. Nothing that exists is changed, and the new rows start empty
 * (the new column is 0 for every song already played).
 */
internal object UsageStats : Migration(FROM_VERSION, TO_VERSION) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `listening_days` (" +
                "`day` INTEGER NOT NULL, `listened_ms` INTEGER NOT NULL, `car_ms` INTEGER NOT NULL, " +
                "`songs_played` INTEGER NOT NULL, PRIMARY KEY(`day`))",
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `data_days` (" +
                "`day` INTEGER NOT NULL, `kind` TEXT NOT NULL, `network` TEXT NOT NULL, " +
                "`bytes` INTEGER NOT NULL, PRIMARY KEY(`day`, `kind`, `network`))",
        )
        connection.execSQL("ALTER TABLE `song_plays` ADD COLUMN `listened_ms` INTEGER NOT NULL DEFAULT 0")
    }
}

private const val FROM_VERSION = 6
private const val TO_VERSION = 7
