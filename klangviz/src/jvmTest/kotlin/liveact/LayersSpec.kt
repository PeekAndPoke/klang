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
 * The live act's parts stand in layers, and each reads only what stands before it in [LAYERS] (KLANG-00541, the
 * decision of 2026-12-18). A part is a package below the live act's root (`band`), or one of the root's own files
 * (`Three.kt`), which stay in the root and are given their layer by name. A check for the future: it reads the
 * `import io.peekandpoke.klang.viz.liveact.` lines of the main sources (commonMain and jsMain) and fails, naming the
 * file and the import, on one that points up. Parts of one layer may read each other.
 *
 * An import of a root name (`import io.peekandpoke.klang.viz.liveact.vec`) counts as reading the root file that
 * declares it: the spec finds that file by a plain look at the root files' top-level declarations. What it cannot see
 * is one root file using another, since they share a package and need no import.
 *
 * A cycle is cut by moving a shared measure down (into `measures`, or into the root's helpers), by moving a reader
 * up beside what it reads, or by handing a value instead of the whole object; never by an interface, a callback or
 * a bus.
 */
class LayersSpec : StringSpec({

    "every import between the live act's parts points down the layers" {
        val sources = mainSources()
        val packages = sources.map { packageOf(it) }.filter { it != ROOT }.toSet()
        val declared = rootDeclarations(sources)
        var judged = 0

        val problems = sources.flatMap { file ->
            val from = partOf(file)
            val fromLayer = layerOf(from) ?: return@flatMap emptyList()

            file.readLines().withIndex().mapNotNull { (index, line) ->
                val text = line.trim().replace(SPACES, " ")

                if (!text.startsWith("import $BASE.")) {
                    return@mapNotNull null
                }

                val at = "${file.invariantSeparatorsPath}:${index + 1}: $text"
                // an import the spec cannot read is a problem, never passed over: a wildcard hides what is read
                val head = IMPORT.matchEntire(text)?.groupValues?.get(1)
                    ?: return@mapNotNull "$at (an import the spec cannot read: one plain name a line, no " +
                        "wildcard, no comment or semicolon behind it, no quoted name)"

                val to = if (head in packages) {
                    head
                } else {
                    val files = declared[head].orEmpty()
                    val layers = files.map { layerOf(it) }.toSet()

                    if (files.isEmpty()) {
                        return@mapNotNull "$at (the root name $head is declared in no root file the spec can see)"
                    }

                    if (layers.size > 1) {
                        return@mapNotNull "$at (the root name $head is declared in $files, in different layers)"
                    }

                    files.first()
                }
                val toLayer = layerOf(to)

                if (toLayer == null || to == from) {
                    return@mapNotNull null
                }

                judged++

                if (toLayer <= fromLayer) {
                    null
                } else {
                    "$at ($from in layer ${fromLayer + 1} reads $to in layer ${toLayer + 1})"
                }
            }
        }

        // The walk found imports between the parts (that it found every part, the second case says)
        judged shouldBeGreaterThan 0
        // every one named, not only the first
        withClue(problems.joinToString(separator = "\n")) {
            problems.shouldBeEmpty()
        }
    }

    "every part of the live act stands in a layer, and every layer's part is there" {
        val found = mainSources().map { partOf(it) }.toSet()
        val listed = LAYERS.flatten().toSet()

        withClue("in no layer: ${found - listed}; listed but not found: ${listed - found}") {
            (found - listed).shouldBeEmpty()
            (listed - found).shouldBeEmpty()
        }
    }
})

/**
 * The layers, bottom first: a part reads only its own layer and the ones before it. A name ending in `.kt` is one of
 * the root's own files, any other a package. Kept here once, in plain sight; a change to it is a decision
 * (KLANG-00541).
 */
private val LAYERS: List<List<String>> = listOf(
    // the root's helpers, which everything reads
    listOf(
        "Three.kt", "LiveActMath.kt", "Follower.kt", "Lead.kt", "Oversampling.kt", "ShowStep.kt", "FrameCost.kt",
        "Switch.kt", "Breath.kt",
    ),
    // the leaves; `files` (what the band fetches) reads nothing of the live act
    listOf("song", "sound", "triggers", "files"),
    // the show (`Show` reads the song and the sound)
    listOf("Show.kt"),
    listOf("measures"),
    listOf("lights"),
    listOf("theatre"),
    listOf("band", "hands", "walk"),
    listOf("stage"),
    listOf("camera"),
    // the score (read by the scores, it reads the band, the camera, the lights)
    listOf("Score.kt"),
    listOf("figurine", "meet", "scores"),
    // the hub and what it alone needs
    listOf(
        "LiveAct.kt", "Picture.kt", "ShowClock.kt", "AudioFileTransport.kt", "SongChanges.kt", "Bench.kt",
        "Trials.kt", "PicturePreset.kt", "GettingReady.kt",
    ),
)

/** The name this spec gives the package root in [packageOf]; the root's files are parts by their own names. */
private const val ROOT = "<root>"

private const val BASE = "io.peekandpoke.klang.viz.liveact"

/** An import from the live act: its first name below the root, a package (`band`) or a root name (`vec`). */
private val IMPORT = Regex("""^import ${Regex.escape(BASE)}\.(\w+)(?:\.[\w.]+)?(?:\s+as\s+\w+)?$""")

/** Any run of spaces and tabs: `import  x` and `import x` are one import. */
private val SPACES = Regex("""\s+""")

private val PACKAGE = Regex("""^package ${Regex.escape(BASE)}(?:\.(\w+))?(?:\..*)?$""")

/**
 * A top-level declaration that is not private, at the start of a line: its name is the last group (`vec` in
 * `internal fun vec(`, `toFixed` in `fun Double.toFixed(`, `of` in `fun FogQuality.Companion.of(`).
 */
private val DECLARATION = Regex(
    """^(?:(?:public|internal|inline|const|data|enum|sealed|abstract|open|value|annotation|operator|infix|""" +
        """expect|actual|external|suspend|tailrec|lateinit)\s+)*""" +
        """(?:fun\s+interface|fun|val|var|class|object|interface|typealias)\s+""" +
        """(?:<.*?>\s+)?(?:[\w.<>?, *]+\.)?(\w+)""",
)

/** The layer [part] stands in, 0 the lowest; null for a part not in [LAYERS]. */
private fun layerOf(part: String): Int? = LAYERS.indexOfFirst { part in it }.takeIf { it >= 0 }

/** The live act's main sources. The module's JVM tests run in the module's folder (Gradle's default). */
private fun mainSources(): List<File> = listOf("src/commonMain/kotlin/liveact", "src/jsMain/kotlin/liveact")
    .flatMap { File(it).walkTopDown().filter { file -> file.isFile && file.extension == "kt" }.toList() }

/** The first part of [file]'s package below the live act's root (`band` for `band.figure`), or [ROOT]. */
private fun packageOf(file: File): String {
    val line = file.useLines { lines -> lines.first { it.startsWith("package ") } }
    val match = PACKAGE.matchEntire(line.trim()) ?: error("${file.path}: not in the live act's package: $line")

    return match.groupValues[1].ifEmpty { ROOT }
}

/** The part [file] belongs to: its package, or its own name for a file of the root. */
private fun partOf(file: File): String = packageOf(file).takeIf { it != ROOT } ?: file.name

/** Each root name, and the root files that declare it at the top level. A reading aid, no expectation. */
private fun rootDeclarations(sources: List<File>): Map<String, Set<String>> = sources
    .filter { packageOf(it) == ROOT }
    .flatMap { file ->
        file.readLines()
            .mapNotNull { line -> DECLARATION.find(line)?.groupValues?.get(1) }
            .map { name -> name to file.name }
    }
    .groupBy(keySelector = { it.first }, valueTransform = { it.second })
    .mapValues { (_, files) -> files.toSet() }
