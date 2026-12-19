/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library.playlist

import androidx.lifecycle.SavedStateHandle
import com.siliconcircuits.tarangini.core.domain.model.Page
import com.siliconcircuits.tarangini.core.testing.MainDispatcherRule
import com.siliconcircuits.tarangini.core.testing.library.FakePlaylistRepository
import com.siliconcircuits.tarangini.core.testing.library.testSong
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PlaylistEditViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val songs = listOf(testSong(1, "One"), testSong(2, "Two"), testSong(3, "Three"))
    private val playlists = FakePlaylistRepository().apply { known = songs }
    private var id = 0L

    private suspend fun TestScope.filled(): PlaylistEditViewModel {
        id = requireNotNull(playlists.create("Drive"))
        songs.forEach { playlists.add(id, it.id) }
        return PlaylistEditViewModel(SavedStateHandle(mapOf("playlistId" to id)), playlists).also {
            advanceUntilIdle()
        }
    }

    private fun PlaylistEditViewModel.titles() = state.value.rows.map { it.song.title }

    private fun PlaylistEditViewModel.item(title: String) = state.value.rows.first { it.song.title == title }.itemId

    private suspend fun saved() = playlists.songs(id, Page(100)).map { it.song.title }

    @Test
    fun `every song of a long playlist is shown, with nothing changed`() = runTest(mainDispatcher.dispatcher) {
        val many = (1L..450L).map { testSong(it, "Song $it") }
        playlists.known = many
        val long = requireNotNull(playlists.create("Long"))
        many.forEach { playlists.add(long, it.id) }

        val viewModel = PlaylistEditViewModel(SavedStateHandle(mapOf("playlistId" to long)), playlists)
        advanceUntilIdle()

        assertEquals(many.map { it.title }, viewModel.titles())
        assertFalse(viewModel.state.value.isLoading)
        assertFalse(viewModel.state.value.isChanged)
    }

    @Test
    fun `a move changes the order on screen only until Save`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = filled()

        viewModel.move(2, 0)

        assertEquals(listOf("Three", "One", "Two"), viewModel.titles())
        assertTrue(viewModel.state.value.isChanged)
        assertEquals(listOf("One", "Two", "Three"), saved())

        viewModel.save()
        advanceUntilIdle()

        assertEquals(listOf("Three", "One", "Two"), saved())
        assertTrue(viewModel.state.value.isSaved)
    }

    @Test
    fun `a move that is taken back is no change`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = filled()

        viewModel.move(0, 1)
        viewModel.move(1, 0)

        assertFalse(viewModel.state.value.isChanged)
    }

    @Test
    fun `ticked songs leave the list with Remove and the playlist with Save`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = filled()
        val one = viewModel.item("One")
        val two = viewModel.item("Two")

        viewModel.tick(one)
        viewModel.tick(two)
        viewModel.tick(viewModel.item("Three"))
        viewModel.tick(viewModel.item("Three"))
        assertEquals(setOf(one, two), viewModel.state.value.ticked)

        viewModel.removeTicked()

        assertEquals(listOf("Three"), viewModel.titles())
        assertEquals(emptySet<Long>(), viewModel.state.value.ticked)
        assertTrue(viewModel.state.value.isChanged)
        assertEquals(listOf("One", "Two", "Three"), saved())

        viewModel.save()
        advanceUntilIdle()

        assertEquals(listOf("Three"), saved())
    }
}
