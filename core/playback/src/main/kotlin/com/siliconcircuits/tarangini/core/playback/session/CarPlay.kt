/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.session

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession.MediaItemsWithStartPosition
import androidx.media3.session.SessionError
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.siliconcircuits.tarangini.core.domain.library.SongAddresses
import com.siliconcircuits.tarangini.core.domain.library.SongLookup
import com.siliconcircuits.tarangini.core.domain.model.Page
import com.siliconcircuits.tarangini.core.domain.model.SongList
import com.siliconcircuits.tarangini.core.domain.model.SongSort
import com.siliconcircuits.tarangini.core.playback.browse.BrowseTree
import com.siliconcircuits.tarangini.core.playback.browse.CarSearch
import com.siliconcircuits.tarangini.core.playback.browse.MediaId
import com.siliconcircuits.tarangini.core.playback.browse.PickedQueue
import com.siliconcircuits.tarangini.core.playback.browse.spokenRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * What the car reads and plays.
 *
 * @property tree the list the car shows
 * @property search finds what the car searches for
 * @property play turns a tap in the car list and a spoken request into a queue
 * @property problems what stops the car from showing the library
 */
internal class CarLibrary(val tree: BrowseTree, val search: CarSearch, val play: CarPlay, val problems: CarProblems)

/**
 * The two states in which the car has nothing to list, each with the text the car shows for it.
 *
 * @property noAccess the error while the audio permission is not given on the phone, or null when it is
 * @property noSongs the note while the library has no song, or null when it has one
 */
internal class CarProblems(val noAccess: () -> SessionError?, val noSongs: suspend () -> SessionError?)

/** Why a request of the car could not start anything. The car shows a short text for it. */
internal enum class NothingToPlay { NOTHING_FOUND, NO_SONGS }

/**
 * Turns the requests the car sends without an address into a queue: a tap
 * on a song of the list, a tap on "Play all" or "Shuffle all" of a folder,
 * and a spoken "play ...". Everything that is
 * played comes from the library of this app; the request only says what to
 * look for.
 *
 * @param scope runs the reads, on the main thread
 * @param resumption what was playing last, for a spoken "play some music"
 */
// The item list with a start place is API of Media3 that may still change.
@OptIn(UnstableApi::class)
internal class CarPlay(
    private val scope: CoroutineScope,
    private val tree: BrowseTree,
    private val search: CarSearch,
    private val addresses: SongAddresses,
    private val songs: SongLookup,
    private val resumption: suspend () -> MediaItemsWithStartPosition?,
) {
    /**
     * The queue for [item], or null when the item is no row of the car list that plays and no spoken request.
     *
     * @param spokenDone is called when a spoken request is answered: with null when there is a queue to
     *   start, and with the reason when there is nothing to play, so the driver is told and does not
     *   sit in silence
     */
    fun queueFor(
        item: MediaItem,
        spokenDone: (NothingToPlay?) -> Unit,
    ): ListenableFuture<MediaItemsWithStartPosition>? {
        val id = item.pickedId()
        // The extras come from another app. Extras that cannot be read make the item no spoken request.
        val spoken = runCatching { item.spokenRequest() }.getOrNull()
        return when {
            id is MediaId.SongIn -> answer({}) { tree.queue(id)?.toItems() }

            id is MediaId.PlayFolder -> answer({}) { folderQueue(id)?.toItems() }

            id is MediaId.PlayAll -> answer({}) { listQueue(id)?.toItems() }

            spoken == null -> null

            spoken.text.isBlank() -> answer({ found -> spokenDone(NothingToPlay.NO_SONGS.takeUnless { found }) }) {
                resumption()
                    ?: someMusic()
            }

            else -> answer({ found ->
                spokenDone(NothingToPlay.NOTHING_FOUND.takeUnless { found })
            }) { search.queue(spoken)?.toItems() }
        }
    }

    /**
     * The shuffle mode a tap on [item] asks for: true for "Shuffle all", false for "Play all", and null
     * for every other item, which leaves the mode as it is.
     */
    fun shuffleFor(item: MediaItem): Boolean? = when (val id = item.pickedId()) {
        is MediaId.PlayFolder -> id.shuffle
        is MediaId.PlayAll -> id.shuffle
        else -> null
    }

    /** The list is kept in its order also for "Shuffle all": the player makes the play order itself. */
    private suspend fun folderQueue(play: MediaId.PlayFolder): PickedQueue? {
        val found = tree.folderSongs(play.folderId).ifEmpty { return null }
        return PickedQueue(found, if (play.shuffle) found.indices.random() else 0)
    }

    /** The songs the car shows under an album or an artist, in that order, as for a folder. */
    private suspend fun listQueue(play: MediaId.PlayAll): PickedQueue? {
        val found = tree.songsOf(play.list).ifEmpty { return null }
        return PickedQueue(found, if (play.shuffle) found.indices.random() else 0)
    }

    /**
     * "Play some music" with nothing to go on with: songs from the whole library in a new order each
     * time, [Page.MAX_LIMIT] at most. Only the addresses of the whole library are read; whole songs
     * only for the ones picked.
     */
    private suspend fun someMusic(): MediaItemsWithStartPosition? {
        val picked = addresses.mediaUris(SongList.All(SongSort.TITLE)).shuffled().take(Page.MAX_LIMIT)
        val found = songs.byMediaUri(picked)
        return picked.mapNotNull(found::get).ifEmpty { null }?.let { PickedQueue(it, 0).toItems() }
    }

    /**
     * The caller always gets an answer, also when the read fails. [done] gets true when there is a
     * queue and false when there is not. It is not called when the service is going down.
     */
    private fun answer(
        done: (Boolean) -> Unit,
        read: suspend () -> MediaItemsWithStartPosition?,
    ): ListenableFuture<MediaItemsWithStartPosition> {
        val answer = SettableFuture.create<MediaItemsWithStartPosition>()
        // The read starts in this call, so an answer that needs no wait is there when the call returns.
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            val queue = runCatching { read() }.getOrNull()
            if (queue == null) {
                answer.setException(IllegalArgumentException("The library has nothing to play for this request"))
            } else {
                answer.set(queue)
            }
            if (isActive) done(queue != null)
        }
        return answer
    }

    private fun PickedQueue.toItems() =
        MediaItemsWithStartPosition(songs.map(tree.items::queueItem), index, C.TIME_UNSET)
}

/**
 * The id of the row a caller tapped in the list of the car, or null for any
 * other item. Such an item has only an id: an item that names an address
 * is checked as an address, whatever its id says.
 */
private fun MediaItem.pickedId(): MediaId? = if (localConfiguration == null && requestMetadata.mediaUri == null) {
    MediaId.parse(mediaId)
} else {
    null
}
