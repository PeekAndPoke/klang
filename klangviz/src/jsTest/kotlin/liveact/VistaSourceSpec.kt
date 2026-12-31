/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.stage.Desert
import io.peekandpoke.klang.viz.liveact.stage.FarScene
import io.peekandpoke.klang.viz.liveact.stage.Garden
import io.peekandpoke.klang.viz.liveact.stage.VISTA_GLSL
import io.peekandpoke.klang.viz.liveact.stage.VISTA_SWITCH_GLSL
import io.peekandpoke.klang.viz.liveact.stage.VistaLook
import io.peekandpoke.klang.viz.liveact.stage.LandAir
import io.peekandpoke.klang.viz.liveact.stage.Ruins
import io.peekandpoke.klang.viz.liveact.stage.Woods

/**
 * The vista's shader source as it is put together from its pieces (KLANG-00550): no spec compiles a shader, and a slip
 * in one land's piece breaks the program of every land, so what a compile would catch first is checked here on the
 * text. A check for the future: it reads no formula, so a land's piece may change freely.
 */
class VistaSourceSpec : StringSpec({

    /** The functions the source defines, each as its name and its parameters' types (GLSL allows overloads). */
    fun definitions(source: String): List<String> =
        Regex("""^(?:float|int|bool|void|vec[234]|mat[234])\s+(\w+)\s*\(([^)]*)\)\s*\{""", RegexOption.MULTILINE)
            .findAll(source)
            .map { match ->
                val (name, params) = match.destructured
                val types = params.split(",").map { it.trim().split(Regex("\\s+")).dropLast(1).joinToString(" ") }

                "$name(${types.joinToString(", ")})"
            }
            .toList()

    "the switch has a branch for every land, and only one" {
        VistaLook.LANDS.forEach { land ->
            withClue("${land.name}, kind ${land.kind}") {
                Regex("""#(?:el)?if VISTA == ${land.kind}\n""").findAll(VISTA_SWITCH_GLSL).count() shouldBe 1
            }
        }
    }

    "every land the switch calls is defined once, before the switch" {
        val calls = Regex("""#(?:el)?if VISTA == (\d+)\n\s*return (\w+)\(""").findAll(VISTA_SWITCH_GLSL).toList()

        calls.size shouldBe VistaLook.LANDS.size

        // the switch closes the source; what stands before it is where a land's function has to be
        VISTA_GLSL.endsWith(VISTA_SWITCH_GLSL + "\n") shouldBe true

        val before = VISTA_GLSL.substringBefore(delimiter = VISTA_SWITCH_GLSL, missingDelimiterValue = "")

        calls.forEach { call ->
            val (kind, function) = call.destructured

            withClue("kind $kind calls $function") {
                // a land's function carries the land's name: kind 4 is not to draw another land's
                function shouldBe "v${VistaLook.LANDS.single { it.kind == kind.toInt() }.name}Land"
                definitions(before).count { it.startsWith("$function(") } shouldBe 1
            }
        }
    }

    "no function is defined twice in the assembled source" {
        definitions(VISTA_GLSL).groupBy { it }.filter { it.value.size > 1 }.keys.shouldBeEmpty()
    }

    "nor in the programs that read a land's air too" {
        listOf(
            FarScene.FRAGMENT, Woods.CARD_FRAGMENT, Woods.OLD_FRAGMENT, Desert.SAND_FRAGMENT, Desert.FIGURE_FRAGMENT, Desert.STONE_FRAGMENT,
            Garden.GROUND_FRAGMENT, Garden.PAPER_FRAGMENT, Garden.TEMPLE_FRAGMENT, Garden.CARVED_FRAGMENT,
            Garden.TREE_FRAGMENT, Garden.GRASS_FRAGMENT,
            Garden.PETAL_FRAGMENT,
            Ruins.HILLS_FRAGMENT, Ruins.STONE_FRAGMENT, Ruins.CARVED_FRAGMENT, Ruins.TREE_FRAGMENT, Ruins.GRASS_FRAGMENT,
            LandAir.PARTS_FRAGMENT,
        ).forEach { source ->
            definitions(source).groupBy { it }.filter { it.value.size > 1 }.keys.shouldBeEmpty()
        }
    }
})
