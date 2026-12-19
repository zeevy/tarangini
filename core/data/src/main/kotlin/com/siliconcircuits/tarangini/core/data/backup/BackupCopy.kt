/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.backup

import com.siliconcircuits.tarangini.core.data.common.TimeSource
import com.siliconcircuits.tarangini.core.data.di.IoDispatcher
import com.siliconcircuits.tarangini.core.data.playlist.SongFileFinder
import com.siliconcircuits.tarangini.core.domain.backup.BackupRestore
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * How a copy was restored.
 *
 * @property waiting what the copy names and this phone does not have yet, as the text of a backup,
 * or null when everything was found
 */
internal data class RestoredCopy(val result: BackupRestore, val waiting: String? = null)

/**
 * The backup as [DefaultPhoneBackup] keeps it. On a new phone the music can arrive after the app, so
 * what is not found is kept as "waiting": it stays in every new copy, and is added when its file
 * shows up. What the person removes is never put back, because only things never found wait.
 */
internal interface BackupCopy {
    /** What is here now together with [waiting]. */
    suspend fun text(waiting: String?): String

    /** Adds what the copy [text] holds to what is here. The text is not trusted. */
    suspend fun restore(text: String): RestoredCopy

    /** Adds what of [waiting] is here by now. Returns what still waits, or null. */
    suspend fun addWaiting(waiting: String): String?
}

internal class DefaultBackupCopy @Inject constructor(
    private val sources: BackupSources,
    private val time: TimeSource,
    @param:IoDispatcher private val io: CoroutineDispatcher,
) : BackupCopy {
    private val restorer = BackupRestorer(sources)
    private val finder = SongFileFinder(sources.backup::filesNamed)

    override suspend fun text(waiting: String?): String = withContext(io) {
        val here = sources.content()
        BackupFormat.write(waiting?.let(::contentOf)?.let { here.with(it) } ?: here, time.nowMs())
    }

    override suspend fun restore(text: String): RestoredCopy = withContext(io) {
        when (val read = readOwn(text)) {
            BackupRead.NotABackup -> RestoredCopy(BackupRestore.NotABackup)

            BackupRead.Newer -> RestoredCopy(BackupRestore.NewerVersion)

            // Before the first scan no song can be found.
            is BackupRead.Read -> if (read.content.namesSongs() && !sources.backup.hasSongs()) {
                RestoredCopy(BackupRestore.NoLibrary)
            } else {
                val done = restorer.restore(read.content, replace = false, now = time.nowMs())
                RestoredCopy(done, waitingOf(read.content, find(read.content))?.let(::textOf))
            }
        }
    }

    override suspend fun addWaiting(waiting: String): String? = withContext(io) {
        val content = contentOf(waiting) ?: return@withContext null
        val found = find(content)
        val now = time.nowMs()
        val favourites = content.favourites.mapNotNull { found[it] }.distinct()
        sources.backup.addFavourites(favourites, firstAt = now - favourites.size)
        // A playlist the person deleted or renamed meanwhile is not made again.
        val here = sources.playlists.playlists().associate { it.name.lowercase() to it.id }
        val kept = content.playlists.filter { it.name.lowercase() in here }
        kept.forEach { playlist ->
            val songs = playlist.songs.mapNotNull { found[it] }
            if (songs.isNotEmpty()) sources.playlists.addAll(here.getValue(playlist.name.lowercase()), songs)
        }
        val known = sources.choices.settings.audioFolders().toSet()
        content.settings?.hiddenFolders.orEmpty().filter { it in known }
            .forEach { sources.choices.settings.setFolderHidden(it, true) }
        waitingOf(content.copy(playlists = kept), found)?.let(::textOf)
    }

    /** The song of each path, or null. */
    private suspend fun find(content: BackupContent): Map<String, Long?> {
        val named = (content.favourites + content.playlists.flatMap { it.songs }).distinct()
        return named.zip(finder.find(named)).toMap()
    }

    private suspend fun waitingOf(content: BackupContent, found: Map<String, Long?>): BackupContent? {
        val known = sources.choices.settings.audioFolders().toSet()
        val folders = content.settings?.hiddenFolders.orEmpty().filterNot { it in known }
        val waiting = BackupContent(
            settings = BackupSettings(hiddenFolders = folders).takeIf { folders.isNotEmpty() },
            favourites = content.favourites.filter { found[it] == null },
            playlists = content.playlists.mapNotNull { playlist ->
                playlist.copy(songs = playlist.songs.filter { found[it] == null }).takeIf { it.songs.isNotEmpty() }
            },
        )
        return waiting.takeIf { it != BackupContent() }
    }

    private fun textOf(content: BackupContent) = BackupFormat.write(content, time.nowMs())

    private fun contentOf(text: String) = (readOwn(text) as? BackupRead.Read)?.content

    private fun readOwn(text: String) = BackupFormat.read(text, BackupFormat.MAX_SONGS_IN_PLAYLISTS)

    private fun BackupContent.namesSongs() = favourites.isNotEmpty() || playlists.any { it.songs.isNotEmpty() }

    /** This, and what waits: songs of a playlist that is still here, favourites and hidden folders. */
    private fun BackupContent.with(waiting: BackupContent): BackupContent {
        // Two playlists can have one name. Their waiting songs go to the first of them, and only once.
        val songs = waiting.playlists.groupBy { it.name.lowercase() }
            .mapValues { (_, same) -> same.flatMap { it.songs } }
            .toMutableMap()
        val folders = waiting.settings?.hiddenFolders.orEmpty()
        return BackupContent(
            settings = settings?.let { it.copy(hiddenFolders = (it.hiddenFolders + folders).distinct().sorted()) },
            favourites = (favourites + waiting.favourites).distinct(),
            playlists = playlists.map { it.copy(songs = it.songs + songs.remove(it.name.lowercase()).orEmpty()) },
        )
    }
}
