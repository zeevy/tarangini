/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.repository

import com.siliconcircuits.tarangini.core.data.local.FtsQuery
import com.siliconcircuits.tarangini.core.data.local.dao.LibraryDao
import com.siliconcircuits.tarangini.core.data.local.dao.SearchDao
import com.siliconcircuits.tarangini.core.data.local.dao.SongRow
import com.siliconcircuits.tarangini.core.data.local.entity.SongSource
import com.siliconcircuits.tarangini.core.data.local.sortKey
import com.siliconcircuits.tarangini.core.data.mapper.toAlbum
import com.siliconcircuits.tarangini.core.data.mapper.toArtist
import com.siliconcircuits.tarangini.core.data.mapper.toSong
import com.siliconcircuits.tarangini.core.domain.download.DownloadState
import com.siliconcircuits.tarangini.core.domain.download.SongDownloads
import com.siliconcircuits.tarangini.core.domain.model.SearchPlace
import com.siliconcircuits.tarangini.core.domain.model.SearchResults
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.domain.repository.SearchRepository
import com.siliconcircuits.tarangini.core.domain.search.ClosestName
import dagger.Lazy
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * Search through the full text table of the songs.
 *
 * The downloads are taken only when a search asks for downloaded songs, so a search from the car
 * never opens the download manager.
 */
