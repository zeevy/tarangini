/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.siliconcircuits.tarangini.core.domain.model.ArtistPhoto
import com.siliconcircuits.tarangini.core.domain.model.Genre
import com.siliconcircuits.tarangini.core.domain.model.LetterCount
import com.siliconcircuits.tarangini.core.domain.model.Playlist
import com.siliconcircuits.tarangini.core.domain.model.PlaylistSong
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.domain.model.toLetterIndex
import com.siliconcircuits.tarangini.core.testing.library.testAlbum
import com.siliconcircuits.tarangini.core.testing.library.testArtist
import com.siliconcircuits.tarangini.core.testing.library.testFolder
import com.siliconcircuits.tarangini.core.testing.library.testSong
import com.siliconcircuits.tarangini.core.testing.savedPicture
import com.siliconcircuits.tarangini.core.ui.component.SongRowActions
import com.siliconcircuits.tarangini.core.ui.extension.LocalArtistPhotos
import com.siliconcircuits.tarangini.core.ui.extension.LocalCloudSetup
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import com.siliconcircuits.tarangini.feature.library.album.AlbumContent
import com.siliconcircuits.tarangini.feature.library.artist.ArtistContent
import com.siliconcircuits.tarangini.feature.library.folder.FolderContent
import com.siliconcircuits.tarangini.feature.library.genre.GenresContent
import com.siliconcircuits.tarangini.feature.library.history.HistoryContent
import com.siliconcircuits.tarangini.feature.library.list.ListPlay
import com.siliconcircuits.tarangini.feature.library.list.PagedItems
import com.siliconcircuits.tarangini.feature.library.playlist.PlaylistActions
import com.siliconcircuits.tarangini.feature.library.playlist.PlaylistContent
import com.siliconcircuits.tarangini.feature.library.playlist.PlaylistsContent
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Every screen of the Library tab at the narrowest width. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w320dp-h640dp-xhdpi")
class LibraryScreenshotTest {
    private val songActions = SongRowActions({}, {}, {})

    // In the order of the name, as the list is read: A, B, Y and a Telugu letter.
    private val songs = PagedItems(
        items = listOf(
            testSong(
                2,
                "A very long title of a song that does not fit on one line",
                artist = "An artist with a long name",
            ),
            testSong(1, "Bhairavi", artist = "Ravi Shankar"),
            testSong(3, "Yaman", artist = "", durationMs = 3_723_000),
            testSong(4, "ఎందరో మహానుభావులు", artist = "త్యాగరాజు", durationMs = 0),
        ),
        isLoading = false,
    )
    private val songLetters = listOf(
        LetterCount("a", 1),
        LetterCount("b", 1),
        LetterCount("y", 1),
        LetterCount("ఎ", 1),
    ).toLetterIndex()
    private val albums = listOf(
        testAlbum(1, "Morning Ragas", artist = "Ravi Shankar", songCount = 8),
        testAlbum(2, "", artist = "", songCount = 1),
    )
    private val lists = LibraryState(
        songs = songs,
        letters = ListLetters(songs = songLetters),
        albums = PagedItems(albums, isLoading = false),
        artists = PagedItems(
            listOf(
                testArtist(1, "Ravi Shankar"),
                testArtist(2, "", songCount = 1),
                testArtist(3, "Hariprasad Chaurasia"),
                testArtist(4, "S. P. Balasubrahmanyam and the Madras Film Orchestra", songCount = 120),
            ),
            false,
        ),
        folders = listOf(testFolder(1, "Download"), testFolder(2, "Music")),
    )

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun songs() = shot("library_songs") { LibraryContent(lists, songActions, LibraryActions()) }

    @Test
    fun albums() = shot("library_albums") {
        LibraryContent(lists, songActions, LibraryActions(), firstTab = LibraryTab.ALBUMS)
    }

    @Test
    fun artists() = shot("library_artists") {
        LibraryContent(lists, songActions, LibraryActions(), firstTab = LibraryTab.ARTISTS)
    }

    @Test
    fun `artists with the largest font`() {
        RuntimeEnvironment.setFontScale(2f)
        shot("library_artists_largest_font") {
            LibraryContent(lists, songActions, LibraryActions(), firstTab = LibraryTab.ARTISTS)
        }
    }

    @Test
    @Config(qualifiers = "w390dp-h844dp-night-xhdpi")
    fun `artists in the dark look`() = shot("library_artists_dark") {
        LibraryContent(lists, songActions, LibraryActions(), firstTab = LibraryTab.ARTISTS)
    }

