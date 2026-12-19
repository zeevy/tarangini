/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.player.nowplaying

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.siliconcircuits.tarangini.core.domain.download.DownloadState
import com.siliconcircuits.tarangini.core.domain.download.SongDownloads
import com.siliconcircuits.tarangini.core.domain.library.SongLookup
import com.siliconcircuits.tarangini.core.domain.model.Page
import com.siliconcircuits.tarangini.core.domain.model.QueueSource
import com.siliconcircuits.tarangini.core.domain.model.QueueSourceKind
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.domain.model.SongPlays
import com.siliconcircuits.tarangini.core.domain.playback.PlaybackController
import com.siliconcircuits.tarangini.core.domain.repository.GenreRepository
import com.siliconcircuits.tarangini.core.domain.repository.LibraryRepository
import com.siliconcircuits.tarangini.core.domain.repository.PlayHistory
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest

/** Where the file of a song is. */
internal enum class SongPlace { PHONE, CLOUD, DOWNLOADED }

/**
 * What the full player shows under the player: the song as the library knows it, where its file is,
 * and other songs of its artist.
 *
 * @property more at most [MORE_SONGS] other songs of the artist, A to Z, none of this album
 * @property albumMore at most [MORE_SONGS] other songs of the album in track order, from the one after this song round
 * @property genres the display names of the genres of the song, none when it has no genre tag
 * @property trackTotal how many songs the album of the song has, or null when that is not known
 * @property plays how often the song was heard, or null when that could not be read
 */
internal data class SongDetails(
    val song: Song,
    val place: SongPlace,
    val more: List<Song>,
    val genres: List<String> = emptyList(),
    val trackTotal: Int? = null,
    val albumMore: List<Song> = emptyList(),
    val plays: SongPlays? = null,
)

/**
 * The more from the artist and the song details of the song that plays. It is its own view model
 * because [NowPlayingViewModel] has no room for more parameters. A failed read gives no details, and
 * the cards stay out.
 */
@HiltViewModel
internal class SongDetailsViewModel @Inject constructor(
    private val playback: PlaybackController,
    private val songs: SongLookup,
    private val library: LibraryRepository,
    private val genres: GenreRepository,
    private val downloads: SongDownloads,
    private val history: PlayHistory,
) : ViewModel() {
    /**
     * The details, or null while they are read and for an item that is no song of the library. A new
     * song takes the details of the old one away at once, so they never stand under the next title.
     */
    // transformLatest is marked experimental. It is what drops the reading of a song that was skipped.
    @OptIn(ExperimentalCoroutinesApi::class)
    val details: StateFlow<SongDetails?> = playback.state
        .map { it.currentItem?.id }
        .distinctUntilChanged()
        .transformLatest { address ->
            emit(null)
            val found = address?.let { read(it) }
            if (found != null) {
                val places = downloads.states()
                    .catch { emit(emptyMap()) }
                    .map { all -> placeOf(found.song, all[found.song.mediaUri]?.state) }
                // Read again after each counted play and after "Clear history".
                val plays = history.changes()
                    .map { attempt { history.playsOf(found.song.id) } }
                    .catch { emit(null) }
                emitAll(places.combine(plays) { place, read -> found.copy(place = place, plays = read) })
            }
        }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), null)

    private suspend fun read(address: String): SongDetails? {
        val song = attempt { songs.byMediaUri(listOf(address))[address] } ?: return null
        val own = if (song.artistId > 0) attempt { library.albumsOfArtist(song.artistId) }.orEmpty() else emptyList()
        // One more row than shown, so leaving out the song that plays still leaves a full row.
        // The album row starts at the song after this one and goes round, so on a long album it
        // shows what comes next, not the first tracks.
        val album = if (song.albumId > 0) {
            attempt { library.songsOfAlbum(song.albumId, Page(limit = Page.MAX_LIMIT)) }.orEmpty()
        } else {
            emptyList()
        }
        val at = album.indexOfFirst { it.id == song.id }
        val albumMore = (album.drop(at + 1) + album.take(at.coerceAtLeast(0)))
            .filter { it.id != song.id }
            .take(MORE_SONGS)
        // Songs of this album are in the album row already; the artist row shows the others.
        val inAlbum = album.mapTo(HashSet()) { it.id } + song.id
        val more = if (song.artistId > 0) {
            val limit = minOf(MORE_SONGS + inAlbum.size, Page.MAX_LIMIT)
            attempt { library.songsOfArtist(song.artistId, Page(limit = limit)) }.orEmpty()
                .filter { it.id !in inAlbum }
                .take(MORE_SONGS)
        } else {
            emptyList()
        }
        val total = own.firstOrNull { it.id == song.albumId }?.songCount?.takeIf { it > 0 }
        return SongDetails(song, placeOf(song, null), more, genreNamesOf(song), total, albumMore)
    }

    /** The names of the genres of [song]: the keys of the song are looked up in the genre list. */
    private suspend fun genreNamesOf(song: Song): List<String> {
        val keys = attempt { genres.genreKeysOf(listOf(song.id))[song.id] }.orEmpty()
        if (keys.isEmpty()) return emptyList()
        val names = mutableMapOf<String, String>()
        var page = Page(limit = Page.MAX_LIMIT)
        while (names.size < keys.size && page.offset < MAX_GENRE_ROWS) {
            val read = attempt { genres.genres(page) }.orEmpty()
            read.filter { it.key in keys }.forEach { names[it.key] = it.name }
            if (read.size < page.limit) break
            page = page.next()
        }
        return keys.mapNotNull { names[it] }.filter { it.isNotBlank() }
    }

    private fun placeOf(song: Song, download: DownloadState?): SongPlace = when {
        download == DownloadState.DONE -> SongPlace.DOWNLOADED
        StorageAddress.parse(song.mediaUri) != null -> SongPlace.CLOUD
        else -> SongPlace.PHONE
    }

    /**
     * Plays a "More from" row from the song at [index]: the album row with the album as the source of
     * the queue when [fromAlbum], else the artist row with the artist.
     */
    fun playMore(details: SongDetails, index: Int, fromAlbum: Boolean = false) {
        val (row, source) = if (fromAlbum) {
            details.albumMore to QueueSource.of(QueueSourceKind.ALBUM, details.song.album)
        } else {
            details.more to QueueSource.of(QueueSourceKind.ARTIST, details.song.artist)
        }
        playback.play(row.map { it.mediaUri }, index, source)
    }

    private suspend fun <T> attempt(block: suspend () -> T): T? = runCatching { block() }
        .onFailure { if (it is CancellationException) throw it }
        .getOrNull()

    internal companion object {
        /** How many songs "More from" shows. */
        const val MORE_SONGS = 20
        const val STOP_AFTER_MS = 5_000L
        const val MAX_GENRE_ROWS = 5_000
    }
}
