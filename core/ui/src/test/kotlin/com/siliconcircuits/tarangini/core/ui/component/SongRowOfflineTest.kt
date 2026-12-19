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
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import com.siliconcircuits.tarangini.core.domain.download.DownloadState
import com.siliconcircuits.tarangini.core.domain.download.SongDownload
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import com.siliconcircuits.tarangini.core.testing.library.testSong
import com.siliconcircuits.tarangini.core.testing.savedPicture
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A cloud song that is not downloaded, while the phone is offline. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class SongRowOfflineTest {
    private val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(RegisterComponentActivityRule()).around(composeRule)

    private fun cloud(id: Long, title: String, artist: String) = testSong(id, title, artist = artist)
        .copy(mediaUri = StorageAddress("s3", "$id.mp3").uri, durationMs = 185_000)

    private val missing = cloud(1, "Cloud song", "Ravi Shankar")
    private val done = cloud(2, "Downloaded song", "Girija Devi")
    private val phone = testSong(3, "Phone song", artist = "Zakir Hussain")
    private val offline = MutableStateFlow(true)
    private val played = mutableListOf<String>()
    private val actions = SongRowActions(
        onPlay = { played += it.title },
        onPlayNext = {},
        onAddToQueue = {},
        downloads = DownloadPick(
            MutableStateFlow(mapOf(done.mediaUri to SongDownload(DownloadState.DONE, 100))),
            {},
            {},
        ),
        offline = offline,
    )

    @Composable
    private fun Rows() {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
            Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                listOf(missing, done, phone).forEach { SongRow(it, actions) }
            }
        }
    }

    private fun show() = composeRule.setContent { TaranginiTheme(darkTheme = false) { Rows() } }

    private fun assertText(text: String, count: Int) =
        composeRule.onAllNodesWithText(text, substring = true, useUnmergedTree = true).assertCountEquals(count)

    @Test
    fun `offline, only the cloud song that is not downloaded says so, before its artist`() {
        show()

        assertText("Not downloaded", 1)
        assertText("Ravi Shankar · Not downloaded", 1)
        assertText("Girija Devi", 1)
        assertText("Zakir Hussain", 1)
    }

    @Test
    fun `when the network is back the row is as before`() {
        show()

        offline.value = false
        composeRule.waitForIdle()

        assertText("Not downloaded", 0)
        assertText("Ravi Shankar", 1)
    }

    @Test
    fun `a tap on the row still plays it`() {
        show()

        composeRule.onNodeWithText("Cloud song").performClick()

        assertEquals(listOf("Cloud song"), played)
    }

    @Test
    fun `a row of an album says it with no artist`() {
        composeRule.setContent {
            TaranginiTheme(darkTheme = false) { Column { SongRow(missing, actions, ofAlbum = true, number = 1) } }
        }

        assertText("Not downloaded", 1)
        assertText("Ravi Shankar", 0)
    }

    @Test
    fun `the rows pass the accessibility checks in both looks`() {
        var dark by mutableStateOf(false)
        composeRule.setContent { TaranginiTheme(darkTheme = dark) { Rows() } }
        composeRule.checkAccessibility()

        dark = true
        composeRule.waitForIdle()
        composeRule.checkAccessibility()
    }

    @Test
    fun `offline rows in the light look`() = shot("song_rows_offline", darkTheme = false)

    @Test
    fun `offline rows in the dark look`() = shot("song_rows_offline_dark", darkTheme = true)

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun `offline rows at the largest font on a narrow phone`() {
        RuntimeEnvironment.setFontScale(2f)
        shot("song_rows_offline_largest_font", darkTheme = false)
    }

    private fun shot(name: String, darkTheme: Boolean) {
        composeRule.setContent { TaranginiTheme(darkTheme = darkTheme) { Rows() } }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(savedPicture(name).path)
    }
}
