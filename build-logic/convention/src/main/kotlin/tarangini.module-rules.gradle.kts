/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

import org.gradle.api.artifacts.ExternalModuleDependency
import org.gradle.api.artifacts.ProjectDependency

// Fails every build when a module breaks the dependency table.
gradle.projectsEvaluated {
    val problems = rootProject.allprojects.flatMap { module ->
        module.configurations.flatMap { configuration ->
            val modules = configuration.dependencies.withType(ProjectDependency::class.java).mapNotNull { dependency ->
                ModuleRules.violation(module.path, dependency.path, configuration.name)
            }
            val libraries = configuration.dependencies.withType(ExternalModuleDependency::class.java)
                .mapNotNull { ModuleRules.libraryViolation(module.path, it.group.orEmpty(), it.name) }
            modules + libraries
        }
    }.distinct()
    if (problems.isNotEmpty()) {
        throw GradleException(
            "Module dependency rules are broken (CONTRIBUTING.md, A2):\n" + problems.joinToString("\n") { "  - $it" },
        )
    }
}

tasks.register<LicenceHeaderTask>("checkLicenceHeaders") {
    group = "verification"
    description = "Fails when a Kotlin, Java, Gradle or XML source file does not start with the licence header."
    baseDir.set(layout.projectDirectory)
    sources.from(fileTree(layout.projectDirectory) { include("*.kts") })
    sources.from(
        listOf("app", "baselineprofile", "core", "feature", "source", "build-logic").map { folder ->
            fileTree(folder) {
                include("**/*.kts", "**/src/**/*.kt", "**/src/**/*.java", "**/src/**/*.xml")
                exclude("build/**", "*/build/**", ".gradle/**", "*/.gradle/**")
            }
        },
    )
}
