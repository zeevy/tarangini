/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.browse

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaConstants
import com.siliconcircuits.tarangini.core.domain.model.Album
import com.siliconcircuits.tarangini.core.domain.model.Artist
import com.siliconcircuits.tarangini.core.domain.model.Folder
import com.siliconcircuits.tarangini.core.domain.model.Genre
import com.siliconcircuits.tarangini.core.domain.model.Playlist
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.playback.R
import com.siliconcircuits.tarangini.core.playback.artwork.ArtworkAddress
import com.siliconcircuits.tarangini.core.playback.mapper.toMediaItem

/**
 * The texts of the nodes that are not in the library, in the language of the phone.
 *
 * @property libraryIcon the white icon of the Library tab, as an address the car can read
 * @property favouritesIcon the white icon of the Favourites tab, as an address the car can read
 * @property recentIcon the white icon of the Recent tab, as an address the car can read
 * @property mostPlayedIcon the white icon of the Most played tab, as an address the car can read
 * @property playAllIcon the white icon of "Play all" in a folder, as an address the car can read
 * @property shuffleAllIcon the white icon of "Shuffle all" in a folder, as an address the car can read
 */
internal data class BrowseLabels(
    val library: String,
    val songs: String,
    val albums: String,
    val artists: String,
    val folders: String,
    val unknownAlbum: String,
    val unknownArtist: String,
    val libraryIcon: Uri?,
    val favourites: String,
    val favouritesIcon: Uri?,
    val recent: String,
    val recentIcon: Uri?,
    val playlists: String,
    val mostPlayed: String,
    val mostPlayedIcon: Uri?,
    val genres: String = "",
    val unknownGenre: String = "",
    val playAll: String = "",
    val playAllIcon: Uri? = null,
    val shuffleAll: String = "",
    val shuffleAllIcon: Uri? = null,
)

/** The labels from the string resources of the app. */
internal fun browseLabels(context: Context) = BrowseLabels(
    library = context.getString(R.string.car_library),
    songs = context.getString(R.string.car_songs),
    albums = context.getString(R.string.car_albums),
    artists = context.getString(R.string.car_artists),
    folders = context.getString(R.string.car_folders),
    unknownAlbum = context.getString(R.string.car_unknown_album),
    unknownArtist = context.getString(R.string.car_unknown_artist),
    genres = context.getString(R.string.car_genres),
    unknownGenre = context.getString(R.string.car_unknown_genre),
    libraryIcon = context.iconAddress(R.drawable.ic_car_library),
    favourites = context.getString(R.string.car_favourites),
    favouritesIcon = context.iconAddress(R.drawable.ic_car_favourites),
    recent = context.getString(R.string.car_recent),
    recentIcon = context.iconAddress(R.drawable.ic_car_recent),
    playlists = context.getString(R.string.car_playlists),
    mostPlayed = context.getString(R.string.car_most_played),
    mostPlayedIcon = context.iconAddress(R.drawable.ic_car_most_played),
    playAll = context.getString(R.string.car_play_all),
    playAllIcon = context.iconAddress(R.drawable.ic_car_play_all),
    shuffleAll = context.getString(R.string.car_shuffle_all),
    shuffleAllIcon = context.iconAddress(R.drawable.ic_car_shuffle_all),
)

/** The address of a drawable of this app. The car loads the icon of a tab from it. */
private fun Context.iconAddress(drawable: Int): Uri = Uri.Builder()
    .scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
    .authority(packageName)
    .appendPath(resources.getResourceTypeName(drawable))
    .appendPath(resources.getResourceEntryName(drawable))
    .build()

/**
 * Makes the items the car shows: the fixed nodes with their labels, and
 * one item for each row of the library. Each item either opens a list
 * (browsable) or plays (playable), never both.
 *
 * @param downloaded the media addresses of the cloud songs that are on the phone, so the car can
 *   mark them as playable with no network
 */
internal class BrowseItems(val labels: BrowseLabels, private val downloaded: () -> Set<String> = { emptySet() }) {
    /** The tabs at the top, the most useful first. A car that shows fewer tabs gets the first ones. */
    fun tabs(): List<MediaItem> = listOf(
        node(MediaId.Library, labels.library, MediaMetadata.MEDIA_TYPE_FOLDER_MIXED, icon = labels.libraryIcon),
        node(
            MediaId.Favourites,
            labels.favourites,
            MediaMetadata.MEDIA_TYPE_FOLDER_MIXED,
            icon = labels.favouritesIcon,
        ),
        node(MediaId.Recent, labels.recent, MediaMetadata.MEDIA_TYPE_FOLDER_MIXED, icon = labels.recentIcon),
        node(
            MediaId.MostPlayed,
            labels.mostPlayed,
            MediaMetadata.MEDIA_TYPE_FOLDER_MIXED,
            icon = labels.mostPlayedIcon,
        ),
    )

    /** The lists under the Library tab. */
    fun sections(): List<MediaItem> = listOf(
        node(MediaId.Section(LibraryList.SONGS), labels.songs, MediaMetadata.MEDIA_TYPE_FOLDER_MIXED),
        node(MediaId.Section(LibraryList.ALBUMS), labels.albums, MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS),
        node(MediaId.Section(LibraryList.ARTISTS), labels.artists, MediaMetadata.MEDIA_TYPE_FOLDER_ARTISTS),
        node(MediaId.Genres, labels.genres, MediaMetadata.MEDIA_TYPE_FOLDER_GENRES),
        node(MediaId.Folders, labels.folders, MediaMetadata.MEDIA_TYPE_FOLDER_MIXED),
        node(MediaId.Playlists, labels.playlists, MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS),
    )

