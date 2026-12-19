/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.storage

import com.siliconcircuits.tarangini.core.domain.storage.StorageEntry
import com.siliconcircuits.tarangini.core.domain.storage.StorageSource
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * One pass over the files of the folder `Artists` of a storage, which brings the copies in [folder]
 * in step with them. The index is saved in parts, and the old copies are removed only at the end, so
 * a pass that is stopped half way keeps what it had and what it read.
 *
 * The name of a copy is made of a hash of the artist name and the size and change time of the file.
 * So a name from the storage is never a path on the phone, and a changed file gets a new name: it is
 * read again, and no old picture stays in memory.
 *
 * @param saved told each time the index was saved
 */
internal class ArtistPhotoPass(
    private val source: StorageSource,
    private val folder: ArtistPhotoFolder,
    private val saved: () -> Unit,
) {
    private var bytes = 0L
    private var complete = true

    /** Runs the pass, once. False when a file could not be read, so it is worth another try. */
    suspend fun run(entries: List<StorageEntry>): Boolean {
        val old = folder.index()
        val credits = copyCredits(entries, old.credits)
        val photos = LinkedHashMap(old.photos)
        val artists = HashSet<String>()
        var unsaved = 0
        photosOf(entries).forEach { (artist, entry) ->
            currentCoroutineContext().ensureActive()
            val name = copyPhoto(artist, entry, old.photos[artist])
            if (name == null) photos.remove(artist) else photos[artist] = name
            artists += artist
            if (++unsaved == DefaultArtistPhotos.SAVE_EVERY) {
                folder.save(ArtistPhotoIndex(photos, credits))
                saved()
                unsaved = 0
            }
        }
        photos.keys.retainAll(artists)
        val index = ArtistPhotoIndex(photos, credits)
        folder.save(index)
        folder.removeAllBut(index)
        saved()
        return complete
    }

    /** The photo of each artist, one file each. A file with `.jpg` in small letters wins over another. */
    private fun photosOf(entries: List<StorageEntry>): List<Pair<String, StorageEntry>> = entries
        .filter { (it.sizeBytes ?: 0L) <= DefaultArtistPhotos.MAX_PHOTO_BYTES }
        .mapNotNull { entry -> artistOf(entry.name)?.let { it to entry } }
        .sortedBy { (_, entry) -> !entry.name.endsWith(".jpg") }
        .distinctBy { (artist, _) -> artist }
        .take(DefaultArtistPhotos.MAX_PHOTOS)

    /** The artist a file of the folder is the photo of, or null when it is no photo or its name has a path. */
    private fun artistOf(fileName: String): String? {
        if (!fileName.endsWith(".jpg", ignoreCase = true)) return null
        val artist = fileName.dropLast(".jpg".length)
        val isPath = '/' in artist || '\\' in artist || artist == "." || artist == ".."
        return artist.takeIf { it.isNotBlank() && !isPath }
    }

    /** The name of the copy of the credits, or null when there is none. A failed read keeps the [old] one. */
    private fun copyCredits(entries: List<StorageEntry>, old: String?): String? {
        val entry = entries.firstOrNull { it.name == CREDITS && (it.sizeBytes ?: 0L) <= MAX_CREDITS_BYTES }
            ?: return null
        val name = "credits-${stampOf(entry)}.json"
        val copied = fetch(entry, folder.file(name), MAX_CREDITS_BYTES.toLong())
        return (if (copied) name else old)?.also { bytes += folder.file(it).length() }
    }

    /**
     * The name of the copy to show for [artist], or null for none. When the new file cannot be copied
     * the [old] one stays. Either has to fit in what is left of the space of this storage.
     */
    private fun copyPhoto(artist: String, entry: StorageEntry, old: String?): String? {
        val left = DefaultArtistPhotos.MAX_TOTAL_BYTES - bytes
        val name = "${hashOf(artist)}-${stampOf(entry)}.jpg"
        val limit = minOf(left, DefaultArtistPhotos.MAX_PHOTO_BYTES.toLong())
        val fits = (entry.sizeBytes ?: 0L) <= left && fetch(entry, folder.file(name), limit)
        val kept = listOfNotNull(name.takeIf { fits }, old).firstOrNull {
            folder.file(it).isFile && folder.file(it).length() <= left
        }
        kept?.let { bytes += folder.file(it).length() }
        return kept
    }

    /**
     * True when [target] has the bytes of [entry]: it was there before, or it was copied now. A file
     * of more than [limit] bytes is not copied. One that cannot be read makes the pass not complete.
     */
    private fun fetch(entry: StorageEntry, target: File, limit: Long): Boolean {
        if (target.isFile) return true
        val part = File(target.path + ".part")
        val copied = try {
            target.parentFile?.mkdirs()
            source.open(entry.path).use { input -> part.outputStream().use { input.copyAtMost(it, limit) } } &&
                part.renameTo(target)
        } catch (stopped: CancellationException) {
            throw stopped
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") failure: Exception) {
            complete = false
            false
        }
        if (!copied) part.delete()
        return copied
    }

    /** Copies to [output]. False when there are more than [limit] bytes: the stated size can be wrong. */
    private fun InputStream.copyAtMost(output: OutputStream, limit: Long): Boolean {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L
        while (total <= limit) {
            val count = read(buffer)
            if (count < 0) break
            total += count
            output.write(buffer, 0, count)
        }
        return total <= limit
    }

    private fun stampOf(entry: StorageEntry) = "${entry.sizeBytes ?: 0L}-${entry.modifiedMs ?: 0L}"

    private fun hashOf(artist: String): String =
        MessageDigest.getInstance("SHA-256").digest(artist.toByteArray()).joinToString("") { "%02x".format(it) }

    private companion object {
        const val CREDITS = "credits.json"
        const val MAX_CREDITS_BYTES = 1024 * 1024
    }
}
