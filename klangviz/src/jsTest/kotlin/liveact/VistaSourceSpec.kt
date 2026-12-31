/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.stage.FarScene
import io.peekandpoke.klang.viz.liveact.stage.LAND_DEFINES
import io.peekandpoke.klang.viz.liveact.stage.LandAir
import io.peekandpoke.klang.viz.liveact.stage.VISTA_GLSL
import io.peekandpoke.klang.viz.liveact.stage.VistaLook
import io.peekandpoke.klang.workshop.threejs.uniform
import io.peekandpoke.klang.workshop.threejs.uniformsOf

/** A function's definition in GLSL: what it gives, its name, its parameters. */
private val DEFINITION = Regex("""^\s*(?!return\b|else\b)\w+\s+(\w+)\s*\(([^;{}]*)\)\s*\{""", RegexOption.MULTILINE)

/** A call of a function (or a type's, or a word of the language's before a bracket: [BUILT_IN]). */
private val CALL = Regex("""\b([a-z]\w*)\s*\(""")

/** A constant or a define, by its name all in capitals; and where the source gives it. */
private val CONSTANT = Regex("""\b[A-Z][A-Z0-9]*(?:_[A-Z0-9]+)*\b(?!\.)""")
private val GIVEN = Regex("""(?:\bconst\s+\w+\s+|#define\s+)([A-Z][A-Z0-9_]*)\b""")

/** What GLSL itself, or three.js for every program, has. */
private val BUILT_IN = (
    "if for while return switch else float int uint bool vec2 vec3 vec4 ivec2 ivec3 ivec4 uvec2 uvec3 bvec2 mat2 mat3 mat4 " +
        "abs acos all any asin atan ceil clamp cos cross degrees distance dot equal exp exp2 floor fract inverse inversesqrt length " +
        "lessThan log log2 max min mix mod normalize not notEqual pow radians reflect refract round sign sin smoothstep sqrt " +
        "step tan texture texture2D textureLod textureSize texelFetch transpose trunc isnan isinf dFdx dFdy fwidth linearToOutputTexel"
    ).split(" ").toSet()

/** A shader's text without its comments, which name functions too, and without its questions whether a name is defined. */
private fun bare(source: String): String = source.replace(Regex("//[^\n]*|#ifn?def\\s+\\w+"), "")

/** The functions [source] defines, each as its name and its parameters' types (GLSL allows overloads). */
private fun definitions(source: String): List<String> = DEFINITION.findAll(bare(source)).map { match ->
    val (name, params) = match.destructured
    val types = params.split(",").map { it.trim().split(Regex("\\s+")).dropLast(1).joinToString(" ") }

    "$name(${types.joinToString(", ")})"
}.toList()

/** What [source] uses before it stands there, or that never does: functions, and constants not among the material's [defines]. */
private fun missing(source: String, defines: Set<String> = emptySet()): Set<String> {
    val text = bare(source)
    val functions = DEFINITION.findAll(text).groupBy({ it.groupValues[1] }, { it.range.first })
    val constants = GIVEN.findAll(text).groupBy({ it.groupValues[1] }, { it.range.first })
    val calls = CALL.findAll(text)
        .filter { call -> functions[call.groupValues[1]]?.any { it <= call.range.first } != true }
        .map { it.groupValues[1] }
    val names = CONSTANT.findAll(text)
        .filter { name -> constants[name.value]?.any { it <= name.range.first } != true }
        .map { it.value }

    return (calls.toSet() - BUILT_IN) + (names.toSet() - defines - LAND_DEFINES)
}

/**
 * The lands' shader source as it is put together from its pieces: no spec compiles a shader, so what a compile would catch
 * first is checked here on the text, for every program of every land, taken from the lands' own materials (a new land's
 * too). A check for the future: it reads no formula, so a land's code may change freely.
 */
class VistaSourceSpec : StringSpec({

    "every program of every land has all it uses, each function defined once and before its use" {
        withThree { three ->
            Three.addon = three

            val lands = VistaLook.LANDS.mapNotNull {
                FarScene.landOf(look = it, uniforms = uniformsOf("uVistaTime" to uniform(0.0)), seed = 7)
            }

            lands.map { it.look } shouldContainAll VistaLook.LANDS

            for (land in lands) {
                val ofThings = land.things.flatMap { thing ->
                    val material: dynamic = thing.asDynamic().material
                    val defines = js("Object").keys(material.defines).unsafeCast<Array<String>>().toSet()

                    listOf(material.vertexShader.unsafeCast<String>() to defines, material.fragmentShader.unsafeCast<String>() to defines)
                }
                // (the looks in which the things throw their shadow into the air are the air's own, not a thing's)
                val ofAir = land.air?.let { listOf(it.partsFragment, LandAir.shadeFragment(it.place), LandAir.SUMS_FRAGMENT) }.orEmpty()
                val programs = ofThings + (ofAir + FarScene.passFragment(land)).map { it to emptySet() }

                programs.forEachIndexed { i, (source, defines) ->
                    withClue("${land.look}, source $i") {
                        missing(source, defines).shouldBeEmpty()
                        definitions(source).groupBy { it }.filter { it.value.size > 1 }.keys.shouldBeEmpty()
                    }
                }

                withClue("${land.look}: its pass") {
                    definitions(FarScene.passFragment(land)).count { it.startsWith("vLand(") } shouldBe 1
                }
            }
        }
    }

    "what all of them share stands on its own, as the wall and the band round the eye have it" {
        missing(VISTA_GLSL).shouldBeEmpty()
        definitions(VISTA_GLSL).groupBy { it }.filter { it.value.size > 1 }.keys.shouldBeEmpty()
    }

    "the check finds what is missing, and what is used before it stands" {
        val source = "float vA(float x) { return vB(x) * SEA; }\nconst float SEA = 1.0;\nfloat vB(float x) { return x; }\n// vC(x)\n" +
            "void main() { vA(TALL); cold(HIGH * SEA); }"

        missing(source, defines = setOf("TALL")) shouldBe setOf("vB", "cold", "SEA", "HIGH")
    }
})