    @Test
    @Config(qualifiers = "w640dp-h320dp-xhdpi")
    fun `artists on a wide screen`() = shot("library_artists_wide") {
        LibraryContent(lists, songActions, LibraryActions(), firstTab = LibraryTab.ARTISTS)
    }

    @Test
    fun folders() = shot("library_folders") {
        LibraryContent(lists, songActions, LibraryActions(), firstTab = LibraryTab.FOLDERS)
    }

    @Test
    fun `an empty library`() = shot("library_empty") {
        val empty = LibraryState(songs = PagedItems(emptyList<Song>(), isLoading = false), folders = emptyList())
        LibraryContent(empty, songActions, LibraryActions())
    }

    @Test
    fun `an empty library with a cloud storage to connect`() = shot("library_empty_cloud") {
        val empty = LibraryState(songs = PagedItems(emptyList<Song>(), isLoading = false), folders = emptyList())
        CompositionLocalProvider(LocalCloudSetup provides listOf(FakeCloudSetup)) {
            LibraryContent(empty, songActions, LibraryActions())
        }
    }

    @Test
    fun `the library while offline`() = shot("library_offline") {
        LibraryContent(lists, songActions, LibraryActions(), offline = true)
    }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun album() = shot("library_album") {
        AlbumContent("Morning Ragas", "Ravi Shankar", songs, songActions, onMoreSongs = {}, onRetry = {}, onBack = {})
    }

    @Test
    fun artist() = shot("library_artist") {
        ArtistContent("Ravi Shankar", albums, songs, songActions, onMoreSongs = {
        }, onRetry = {}, onOpenAlbum = {}, onBack = {})
    }

