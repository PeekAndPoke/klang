/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.ints.shouldBeGreaterThan
import java.io.File

/**
 * The live act's packages stand in layers, and each reads only what stands before it in [LAYERS] (KLANG-00541, the
 * decision of 2026-12-18). A check for the future: it reads the `import io.peekandpoke.klang.viz.liveact.<pkg>.`
 * lines of the main sources (commonMain and jsMain) and fails, naming the file and the import, on one that points up.
 * Packages of one layer may read each other. The root's files (the hub `LiveAct.kt` and the helpers) are not judged
 * yet: imports from or to the root are skipped (step 2 of KLANG-00541).
 *
 * A cycle is cut by moving a shared measure down (into `measures`), never by an interface, a callback or a bus.
 */
class LayersSpec : StringSpec({

    "every import between the live act's packages points down the layers" {
        val sources = mainSources()
        var judged = 0

        val upward = sources.flatMap { file ->
            val from = packageOf(file)
            val fromLayer = layerOf(from) ?: return@flatMap emptyList()

            file.readLines().withIndex().mapNotNull { (index, line) ->
                val to = IMPORT.matchEntire(line.trim())?.groupValues?.get(1)
                val toLayer = to?.let { layerOf(it) }

                if (to == null || toLayer == null || to == from) {
                    return@mapNotNull null
                }

                judged++

                if (toLayer <= fromLayer) {
                    null
                } else {
                    val why = "$from in layer ${fromLayer + 1} reads $to in layer ${toLayer + 1}"

                    "${file.invariantSeparatorsPath}:${index + 1}: ${line.trim()} ($why)"
                }
            }
        }

        // The walk found imports between the packages (that it found every package, the second case says)
        judged shouldBeGreaterThan 0
        // every one named, not only the first
        withClue(upward.joinToString(separator = "\n")) {
            upward.shouldBeEmpty()
        }
    }

    "every package of the live act stands in a layer, and every layer's package is there" {
        val found = mainSources().map { packageOf(it) }.filter { it != ROOT }.toSet()
        val listed = LAYERS.flatten().toSet()

        (found - listed - NOT_JUDGED).shouldBeEmpty()
        (listed - found).shouldBeEmpty()
    }
})

/**
 * The layers, bottom first: a package reads only its own layer and the ones before it. Kept here once, in plain
 * sight; a change to it is a decision (KLANG-00541).
 */
private val LAYERS: List<List<String>> = listOf(
    listOf("song", "sound", "triggers"),
    listOf("measures"),
    listOf("lights"),
    listOf("theatre"),
    listOf("band", "hands", "walk"),
    listOf("stage"),
    listOf("camera"),
    listOf("meet", "scores"),
)

/** Packages not judged yet: `files` (what the band fetches) was not placed by the decision. */
private val NOT_JUDGED: Set<String> = setOf("files")

/** The name this spec gives the package root's own files. */
private const val ROOT = "<root>"

private const val BASE = "io.peekandpoke.klang.viz.liveact"

private val IMPORT = Regex("""^import ${Regex.escape(BASE)}\.(\w+)\..*$""")

private val PACKAGE = Regex("""^package ${Regex.escape(BASE)}(?:\.(\w+))?(?:\..*)?$""")

/** The layer [pkg] stands in, 0 the lowest; null for a package not in [LAYERS] (the root, a helper's name). */
private fun layerOf(pkg: String): Int? = LAYERS.indexOfFirst { pkg in it }.takeIf { it >= 0 }

/** The live act's main sources. The module's JVM tests run in the module's folder (Gradle's default). */
private fun mainSources(): List<File> = listOf("src/commonMain/kotlin/liveact", "src/jsMain/kotlin/liveact")
    .flatMap { File(it).walkTopDown().filter { file -> file.isFile && file.extension == "kt" }.toList() }

/** The first part of [file]'s package below the live act's root (`band` for `band.figure`), or [ROOT]. */
private fun packageOf(file: File): String {
    val line = file.useLines { lines -> lines.first { it.startsWith("package ") } }
    val match = PACKAGE.matchEntire(line.trim()) ?: error("${file.path}: not in the live act's package: $line")

    return match.groupValues[1].ifEmpty { ROOT }
}
