/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

// Hilt for an Android module: the plugin, the library and the annotation processor.
plugins {
    id("com.google.devtools.ksp")
    id("com.google.dagger.hilt.android")
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

// Hilt reads the metadata of Kotlin classes with this library. The version Hilt brings
// can be older than the Kotlin compiler, and then the build fails.
configurations.configureEach {
    resolutionStrategy.force(libs.findLibrary("kotlin-metadata-jvm").get().get().toString())
}

dependencies {
    "implementation"(libs.findLibrary("hilt-android").get())
    "ksp"(libs.findLibrary("hilt-compiler").get())
}