    /** A node that opens a list and is not a row of the library, such as a letter. */
    fun list(id: MediaId, title: String? = null): MediaItem = node(id, title, MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)

    /** An album. It opens its songs. */
    fun album(album: Album): MediaItem = node(
        MediaId.Album(album.id),
        album.title.ifEmpty { labels.unknownAlbum },
        MediaMetadata.MEDIA_TYPE_ALBUM,
        subtitle = album.artist.ifEmpty { null },
        icon = ArtworkAddress.ofAlbum(album.id),
    ).asGridTile()

    /** A genre. It opens the songs of the genre. */
    fun genre(genre: Genre): MediaItem =
        node(MediaId.Genre(genre.id), genre.name.ifEmpty { labels.unknownGenre }, MediaMetadata.MEDIA_TYPE_GENRE)

    /** An artist. It opens the songs of the artist. */
    fun artist(artist: Artist): MediaItem =
        node(MediaId.Artist(artist.id), artist.name.ifEmpty { labels.unknownArtist }, MediaMetadata.MEDIA_TYPE_ARTIST)

    /** A folder. It opens the folders and the songs in it. */
    fun folder(folder: Folder): MediaItem =
        node(MediaId.Folder(folder.id), folder.name, MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)

    /** A playlist. It opens its songs. */
    fun playlist(playlist: Playlist): MediaItem =
        node(MediaId.Playlist(playlist.id), playlist.name, MediaMetadata.MEDIA_TYPE_PLAYLIST)

    /** The song as the player takes it, with the texts of this app for what the file does not name. */
    fun queueItem(song: Song): MediaItem = song.toMediaItem(labels.unknownArtist)

    /** The song with its texts and the id that names its list. It has no address: the car sends back only the id. */
    fun song(song: Song, list: MediaId): MediaItem {
        val item = MediaItem.Builder()
            .setMediaId(MediaId.SongIn(song.id, list).encode())
            .setMediaMetadata(queueItem(song).mediaMetadata)
            .build()
        return if (song.mediaUri in downloaded()) item.asDownloaded() else item
    }
}

/** "Play all" and "Shuffle all" of a folder, or nothing when there is no song to play. */
internal fun BrowseItems.playRows(folderId: Long, hasSongs: Boolean): List<MediaItem> =
    playRows(hasSongs) { shuffle -> MediaId.PlayFolder(folderId, shuffle) }

/** "Play all" and "Shuffle all" of an album or an artist, or nothing when there is no song to play. */
internal fun BrowseItems.playRows(list: MediaId, hasSongs: Boolean): List<MediaItem> =
    playRows(hasSongs) { shuffle -> MediaId.PlayAll(list, shuffle) }

private fun BrowseItems.playRows(hasSongs: Boolean, id: (shuffle: Boolean) -> MediaId): List<MediaItem> =
    if (hasSongs) {
        listOf(
            action(id(false), labels.playAll, labels.playAllIcon),
            action(id(true), labels.shuffleAll, labels.shuffleAllIcon),
        )
    } else {
        emptyList()
    }

/** Marks the song as on the phone. A car that knows the mark shows it; others ignore it. */
// The names of the extras are API of Media3 that may still change.
@OptIn(UnstableApi::class)
private fun MediaItem.asDownloaded(): MediaItem {
    val mark = Bundle(mediaMetadata.extras ?: Bundle.EMPTY).apply {
        putLong(MediaConstants.EXTRAS_KEY_DOWNLOAD_STATUS, MediaConstants.EXTRAS_VALUE_STATUS_DOWNLOADED)
    }
    return buildUpon().setMediaMetadata(mediaMetadata.buildUpon().setExtras(mark).build()).build()
}

/**
 * Asks the car to show this row as a tile with its cover. The hint is on each album and not on the
 * list, so the letters of a long list of albums stay a plain list. A car is free to ignore it.
 */
// The names of the content style hints are API of Media3 that may still change.
@OptIn(UnstableApi::class)
private fun MediaItem.asGridTile(): MediaItem {
    val hint = Bundle().apply {
        putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_SINGLE_ITEM, MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM)
    }
    return buildUpon().setMediaMetadata(mediaMetadata.buildUpon().setExtras(hint).build()).build()
}

/** A row that plays when tapped and opens nothing. It has no address: the car sends back only the id. */
private fun action(id: MediaId, title: String, icon: Uri?): MediaItem = MediaItem.Builder()
    .setMediaId(id.encode())
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(title)
            .setArtworkUri(icon)
            .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .build(),
    )
    .build()

/** A node that opens a list. */
private fun node(id: MediaId, title: String?, type: Int, subtitle: String? = null, icon: Uri? = null): MediaItem =
    MediaItem.Builder()
        .setMediaId(id.encode())
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(subtitle)
                .setArtworkUri(icon)
                .setMediaType(type)
                .setIsBrowsable(true)
                .setIsPlayable(false)
                .build(),
        )
        .build()
