/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.test.core.app.ApplicationProvider
import coil3.ColorImage
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.annotation.ExperimentalCoilApi
import coil3.test.FakeImageLoaderEngine
import com.github.takahirom.roborazzi.captureRoboImage
import com.siliconcircuits.tarangini.core.domain.model.ArtistPhoto
import com.siliconcircuits.tarangini.core.testing.library.testArtist
import com.siliconcircuits.tarangini.core.testing.savedPicture
import com.siliconcircuits.tarangini.core.ui.extension.LocalArtistPhotos
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// The test library of Coil and the call that swaps the loader are marked as not final. They are used only here.
@OptIn(ExperimentalCoilApi::class, DelicateCoilApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h480dp-xhdpi")
class ArtistPhotoScreenshotTest {
    @Before
    fun useAFakeLoader() {
        // One address gives a plain picture at once. The other gives none, as a file that is not a picture.
        val engine = FakeImageLoaderEngine.Builder().intercept(PHOTO, ColorImage(Color(0xFF2E7D32).toArgb())).build()
        SingletonImageLoader.setUnsafe(
            ImageLoader.Builder(ApplicationProvider.getApplicationContext()).components { add(engine) }.build(),
        )
    }

    @After
    fun forgetTheLoader() = SingletonImageLoader.reset()

    @Test
    fun `cards and rows of artists with a photo, with a broken photo and with none`() {
        val photos = mapOf("Ravi Shankar" to ArtistPhoto(PHOTO), "Broken File" to ArtistPhoto("file:///no/such.jpg"))
        val artists = listOf("Ravi Shankar", "Broken File", "Hariprasad Chaurasia")
            .mapIndexed { index, name -> testArtist(index + 1L, name) }
        captureRoboImage(savedPicture("artist_photos").path) {
            TaranginiTheme {
                CompositionLocalProvider(LocalArtistPhotos provides photos) {
                    Surface {
                        Column(Modifier.padding(Spacing.medium)) {
                            artists.take(2).forEach { ArtistCard(it, onClick = {}) }
                            ArtistCard(artists[2], onClick = {})
                            ArtistRow(artists[0], onClick = {})
                            ArtistRow(artists[2], onClick = {})
                        }
                    }
                }
            }
        }
    }
}

private const val PHOTO = "file:///photos/ravi.jpg"
