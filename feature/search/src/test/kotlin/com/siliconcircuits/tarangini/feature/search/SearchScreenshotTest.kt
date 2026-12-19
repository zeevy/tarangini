/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.search

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.siliconcircuits.tarangini.core.domain.download.DownloadState
import com.siliconcircuits.tarangini.core.domain.download.SongDownload
import com.siliconcircuits.tarangini.core.domain.model.SearchPlace
import com.siliconcircuits.tarangini.core.domain.model.SearchResults
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import com.siliconcircuits.tarangini.core.testing.library.testAlbum
import com.siliconcircuits.tarangini.core.testing.library.testArtist
import com.siliconcircuits.tarangini.core.testing.library.testSong
import com.siliconcircuits.tarangini.core.testing.savedPicture
import com.siliconcircuits.tarangini.core.ui.component.DownloadPick
import com.siliconcircuits.tarangini.core.ui.component.SongRowActions
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The search screen on a phone of 390 by 844 dp, as in the design; the largest font is tried at 320 dp. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-xhdpi")
class SearchScreenshotTest {
    private val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val registerActivity = RegisterComponentActivityRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(registerActivity).around(composeRule)

    private val nothingFound = SearchUiState("a text that finds nothing at all", SearchResults())

    private val results = SearchResults(
        songs = listOf(
            testSong(1, "Morning raga", artist = "Ravi Shankar"),
            testSong(2, "A very long title of a song that does not fit on one line", artist = ""),
        ),
        albums = listOf(testAlbum(1, "Morning Ragas", artist = "Ravi Shankar", songCount = 8)),
        artists = listOf(testArtist(1, "Morning Star", songCount = 1)),
    )

    private val cloudSongs = listOf(
        testSong(3, "Morning cloud", artist = "Ravi Shankar").copy(mediaUri = StorageAddress("s3", "3.mp3").uri),
        testSong(4, "Morning rain", artist = "Ravi Shankar").copy(mediaUri = StorageAddress("s3", "4.mp3").uri),
    )
    private val withCloud = results.copy(songs = results.songs.take(1) + cloudSongs)
    private val cloudActions = SongRowActions(
        onPlay = {},
        onPlayNext = {},
        onAddToQueue = {},
        downloads = DownloadPick(
            states = MutableStateFlow(
                mapOf(
                    cloudSongs[0].mediaUri to SongDownload(DownloadState.DONE, 100),
                    cloudSongs[1].mediaUri to SongDownload(DownloadState.RUNNING, 40),
                ),
            ),
            onDownload = {},
            onRemove = {},
        ),
    )

    private val recent =
        listOf("bhairavi", "Zakir Hussain", "\u0c24\u0c4d\u0c2f\u0c3e\u0c17\u0c30\u0c3e\u0c1c\u0c41", "thumri")
    private val overview = SearchUiState("mor", results, more = setOf(SearchKind.SONGS), recent = recent)

    @Test
    fun `before a search`() = capture("search_start", SearchUiState())

    @Test
    @Config(qualifiers = "+night")
    fun `before a search in the dark look`() = capture("search_start_dark", SearchUiState())

    @Test
    fun `before a search with recent searches`() = capture("search_recent", SearchUiState(recent = recent))

    @Test
    @Config(qualifiers = "+night")
    fun `before a search with recent searches in the dark look`() =
        capture("search_recent_dark", SearchUiState(recent = recent))

    @Test
    fun `results`() = capture("search_results", overview)

    @Test
    @Config(qualifiers = "+night")
    fun `results in the dark look`() = capture("search_results_dark", overview)

    @Test
    fun `one kind of result`() = capture(
        "search_results_albums",
        SearchUiState("mor", SearchResults(albums = results.albums), kind = SearchKind.ALBUMS),
    )

    @Test
    fun `no result`() = capture("search_none", nothingFound.copy(recent = recent))

    @Test
    @Config(qualifiers = "+night")
    fun `no result in the dark look`() = capture("search_none_dark", nothingFound.copy(recent = recent))

    @Test
    fun `no result and no recent searches`() = capture("search_none_alone", nothingFound)

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun `no result with the largest font`() {
        RuntimeEnvironment.setFontScale(2f)
        capture("search_none_largest_font", nothingFound.copy(recent = recent))
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun `results with the largest font`() {
        RuntimeEnvironment.setFontScale(2f)
        capture("search_results_largest_font", overview)
    }

    @Test
    @Config(qualifiers = "w640dp-h320dp-xhdpi")
    fun `results on a wide screen`() = capture("search_results_wide", overview)

    @Test
    fun `results with the place chips and downloads`() = captureCloud("search_places", SearchPlace.ALL)

    @Test
    @Config(qualifiers = "+night")
    fun `results with the place chips in the dark look`() = captureCloud("search_places_dark", SearchPlace.CLOUD)

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun `the place chips with the largest font`() {
        RuntimeEnvironment.setFontScale(2f)
        captureCloud("search_places_largest_font", SearchPlace.DOWNLOADED)
    }

    private fun captureCloud(name: String, place: SearchPlace) =
        capture(name, SearchUiState("mor", withCloud, place = place), cloud = true)

    private fun capture(name: String, state: SearchUiState, cloud: Boolean = false) {
        val picture = savedPicture(name)
        // The cursor of the empty field blinks. The clock is held, so the picture is of one fixed
        // moment and does not depend on how fast the test ran.
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            TaranginiTheme {
                SearchContent(
                    text = state.searched,
                    state = state,
                    songActions = if (cloud) cloudActions else SongRowActions({}, {}, {}),
                    actions = SearchActions(
                        onTextChange = {},
                        onOpenAlbum = {},
                        onOpenArtist = {},
                        onBack = {},
                        onPlaceChange = if (cloud) ({}) else null,
                    ),
                )
            }
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.onRoot().captureRoboImage(picture.path)
    }
}
