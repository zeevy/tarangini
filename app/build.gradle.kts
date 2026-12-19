/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

plugins {
    id("tarangini.android.application")
    id("tarangini.android.compose")
    id("tarangini.android.hilt")
    // The baseline profile from :baselineprofile goes into the release app.
    id("androidx.baselineprofile")
}

// The one place of the version. A release is the tag v<this version>; the release workflow checks it.
val appVersion = "0.1.0"

android {
    defaultConfig {
        versionCode = TaranginiBuild.versionCodeOf(appVersion)
        versionName = appVersion
        // The end to end test of the main flows runs on a device or an emulator.
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
}

dependencies {
    implementation(project(":feature:library"))
    implementation(project(":feature:player"))
    implementation(project(":feature:search"))
    implementation(project(":feature:settings"))
    implementation(project(":feature:widget"))
    implementation(project(":core:domain"))
    implementation(project(":core:data"))
    implementation(project(":core:playback"))
    implementation(project(":core:ui"))
    // Songs from an S3 bucket of the person.
    implementation(project(":source:s3"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.work.runtime)
    // Compiles the code of the baseline profile ahead of time after an install from outside Play.
    implementation(libs.androidx.profileinstaller)
    baselineProfile(project(":baselineprofile"))

    // Finds memory leaks while a debug build is used. It is never part of a release build.
    debugImplementation(libs.leakcanary.android)

    testImplementation(project(":core:testing"))
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    // The Compose test library brings espresso 3.5, which fails on Android 17 (no InputManager.getInstance).
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.media3.session)
}
