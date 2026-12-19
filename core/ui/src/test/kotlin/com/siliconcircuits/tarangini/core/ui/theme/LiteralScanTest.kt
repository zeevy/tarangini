/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.theme

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Keeps the named scales of the design in use. A rounded corner or a font size written as a number
 * (`RoundedCornerShape(12.dp)`, `fontSize = 15.sp`) must come from `Radii` or `AppText` instead.
 * The test scans the main sources of `app`, `core`, `feature` and `source`, outside the theme
 * folder of `core:ui`, and fails on a literal that the list `literal-allow.txt` does not name.
 *
 * The list holds one source file path per line (relative to the repository root), for a file that
 * still has literals and has not moved to the scales yet. A file with no literals left must leave
 * the list, so the list only gets shorter. Lines that start with `#` are comments.
 */
class LiteralScanTest {
    private val roots = listOf("app", "core", "feature", "source")
    private val patterns = listOf(
        Regex("""RoundedCornerShape\(\s*\d+(\.\d+)?\.dp\s*\)"""),
        Regex("""fontSize\s*=\s*\d+(\.\d+)?\.sp"""),
    )

    @Test
    fun `no new literal radius or font size outside the theme`() {
        val offenders = offendersByFile()
        val allowed = allowedFiles()
        val fresh = offenders.filterKeys { it !in allowed }
        assertTrue(
            "A literal radius or font size is written outside core:ui/theme. Use Radii or AppText instead:\n" +
                fresh.entries.joinToString("\n") { (file, lines) -> "  $file: ${lines.joinToString { "line $it" }}" },
            fresh.isEmpty(),
        )
    }

    @Test
    fun `the allow list names only files that still have a literal`() {
        val offenders = offendersByFile()
        val stale = allowedFiles().filter { it !in offenders }
        assertTrue(
            "These files have no literal radius or font size left. Remove them from literal-allow.txt:\n" +
                stale.joinToString("\n") { "  $it" },
            stale.isEmpty(),
        )
    }

    // The offending line numbers of each source file, by path relative to the repository root.
    private fun offendersByFile(): Map<String, List<Int>> {
        val root = repositoryRoot()
        val found = sortedMapOf<String, List<Int>>()
        roots.map { File(root, it) }.filter { it.isDirectory }.forEach { dir ->
            dir.walkTopDown()
                .onEnter { it.name != "build" && it.name != ".gradle" }
                .filter { it.isFile && it.extension == "kt" && isMainSource(it, root) }
                .forEach { file ->
                    val lines = file.readLines().mapIndexedNotNull { index, line ->
                        if (patterns.any { it.containsMatchIn(line) }) index + 1 else null
                    }
                    if (lines.isNotEmpty()) found[file.relativeTo(root).invariantSeparatorsPath] = lines
                }
        }
        return found
    }

    private fun isMainSource(file: File, root: File): Boolean {
        val path = file.relativeTo(root).invariantSeparatorsPath
        return "/src/main/" in path && !path.startsWith(THEME_FOLDER)
    }

    private fun allowedFiles(): Set<String> {
        val text = checkNotNull(javaClass.getResourceAsStream("/literal-allow.txt")) { "literal-allow.txt is missing" }
            .bufferedReader()
            .use { it.readText() }
        return text.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.toSet()
    }

    // A unit test runs in the folder of its module, so the root is the folder with settings.gradle.kts.
    private fun repositoryRoot(): File {
        var dir: File? = File("").absoluteFile
        while (dir != null && !File(dir, "settings.gradle.kts").exists()) dir = dir.parentFile
        return checkNotNull(dir) { "settings.gradle.kts not found above ${File("").absolutePath}" }
    }

    private companion object {
        const val THEME_FOLDER = "core/ui/src/main/kotlin/com/siliconcircuits/tarangini/core/ui/theme/"
    }
}
