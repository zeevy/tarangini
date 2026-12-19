/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library.navigation

import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.toRoute
import com.siliconcircuits.tarangini.core.domain.model.Album
import com.siliconcircuits.tarangini.core.domain.model.Artist
import com.siliconcircuits.tarangini.core.domain.model.Folder
import com.siliconcircuits.tarangini.core.domain.model.Playlist
import com.siliconcircuits.tarangini.feature.library.LibraryScreen
import com.siliconcircuits.tarangini.feature.library.album.AlbumScreen
import com.siliconcircuits.tarangini.feature.library.artist.ArtistScreen
import com.siliconcircuits.tarangini.feature.library.favourites.FavouritesScreen
import com.siliconcircuits.tarangini.feature.library.folder.FolderScreen
import com.siliconcircuits.tarangini.feature.library.genre.GenreScreen
import com.siliconcircuits.tarangini.feature.library.playlist.PlaylistEditScreen
import com.siliconcircuits.tarangini.feature.library.playlist.PlaylistScreen

/**
 * The screens of the Library tab. The detail screens are inside the group
 * of [LibraryRoute], so the tab stays marked while one of them is open and
 * comes back to it when the person returns to the tab.
 *
 * @param onSearch opens the search screen, which is not part of this tab
 * @param onSettings opens Settings, which is not part of this tab either
 */
fun NavGraphBuilder.libraryGraph(navController: NavController, onSearch: () -> Unit, onSettings: () -> Unit = {}) {
    navigation<LibraryRoute>(startDestination = LibraryListsRoute) {
        composable<LibraryListsRoute> { entry ->
            LibraryScreen(
                onOpenAlbum = { navController.open(entry, it.route()) },
                onOpenArtist = { navController.open(entry, it.route()) },
                onOpenGenre = { navController.open(entry, GenreRoute(it.id, it.name.take(MAX_TITLE))) },
                onOpenFolder = { navController.open(entry, it.route()) },
                onOpenPlaylist = { navController.open(entry, PlaylistRoute(it.id, it.name.take(MAX_TITLE))) },
                onSearch = { if (entry.isShown()) onSearch() },
                onSettings = { if (entry.isShown()) onSettings() },
            )
        }
        composable<AlbumRoute> { entry ->
            AlbumScreen(
                onBack = { navController.back(entry) },
                onSearch = { if (entry.isShown()) onSearch() },
                onSettings = { if (entry.isShown()) onSettings() },
            )
        }
        composable<ArtistRoute> { entry ->
            ArtistScreen(
                onBack = { navController.back(entry) },
                onOpenAlbum = { navController.open(entry, it.route()) },
            )
        }
        composable<PlaylistRoute> { entry ->
            PlaylistScreen(
                onBack = { navController.back(entry) },
                onEdit = { navController.open(entry, PlaylistEditRoute(entry.toRoute<PlaylistRoute>().playlistId)) },
            )
        }
        composable<PlaylistEditRoute> { entry -> PlaylistEditScreen(onClose = { navController.back(entry) }) }
        composable<GenreRoute> { entry -> GenreScreen(onBack = { navController.back(entry) }) }
        composable<FolderRoute> { entry ->
            FolderScreen(
                onBack = { navController.back(entry) },
                onOpenFolder = { navController.open(entry, it.route()) },
            )
        }
    }
}

/** Opens the screen of [album] from a screen of another feature, such as search. */
fun NavController.navigateToAlbum(album: Album) {
    navigate(album.route()) { launchSingleTop = true }
}

/** Opens the screen of [artist] from a screen of another feature, such as search. */
fun NavController.navigateToArtist(artist: Artist) {
    navigate(artist.route()) { launchSingleTop = true }
}

/**
 * The Favourites tab. [onSearch] opens the search screen and [onSettings] opens Settings.
 */
fun NavGraphBuilder.favouritesScreen(onSearch: () -> Unit = {}, onSettings: () -> Unit = {}) {
    composable<FavouritesRoute> { entry ->
        FavouritesScreen(
            onSearch = { if (entry.isShown()) onSearch() },
            onSettings = { if (entry.isShown()) onSettings() },
        )
    }
}

// A second tap that comes while the screen already changes is dropped. Without this, two fast
// taps on a row open the screen twice, and two fast taps on Back leave the tab.
private fun NavController.open(from: NavBackStackEntry, route: Any) {
    if (from.isShown()) navigate(route)
}

private fun NavController.back(from: NavBackStackEntry) {
    if (from.isShown()) popBackStack()
}

private fun NavBackStackEntry.isShown() = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)

// A text from a file tag can be very long. The top bar shows one line, and the saved state of the
// screens has a size limit, so the route carries only the start of it.
private fun Album.route() = AlbumRoute(id, title.take(MAX_TITLE), artist.take(MAX_TITLE))

private fun Artist.route() = ArtistRoute(id, name.take(MAX_TITLE))

private fun Folder.route() = FolderRoute(id, name.take(MAX_TITLE))

internal const val MAX_TITLE = 200
