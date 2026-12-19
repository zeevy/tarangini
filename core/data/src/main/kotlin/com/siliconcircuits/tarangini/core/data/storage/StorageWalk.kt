/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.storage

import com.siliconcircuits.tarangini.core.data.scan.AudioFile
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import com.siliconcircuits.tarangini.core.domain.storage.StorageEntry
import com.siliconcircuits.tarangini.core.domain.storage.StorageSource

/**
 * The audio files of one storage source, found folder by folder from the top.
 *
 * Everything a source gives comes from outside, so it is checked: only `.mp3`, `.aac`, `.m4a` and
 * `.flac` files, at most [MAX_DEPTH] folders deep, [MAX_FOLDERS] folders, [MAX_ENTRIES] entries in one
 * folder and [MAX_FILES] files, names cut to [MAX_NAME] characters, and a folder that was seen
 * before is not walked again. A walk that stopped at a count limit is not complete: the files it did
 * not reach are not gone.
 *
 * A song's folder is `storage.<source id>/` and the folder names on the way, so the songs of a
 * source sit under one top folder of their own in the Folders list.
 */
internal class StorageWalk(private val source: StorageSource) {
    private val files = LinkedHashMap<String, AudioFile>()
    private val folders = ArrayDeque<Folder>()
    private var complete = true

    /** Every audio file of the source, up to the limits, each once. Call it once per walk. */
    suspend fun files(): Walked {
        val all = source.listAll()
        if (all != null) {
            flat(all)
        } else {
            walk()
        }
        return Walked(files.values.toList(), complete)
    }

    private suspend fun walk() {
        val seen = HashSet<String>()
        folders.addLast(Folder(path = "", place = topFolderOf(source.id), depth = 0))
        while (folders.isNotEmpty() && complete) {
            val folder = folders.removeFirst()
            when {
                seen.size >= MAX_FOLDERS || files.size >= MAX_FILES -> complete = false
                seen.add(folder.path) -> take(folder, source.list(folder.path))
            }
        }
    }

    /**
     * Builds the files from a flat list. The folder of a file comes from its name, which is its path
     * from the top. The limits are the same as in the walk of folders. The depth and the length are
     * checked before the name is cut into folders, so a very long name costs no work.
     */
    private fun flat(entries: List<StorageEntry>) {
        entries.forEach { entry ->
            if (entry.isFolder || entry.name.length > MAX_PATH) return@forEach
            val parts = entry.name.split('/')
            if (parts.size - 1 > MAX_DEPTH) return@forEach
            val place = parts.dropLast(1).fold(topFolderOf(source.id)) { path, folder -> "$path/${safeName(folder)}" }
            add(entry.copy(name = parts.last()), place)
        }
    }

    /** Takes the files of one folder and queues its folders. Anything past a limit makes the walk not complete. */
    private fun take(folder: Folder, entries: List<StorageEntry>) {
        if (entries.size > MAX_ENTRIES) complete = false
        entries.take(MAX_ENTRIES).forEach { entry ->
            when {
                entry.isFolder && folder.depth < MAX_DEPTH ->
                    folders.addLast(Folder(entry.path, "${folder.place}/${safeName(entry.name)}", folder.depth + 1))

                !entry.isFolder -> add(entry, folder.place)
            }
        }
    }

    /** Adds one file in [place], or marks the walk not complete when the file limit is reached. */
    private fun add(entry: StorageEntry, place: String) {
        if (files.size >= MAX_FILES) {
            complete = false
        } else {
            entry.toAudioFile(place)?.let { files.putIfAbsent(it.id, it) }
        }
    }

    private fun StorageEntry.toAudioFile(place: String): AudioFile? {
        val type = mimeTypeOf(name)
        val address = runCatching { StorageAddress(source.id, path) }.getOrNull()
        if (type == null || address == null) return null
        // Times below zero are kept for the scan's markers of unread tags, so a source cannot give one.
        val changed = (modifiedMs ?: 0L).coerceAtLeast(0L)
        return AudioFile(
            id = address.uri,
            fileName = safeName(name),
            folderPath = place,
            mimeType = type,
            title = null,
            artist = null,
            albumArtist = null,
            album = null,
            durationMs = null,
            sizeBytes = sizeBytes ?: 0L,
            trackNumber = null,
            discNumber = null,
            year = null,
            dateAdded = changed,
            dateModified = changed,
        )
    }

    private data class Folder(val path: String, val place: String, val depth: Int)

    /**
     * What a walk found.
     *
     * @property complete false when the walk stopped at a count limit, so files it did not reach may still be there
     */
    class Walked(val files: List<AudioFile>, val complete: Boolean)

    /** The walk limits and the folder names. */
    companion object {
        /** How deep the folders of a source are walked. */
        const val MAX_DEPTH = 10

        /** How many files of one source join the library. */
        const val MAX_FILES = 20_000

        /** How many folders of one source are listed. */
        const val MAX_FOLDERS = 5_000

        /** How many entries of one folder are looked at. */
        const val MAX_ENTRIES = 25_000

        /** The longest file or folder name that is kept. */
        const val MAX_NAME = 255

        /** The longest path from the top in a flat list, the longest key S3 allows. */
        const val MAX_PATH = 1_024

        /** The top folder of the songs of the source with [sourceId]. */
        fun topFolderOf(sourceId: String) = "storage.$sourceId"

        /** The source id of a top folder that [topFolderOf] made, or null for any other folder path. */
        fun sourceIdOfTop(folderPath: String): String? = folderPath.removePrefix("storage.").takeIf {
            it.length < folderPath.length && StorageAddress.isSourceId(it)
        }

        // A slash would split the name into two folders, and a control character has no place in a name.
        private fun safeName(name: String) =
            name.take(MAX_NAME).map { if (it == '/' || it.isISOControl()) '_' else it }.joinToString("").ifBlank { "_" }

        private fun mimeTypeOf(name: String): String? = when (name.substringAfterLast('.', "").lowercase()) {
            "mp3" -> "audio/mpeg"
            "aac" -> "audio/aac"
            "m4a" -> "audio/mp4"
            "flac" -> "audio/flac"
            else -> null
        }
    }
}
