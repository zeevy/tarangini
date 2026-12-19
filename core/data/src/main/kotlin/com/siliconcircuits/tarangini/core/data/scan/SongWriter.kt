/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.scan

import com.siliconcircuits.tarangini.core.data.local.dao.LibraryDao
import com.siliconcircuits.tarangini.core.data.local.entity.SongEntity
import com.siliconcircuits.tarangini.core.data.local.entity.SongSource
import com.siliconcircuits.tarangini.core.data.local.sortKey
import javax.inject.Inject

/**
 * Writes what a scan found into the library, for the files of the phone and for the files of the
 * other storage sources alike, so both keep the same rules: a song is saved with "insert, or change
 * the row with the same key", and a song whose file is gone is only marked at first.
 */
internal class SongWriter @Inject constructor(store: ScanStore) {
    /** The library tables, also read by the scans to plan their work. */
    val library: LibraryDao = store.library
    private val genres = store.genres
    private val artists = store.artists

    /**
     * Writes [plan] for the songs of [source]: saves the new and changed files in batches of
     * [BATCH_SIZE], each in one transaction, and tells [progress] after each batch. Then it marks
     * the songs whose file is gone and removes those gone for too long.
     *
     * The clean-up of unused albums, artists, genres and folders runs after a plan that changes songs
     * or removes some. A scan that writes in parts passes `cleanUp = false` for each part and calls
     * [removeUnused] once at the end.
     */
    suspend fun write(
        plan: ScanPlan,
        now: Long,
        source: SongSource,
        progress: (done: Int, total: Int) -> Unit,
        cleanUp: Boolean = plan.updated.isNotEmpty() || plan.expired.isNotEmpty() || plan.refiled.isNotEmpty(),
    ) {
        val newIds = plan.added.mapTo(HashSet()) { it.id }
        val toSave = plan.added + plan.updated
        val ids = SavedIds()
        var done = 0
        toSave.chunked(BATCH_SIZE).forEach { batch ->
            library.inOneTransaction {
                batch.forEach { file ->
                    // In the same transaction as the save, so a song never has a new file id with old tags.
                    plan.moved[file.id]?.let { songId -> library.setSourceId(songId, file.id) }
                    save(file, source, ids, isNew = file.id in newIds)
                }
            }
            done += batch.size
            progress(done, toSave.size)
        }
        setFileFacts(source, plan.refiled)
        library.markMissing(plan.gone, now)
        library.markMissing(plan.hidden, LibraryDao.HIDDEN_SINCE)
        library.setMissingSince(plan.lostWhileHidden, now)
        if (cleanUp) removeForGood(plan.expired)
    }

    /** Removes the albums, artists, genres and folders that no song uses any more. */
    suspend fun removeUnused() = removeForGood(emptyList())

    /**
     * Gives stored songs of [source] the change time, size, file name and folder of [files] and nothing
     * else, so their tags stay. The scan uses it for a file whose tags could not be read (its marker is
     * the change time) and for a file that only moved to another folder. The size is written too: a row
     * with an old size would look changed at every scan and never settle. Old empty folders are left for
     * the clean-up.
     */
    suspend fun setFileFacts(source: SongSource, files: List<AudioFile>) {
        val byId = files.associateBy { it.id }
        val ids = SavedIds()
        byId.keys.chunked(LibraryDao.MAX_IDS).forEach { part ->
            library.inOneTransaction {
                library.songsBySourceIds(source, part).forEach { row ->
                    byId[row.song.sourceId]?.let { file ->
                        library.saveSong(
                            row.song.copy(
                                dateModified = file.dateModified,
                                sizeBytes = file.sizeBytes,
                                fileName = file.fileName,
                                folderId = ids.folder(file.folderPath),
                            ),
                        )
                    }
                }
            }
        }
    }

    /**
     * Removes the songs that have been gone for too long, and then the
     * albums, artists and folders that no song uses any more. Only a changed
     * or removed song can leave one of those behind. It runs last, because
     * an album saved for a song that is not saved yet would count as unused,
     * and in one transaction, so a scan that is stopped leaves no half.
     */
    private suspend fun removeForGood(songIds: List<Long>) = library.inOneTransaction {
        library.deleteSongs(songIds)
        genres.deleteUnusedGenres()
        library.deleteUnusedAlbums()
        library.deleteUnusedArtists()
        while (library.deleteUnusedFolders() > 0) {
            // A folder that held only empty folders is empty after the pass before.
        }
    }

    private suspend fun save(file: AudioFile, source: SongSource, ids: SavedIds, isNew: Boolean) {
        val artist = file.artist.orEmpty()
        // The album belongs to the artist of the whole album, so a collection by many artists stays one album.
        val albumId = ids.album(file.album.orEmpty(), ids.artist(file.albumArtist ?: artist), file.year)
        // A file named only ".mp3" has no name before the ending; it shows its whole name.
        val title = file.title ?: file.fileName.substringBeforeLast('.').ifBlank { file.fileName }
        val songId = library.saveSong(
            SongEntity(
                source = source,
                sourceId = file.id,
                title = title,
                titleKey = sortKey(title),
                artistId = ids.artist(artist),
                albumId = albumId,
                folderId = ids.folder(file.folderPath),
                fileName = file.fileName,
                mimeType = file.mimeType,
                durationMs = file.durationMs ?: 0,
                sizeBytes = file.sizeBytes,
                trackNumber = file.trackNumber,
                discNumber = file.discNumber,
                year = file.year,
                dateAdded = file.dateAdded,
                dateModified = file.dateModified,
            ),
            isNew = isNew,
        )
        genres.setGenres(songId, genreNames(file.genre).map { ids.genre(it) })
        artists.setArtists(songId, artistNames(artist).map { ids.artist(it) })
    }

    /**
     * The ids of the artists, albums and folders saved in this scan. Most
     * songs share them with the song before, so each is saved once for a
     * scan and not once for a song.
     */
    private inner class SavedIds {
        private val artists = HashMap<String, Long>()
        private val albums = HashMap<Triple<Long, String, Int?>, Long>()
        private val folders = HashMap<String, Long?>()
        private val genreIds = HashMap<String, Long>()

        suspend fun artist(name: String): Long =
            artists.getOrPut(sortKey(name)) { library.saveArtist(name, sortKey(name)) }

        /** The year is part of the key, so the first song that has a year gives it to its album. */
        suspend fun genre(name: String): Long =
            genreIds.getOrPut(sortKey(name)) { genres.saveGenre(name, sortKey(name)) }

        suspend fun album(title: String, artistId: Long, year: Int?): Long =
            albums.getOrPut(Triple(artistId, sortKey(title), year)) {
                library.saveAlbum(title, sortKey(title), artistId, year)
            }

        /** Saves the folder with this path and every folder above it, and returns its id. No path gives no folder. */
        suspend fun folder(path: String): Long? = folders.getOrPut(path) {
            if (path.isEmpty()) {
                null
            } else {
                val parent = path.substringBeforeLast('/', missingDelimiterValue = "")
                library.saveFolder(path, name = path.substringAfterLast('/'), parentId = folder(parent))
            }
        }
    }

    private companion object {
        /** Songs saved in one transaction. Large enough to be fast, small enough that the progress moves. */
        const val BATCH_SIZE = 100
    }
}
