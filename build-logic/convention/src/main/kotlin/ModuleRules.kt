/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

/**
 * Which module may depend on which. This is the table in section 3 of
 * docs/ARCHITECTURE.md. A module that is not in the table is refused, so a
 * new module cannot be added without changing the table.
 */
object ModuleRules {
    private const val APP = ":app"
    private const val DOMAIN = ":core:domain"
    private const val UI = ":core:ui"
    private const val TESTING = ":core:testing"
    private const val FEATURE_PREFIX = ":feature:"

    // A storage source module, such as :source:s3. It brings songs from one kind of storage.
    private const val SOURCE_PREFIX = ":source:"

    private const val WIDGET = ":feature:widget"

    private val features = listOf("library", "radio", "player", "search", "settings", "widget")
        .map { FEATURE_PREFIX + it }
        .toSet()

    private val featureMayUse = setOf(DOMAIN, UI)

    private val sources = setOf(":source:s3")

    // The player, the database and the HTTP client stay behind the interfaces of the domain.
    private val notInFeatures = listOf("androidx.media3", "androidx.room", "com.squareup.okhttp")

    private val coreMayUse: Map<String, Set<String>> = mapOf(
        DOMAIN to emptySet(),
        ":core:data" to setOf(DOMAIN),
        ":core:playback" to setOf(DOMAIN),
        UI to setOf(DOMAIN),
        TESTING to setOf(DOMAIN),
        // It installs the app and drives it from outside; it uses none of the app's code.
        ":baselineprofile" to setOf(APP),
    )

    /** True for the configurations of unit tests and device tests, such as `testImplementation`. */
    fun isTestConfiguration(name: String): Boolean = name.startsWith("test") || name.startsWith("androidTest")

    /**
     * Returns null when [from] may depend on [to] in the configuration named
     * [configuration], or one line that says what is wrong. Test configurations
     * may also use the shared fakes. Only the app may use a storage source
     * module, so each source plugs in through the hooks of the domain alone.
     */
    fun violation(from: String, to: String, configuration: String): String? = when {
        from == to -> null

        to == TESTING -> "$from uses $TESTING outside its tests".unless(isTestConfiguration(configuration))

        to.startsWith(SOURCE_PREFIX) -> "$from must not depend on $to".unless(from == APP && to in sources)

        from == APP -> null

        from in features || from in sources -> "$from must not depend on $to".unless(to in featureMayUse)

        else -> when (val allowed = coreMayUse[from]) {
            null -> "$from is not a module in docs/ARCHITECTURE.md"
            else -> "$from must not depend on $to".unless(to in allowed)
        }
    }

    /**
     * Returns null when [module] may use the library [group]:[name], or one line that says what is
     * wrong. Only features are checked. The widget talks to the playback session, so it may use that
     * one part of Media3.
     */
    fun libraryViolation(module: String, group: String, name: String): String? {
        val widgetSession = module == WIDGET && group == "androidx.media3" && name == "media3-session"
        val refused = module.startsWith(FEATURE_PREFIX) && !widgetSession && notInFeatures.any(group::startsWith)
        return "$module must not use $group:$name".takeIf { refused }
    }

    /** This problem line, or null when the dependency is [allowed]. */
    private fun String.unless(allowed: Boolean): String? = if (allowed) null else this
}