internal class DefaultSearchRepository @Inject constructor(
    private val searches: SearchDao,
    private val library: LibraryDao,
    private val downloads: Lazy<SongDownloads>,
) : SearchRepository {
    override suspend fun search(text: String, limit: Int, place: SearchPlace, inside: Boolean): SearchResults {
        require(limit in 1..SearchRepository.MAX_LIMIT) { "A search gives 1 to ${SearchRepository.MAX_LIMIT} rows" }
        // The text can come from any app that may talk to the player, so its length is not trusted.
        val asked = text.take(MAX_TEXT_LENGTH)
        val anywhere = FtsQuery.prefix(asked)
        return when {
            anywhere == null -> SearchResults()

            place == SearchPlace.DOWNLOADED ->
                SearchResults(songs = downloadedSongs(anywhere, asked, limit, inside))

            else -> {
                val found = anyWhere(anywhere, asked, limit, sourceOf(place), inside)
                if (found.isEmpty && inside) misspelled(asked, limit, sourceOf(place)) else found
            }
        }
    }

    /**
     * Search again with the name nearest to [asked], for a text with a spelling mistake such as
     * "Devine" for "Divine". It reads every name, so it runs only after a search found nothing.
     */
    private suspend fun misspelled(asked: String, limit: Int, source: SongSource?): SearchResults {
        val near = closestName(asked)?.takeIf { !it.equals(asked, ignoreCase = true) }
        val query = near?.let(FtsQuery::prefix)
        return if (near == null || query == null) SearchResults() else anyWhere(query, near, limit, source, false)
    }

    /**
     * The three groups. The full text table finds the words that start a word; when a group still
     * has room, the names that hold the words in the middle of a word follow.
     */
    private suspend fun anyWhere(
        query: String,
        asked: String,
        limit: Int,
        source: SongSource?,
        middle: Boolean,
    ): SearchResults {
        val start = startOf(asked)
        val inside = InsideWords.of(asked).takeIf { middle }
        val songs = searches.searchSongs(query, inColumn("title", asked), start, limit, source)
        val albums = searches.searchAlbums(inColumn("album", asked), start, limit, source)
        val artists = searches.searchArtists(inColumn("artist", asked), start, limit, source)
        return SearchResults(
            songs = songs.thenInside(inside, limit, source).map { it.toSong() },
            albums = albums.map { it.toAlbum() }.filledUp(limit, inside, { it.id }) { words ->
                searches.albumsInside(words.a, words.b, words.c, limit + albums.size, source)
                    .map { it.toAlbum() }
            },
            artists = artists.map { it.toArtist() }.filledUp(limit, inside, { it.id }) { words ->
                searches.artistsInside(words.a, words.b, words.c, limit + artists.size, source)
                    .map { it.toArtist() }
            },
        )
    }

    private suspend fun List<SongRow>.thenInside(words: InsideWords?, limit: Int, source: SongSource?): List<SongRow> {
        if (words == null || size >= limit) return this
        val found = map { it.song.id }.toSet()
        val ids = searches.songHitsInside(words.a, words.b, words.c, limit + size, source)
            .map { it.id }
            .filterNot { it in found }
            .take(limit - size)
        val rows = searches.songs(ids).associateBy { it.song.id }
        return this + ids.mapNotNull { rows[it] }
    }

    private suspend fun <T> List<T>.filledUp(
        limit: Int,
        words: InsideWords?,
        id: (T) -> Long,
        more: suspend (InsideWords) -> List<T>,
    ): List<T> = if (words == null || size >= limit) this else (this + more(words)).distinctBy(id).take(limit)

    override suspend fun closestName(text: String): String? =
        ClosestName.pick(text.take(MAX_TEXT_LENGTH), searches.names(MAX_NAMES))

    /** The songs of [place] are those of this source; null means every source. */
    private fun sourceOf(place: SearchPlace): SongSource? = when (place) {
        SearchPlace.PHONE -> SongSource.LOCAL
        SearchPlace.CLOUD, SearchPlace.DOWNLOADED -> SongSource.STORAGE
        SearchPlace.ALL -> null
    }

    /**
     * The downloaded songs among the cloud songs that match, in the order of the search. The
     * download state is not in the database, so the matches are read first without their names,
     * and only the rows that are kept are read whole.
     */
    private suspend fun downloadedSongs(query: String, asked: String, limit: Int, inside: Boolean): List<Song> {
        val done = downloads.get().states().first().filterValues { it.state == DownloadState.DONE }.keys
        if (done.isEmpty()) return emptyList()
        val starts = searches.searchSongHits(
            query,
            inColumn("title", asked),
            startOf(asked),
            MAX_HITS,
            SongSource.STORAGE,
        )
        val middle = InsideWords.of(asked).takeIf { inside }?.let {
            searches.songHitsInside(it.a, it.b, it.c, MAX_HITS, SongSource.STORAGE)
        }
        val kept = (starts + middle.orEmpty())
            .distinctBy { it.id }
            .filter { it.sourceId in done }
            .take(limit)
        val rows = library.songsBySourceIds(SongSource.STORAGE, kept.map { it.sourceId }).associateBy { it.song.id }
        return kept.mapNotNull { hit -> rows[hit.id]?.toSong() }
    }

    /** The start of a name is compared without the signs the person typed between the words. */
    private fun startOf(asked: String): String = sortKey(FtsQuery.words(asked).joinToString(" "))

    private fun inColumn(column: String, text: String): String = checkNotNull(FtsQuery.prefixIn(column, text))

    /** The words of a search that may stand in the middle of a word; an empty one asks nothing. */
    private class InsideWords(val a: String, val b: String, val c: String) {
        companion object {
            /** A shorter word is inside almost every name, so it has to start a word. */
            private const val MIN_LENGTH = 3

            /** As many as the queries take. A longer text is a phrase, and is found as typed. */
            private const val MAX_COUNT = 3

            /** The words of [text], or null when they cannot be looked for inside words. */
            fun of(text: String): InsideWords? {
                val words = FtsQuery.words(text).map { it.lowercase(Locale.ROOT) }
                if (words.size > MAX_COUNT || words.any { it.count(Char::isLetterOrDigit) < MIN_LENGTH }) return null
                val (a, b, c) = words + List(MAX_COUNT - words.size) { "" }
                return InsideWords(a, b, c)
            }
        }
    }

    private companion object {
        const val MAX_TEXT_LENGTH = 256

        /** The most cloud matches looked at for downloaded songs: as many files as one source can give. */
        const val MAX_HITS = 20_000

        /** The most names read for [closestName]: titles, artists and albums of a large library. */
        const val MAX_NAMES = 50_000
    }
}
