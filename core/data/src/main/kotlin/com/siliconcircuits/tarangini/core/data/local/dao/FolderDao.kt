/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.local.dao

import androidx.room3.Dao
import androidx.room3.Query
import com.siliconcircuits.tarangini.core.data.local.entity.FolderEntity

/** Reads the folders for the settings, where a hidden folder must still be listed. */
@Dao
internal interface FolderDao {
    /** The path of every folder with a song row in it, also when its songs are hidden or their files are gone. */
    @Query(
        """
            SELECT DISTINCT f.path FROM folders f
            JOIN songs s ON s.folder_id = f.id
            ORDER BY f.path COLLATE NOCASE
        """,
    )
    suspend fun pathsWithSongs(): List<String>

    /**
     * The folders directly inside [parentId], or the top folders when it is null. A folder is listed
     * only when it holds a song that is there, itself or in a folder inside it. The songs whose file
     * is gone stay in the database for a while, and their folder must not show empty.
     */
    @Query(
        """
        SELECT * FROM folders f WHERE f.parent_id IS :parentId AND EXISTS (
            SELECT 1 FROM songs s JOIN folders d ON d.id = s.folder_id WHERE s.missing_since IS NULL
            AND (d.id = f.id OR substr(d.path, 1, length(f.path) + 1) = f.path || '/')
        ) ORDER BY f.name, f.id
        """,
    )
    suspend fun childFolders(parentId: Long?): List<FolderEntity>
}
