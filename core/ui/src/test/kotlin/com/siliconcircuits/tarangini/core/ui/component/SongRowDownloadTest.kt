/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.siliconcircuits.tarangini.core.domain.download.DownloadState
import com.siliconcircuits.tarangini.core.domain.download.SongDownload
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import com.siliconcircuits.tarangini.core.testing.library.testSong
import com.siliconcircuits.tarangini.core.testing.savedPicture
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The download mark and the download entries of a song row. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class SongRowDownloadTest {
    private val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(RegisterComponentActivityRule()).around(composeRule)

    private fun cloud(id: Long, title: String) =
        testSong(id, title).copy(mediaUri = StorageAddress("s3", "$id.mp3").uri)

    private val done = cloud(1, "Downloaded song")
    private val running = cloud(2, "Downloading song")
    private val failed = cloud(3, "Failed song")
    private val plain = cloud(4, "Cloud song")
    private val phone = testSong(5, "Phone song")
    private val states = MutableStateFlow(
        mapOf(
            done.mediaUri to SongDownload(DownloadState.DONE, 100),
            running.mediaUri to SongDownload(DownloadState.RUNNING, 40),
            failed.mediaUri to SongDownload(DownloadState.FAILED, 10),
        ),
    )
    private val downloaded = mutableListOf<String>()
    private val removed = mutableListOf<String>()
    private val actions = SongRowActions(
        onPlay = {},
        onPlayNext = {},
        onAddToQueue = {},
        favourites = MutableStateFlow(setOf(1L)),
        downloads = DownloadPick(states, { downloaded += it.title }, { removed += it.title }),
    )

    @Composable
    private fun Rows(songs: List<Song> = listOf(done, running, failed, plain, phone)) {
        // The content colour of a screen frame, so the menu button looks as it does in the app.
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
            Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                songs.forEach { SongRow(it, actions) }
            }
        }
    }

    @Test
    fun `the marks in the light look`() = shot("song_rows_downloads", darkTheme = false)

    @Test
    fun `the marks in the dark look`() = shot("song_rows_downloads_dark", darkTheme = true)

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi", fontScale = 2f)
    fun `the marks at the largest font on a narrow phone`() =
        shot("song_rows_downloads_largest_font", darkTheme = false)

    @Test
    fun `each mark says what it means and is 16 dp at the normal font`() {
        composeRule.setContent { TaranginiTheme(darkTheme = false) { Rows() } }

        composeRule.onNodeWithContentDescription(
            "Downloaded",
            useUnmergedTree = true,
        ).assertWidthIsEqualTo(16.dp).assertHeightIsEqualTo(16.dp)
        composeRule.onNodeWithContentDescription(
            "Downloading, 40 percent",
            useUnmergedTree = true,
        ).assertWidthIsEqualTo(16.dp)
        composeRule.onNodeWithContentDescription("Download failed", useUnmergedTree = true).assertWidthIsEqualTo(16.dp)
        // A cloud song that was never downloaded has the grey cloud; a song of the phone has no mark.
        composeRule.onAllNodesWithContentDescription("In the cloud, not downloaded", useUnmergedTree = true)
            .assertCountEquals(1)
    }

    @Test
    fun `every mark stands after the title, on the line of the title`() {
        composeRule.setContent { TaranginiTheme(darkTheme = false) { Rows() } }

        val title = composeRule.onNodeWithText("Downloaded song", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val mark = composeRule.onNodeWithContentDescription("Downloaded", useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        assertTrue("the mark is after the title", mark.left >= title.right)
        assertTrue("the mark is on the title line", mark.top < title.bottom)
    }

    @Test
    fun `a mark does not move the menu button, so the buttons of all rows line up`() {
        composeRule.setContent { TaranginiTheme(darkTheme = false) { Rows() } }

        val ends = listOf(done, running, failed, plain, phone).map {
            composeRule.onNodeWithContentDescription("More options for ${it.title}").getUnclippedBoundsInRoot().right
        }
        assertEquals(1, ends.distinct().size)
    }

    @Test
    fun `the menu downloads a cloud song, removes a downloaded one and asks again for a failed one`() {
        composeRule.setContent { TaranginiTheme(darkTheme = false) { Rows() } }

        composeRule.onNodeWithContentDescription("More options for Cloud song").performClick()
        composeRule.onNodeWithText("Download for offline").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("More options for Downloaded song").performClick()
        composeRule.onNodeWithText("Remove download").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("More options for Failed song").performClick()
        composeRule.onNodeWithText("Download for offline").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("Cloud song", "Failed song"), downloaded)
        assertEquals(listOf("Downloaded song"), removed)
    }

    @Test
    fun `a song of the phone has no download entry`() {
        composeRule.setContent { TaranginiTheme(darkTheme = false) { Rows(listOf(phone)) } }

        composeRule.onNodeWithContentDescription("More options for Phone song").performClick()
        composeRule.onNodeWithText("Play next").assertExists()
        composeRule.onNodeWithText("Download for offline").assertDoesNotExist()
    }

    @Test
    fun `the rows with marks pass the accessibility checks in both looks`() {
        var dark by mutableStateOf(false)
        composeRule.setContent { TaranginiTheme(darkTheme = dark) { Rows() } }
        composeRule.checkAccessibility()

        dark = true
        composeRule.waitForIdle()
        composeRule.checkAccessibility()
    }

    private fun shot(name: String, darkTheme: Boolean) {
        composeRule.setContent { TaranginiTheme(darkTheme = darkTheme) { Rows() } }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(savedPicture(name).path)
    }
}
