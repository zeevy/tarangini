/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.storage

import android.net.Uri
import com.siliconcircuits.tarangini.core.domain.model.ArtistPhoto
import java.io.File
import java.io.IOException
import java.util.UUID
import org.json.JSONException
import org.json.JSONObject

/**
 * The copies of one storage on the phone: the photos, a copy of its `credits.json`, `index.json`,
 * which says which file is which, and a mark while a copy is still to be done.
 */
internal class ArtistPhotoFolder(private val folder: File) {
    /** The file at [name] in this folder. */
    fun file(name: String) = File(folder, name)

    fun index(): ArtistPhotoIndex {
        val json = jsonOf(file(INDEX)) ?: return ArtistPhotoIndex()
        val photos = json.optJSONObject(PHOTOS) ?: JSONObject()
        return ArtistPhotoIndex(
            photos = photos.keys().asSequence().associateWith { photos.optString(it) },
            credits = json.optString(CREDITS).ifEmpty { null },
        )
    }

    /** Saves [index] in one step, so a stop half way leaves the old one. */
    fun save(index: ArtistPhotoIndex) {
        folder.mkdirs()
        val part = file("$INDEX.part")
        val json = JSONObject().put(PHOTOS, JSONObject(index.photos)).put(CREDITS, index.credits)
        part.writeText(json.toString())
        part.renameTo(file(INDEX))
    }

    /** Removes every copy that [index] does not name. */
    fun removeAllBut(index: ArtistPhotoIndex) {
        val kept = index.photos.values.toSet() + listOfNotNull(index.credits) + INDEX + DUE
        folder.listFiles().orEmpty().filterNot { it.name in kept }.forEach { it.delete() }
    }

    /** Marks that the copies are to be brought in step. */
    fun markDue() {
        folder.mkdirs()
        file(DUE).writeText(UUID.randomUUID().toString())
    }

    /** The mark of the copy that is still to be done, or null when there is none. Each [markDue] makes a new one. */
    fun dueMark(): String? = file(DUE).takeIf { it.isFile }?.readText()

    /** Takes the mark away, unless a new one was made since [mark] was read. */
    fun done(mark: String) {
        if (dueMark() == mark) file(DUE).delete()
    }

    /** The photos by artist name, each with its author and licence. */
    fun photos(): Map<String, ArtistPhoto> {
        val index = index()
        val credits = index.credits?.let { jsonOf(file(it)) }
        return index.photos.mapNotNull { (artist, name) ->
            val file = file(name)
            val credit = credits?.optJSONObject(artist)
            val photo = ArtistPhoto(Uri.fromFile(file).toString(), textOf(credit, "author"), textOf(credit, "licence"))
            if (file.isFile) artist to photo else null
        }.toMap()
    }

    /** The object in [file], or null when there is no file or it is not a JSON object. */
    private fun jsonOf(file: File): JSONObject? = try {
        // Some editors put a byte order mark in front.
        JSONObject(file.readText().removePrefix("\uFEFF"))
    } catch (@Suppress("SwallowedException") missing: IOException) {
        null
    } catch (@Suppress("SwallowedException") broken: JSONException) {
        null
    } catch (@Suppress("SwallowedException") tooDeep: StackOverflowError) {
        // The reader of JSON calls itself for each level, so very deep nesting ends here.
        null
    }

    private fun textOf(credit: JSONObject?, key: String): String = (credit?.opt(key) as? String).orEmpty()
        .take(MAX_CREDIT)
        .map { if (it.isISOControl()) ' ' else it }
        .joinToString("")
        .trim()

    /** The names and limits of the files. */
    companion object {
        /** The longest author or licence that is kept. */
        const val MAX_CREDIT = 200

        private const val INDEX = "index.json"
        private const val DUE = "due"
        private const val PHOTOS = "photos"
        private const val CREDITS = "credits"
    }
}