    @Test
    fun `an artist with a photo and its credits`() = shot("library_artist_photo") {
        val photo = ArtistPhoto("file:///photos/ravi.jpg", "A. Person", "CC BY-SA 4.0")
        CompositionLocalProvider(LocalArtistPhotos provides mapOf("Ravi Shankar" to photo)) {
            ArtistContent("Ravi Shankar", albums, songs, songActions, onMoreSongs = {
            }, onRetry = {}, onOpenAlbum = {}, onBack = {})
        }
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp-land-xhdpi")
    fun `an artist with a photo in landscape with the largest font`() {
        RuntimeEnvironment.setFontScale(2f)
        val photo = ArtistPhoto("file:///photos/ravi.jpg", "A. Person", "CC BY-SA 4.0")
        shot("library_artist_photo_landscape") {
            CompositionLocalProvider(LocalArtistPhotos provides mapOf("Ravi Shankar" to photo)) {
                ArtistContent("Ravi Shankar", albums, songs, songActions, onMoreSongs = {
                }, onRetry = {}, onOpenAlbum = {}, onBack = {})
            }
        }
    }

    @Test
    fun folder() = shot("library_folder") {
        FolderContent(
            name = "Music",
            folders = listOf(testFolder(3, "Ragas", parentId = 2)),
            songs = songs,
            songActions = songActions,
            onMoreSongs = {},
            onRetry = {},
            onOpenFolder = {},
            onBack = {},
        )
    }

    @Test
    fun `a top folder with only folders still has the play bar`() = shot("library_folder_only_folders") {
        FolderContent(
            name = "Music",
            folders = listOf(testFolder(3, "Ragas", parentId = 2), testFolder(4, "Telugu", parentId = 2)),
            songs = PagedItems(emptyList(), false),
            songActions = songActions,
            onMoreSongs = {},
            onRetry = {},
            onOpenFolder = {},
            onBack = {},
        )
    }

    @Test
    fun `a folder with nothing left`() = shot("library_folder_empty") {
        FolderContent("Old", emptyList(), PagedItems(isLoading = false), songActions, {}, {}, {}, {})
    }

    @Test
    fun genres() = shot("library_genres") {
        LibraryContent(
            lists,
            songActions,
            LibraryActions(),
            firstTab = LibraryTab.GENRES,
            genres = {
                GenresContent(
                    PagedItems(listOf(Genre(1, "Carnatic", 240), Genre(2, "Film", 1), Genre(3, "", 12)), false),
                    onOpenGenre = {},
                )
            },
        )
    }

    @Test
    fun playlists() = shot("library_playlists") {
        LibraryContent(lists, songActions, LibraryActions(), firstTab = LibraryTab.PLAYLISTS, playlists = {
            PlaylistsContent(
                listOf(
                    Playlist(1, "Drive", 12),
                    Playlist(2, "A playlist with a name that does not fit on one line", 1),
                ),
                onOpenPlaylist = {},
                onCreate = {},
            )
        })
    }

    @Test
    fun playlist() = shot("library_playlist") {
        val places = PagedItems(songs.items.mapIndexed { index, song -> PlaylistSong(index + 1L, song) }, false)
        // The first song is a favourite, so its row shows the heart.
        val liked = MutableStateFlow(setOf(songs.items[0].id))
        PlaylistContent(
            "Drive",
            places,
            PlaylistActions(),
            onBack = {},
            songActions = SongRowActions(onPlay = {}, onPlayNext = {}, onAddToQueue = {}, favourites = liked),
        )
    }

    @Test
    fun `the recent list with its play bar`() = shot("library_recent") {
        LibraryContent(lists, songActions, LibraryActions(), firstTab = LibraryTab.RECENT, history = { list, modifier ->
            HistoryContent(list, songs, songActions, ListPlay(), modifier)
        })
    }

    @Test
    @Config(qualifiers = "+night")
    fun `the most played list in the dark look`() = shot("library_most_played_dark") {
        LibraryContent(lists, songActions, LibraryActions(), firstTab = LibraryTab.MOST_PLAYED, history = {
                list,
                modifier,
            ->
            HistoryContent(list, songs, songActions, ListPlay(), modifier)
        })
    }

    @Test
    fun `the never played list`() = shot("library_never_played") {
        LibraryContent(lists, songActions, LibraryActions(), firstTab = LibraryTab.NEVER_PLAYED, history = {
                list,
                modifier,
            ->
            HistoryContent(list, songs, songActions, ListPlay(), modifier)
        })
    }

    @Test
    fun `an empty never played list`() = shot("library_never_played_empty") {
        LibraryContent(lists, songActions, LibraryActions(), firstTab = LibraryTab.NEVER_PLAYED, history = {
                list,
                modifier,
            ->
            HistoryContent(list, PagedItems(emptyList(), false), songActions, ListPlay(), modifier)
        })
    }

    @Test
    fun `an empty recent list`() = shot("library_recent_empty") {
        LibraryContent(lists, songActions, LibraryActions(), firstTab = LibraryTab.RECENT, history = { list, modifier ->
            HistoryContent(list, PagedItems(emptyList(), false), songActions, ListPlay(), modifier)
        })
    }

    @Test
    fun `a playlist with no songs`() = shot("library_playlist_empty") {
        PlaylistContent("Drive", PagedItems(isLoading = false), PlaylistActions(), onBack = {})
    }

    @Test
    fun `songs with the largest font`() {
        RuntimeEnvironment.setFontScale(2f)
        shot("library_songs_largest_font") { LibraryContent(lists, songActions, LibraryActions()) }
    }

    @Test
    @Config(qualifiers = "w390dp-h844dp-night-xhdpi")
    fun `songs in the dark look`() = shot("library_songs_dark") { LibraryContent(lists, songActions, LibraryActions()) }

    @Test
    @Config(qualifiers = "w640dp-h320dp-xhdpi")
    fun `songs on a wide screen`() = shot("library_songs_wide") { LibraryContent(lists, songActions, LibraryActions()) }

    @Test
    fun `a playlist with the largest font`() {
        RuntimeEnvironment.setFontScale(2f)
        val places = PagedItems(songs.items.mapIndexed { index, song -> PlaylistSong(index + 1L, song) }, false)
        shot("library_playlist_largest_font") { PlaylistContent("Drive", places, PlaylistActions(), onBack = {}) }
    }

    @Test
    fun `an album with the largest font`() {
        RuntimeEnvironment.setFontScale(2f)
        shot("library_album_largest_font") {
            AlbumContent("Morning Ragas", "Ravi Shankar", songs, songActions, onMoreSongs = {
            }, onRetry = {}, onBack = {})
        }
    }

    @Test
    @Config(qualifiers = "w1000dp-h800dp-land-mdpi")
    fun `the songs as a table on a tablet`() = shot("library_songs_tablet") {
        LibraryContent(lists, songActions, LibraryActions())
    }

    @Test
    @Config(qualifiers = "w1000dp-h800dp-land-night-mdpi")
    fun `the songs as a table on a tablet in the dark look`() = shot("library_songs_tablet_dark") {
        LibraryContent(lists, songActions, LibraryActions())
    }

    private fun shot(name: String, screen: @Composable () -> Unit) {
        val picture = savedPicture("$name")
        captureRoboImage(picture.path) {
            TaranginiTheme { screen() }
        }
    }
}
