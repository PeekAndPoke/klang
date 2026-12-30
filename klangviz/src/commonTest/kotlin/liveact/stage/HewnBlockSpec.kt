/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.doubles.shouldBeBetween
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.shouldNotBe
import io.peekandpoke.klang.viz.liveact.band.hand.Vec3
import kotlin.math.abs
import kotlin.math.roundToInt

/** The desert's blocks: solid stone, however the dice break them. */
class HewnBlockSpec : StringSpec({

    val blocks = List(40) { HewnBlock(wide = 4.2, high = 2.4, deep = 2.4, seed = it.toDouble()) }

    fun key(p: Vec3): Triple<Int, Int, Int> =
        Triple((p.x * 1e5).roundToInt(), (p.y * 1e5).roundToInt(), (p.z * 1e5).roundToInt())

    "a block is closed: every edge is shared by two faces, one going along it each way, so nobody looks into it" {
        blocks.forEach { block ->
            val edges = block.faces.flatMap { face ->
                face.indices.map { key(face[it]) to key(face[(it + 1) % face.size]) }
            }.filter { (a, b) -> a != b }

            edges.filter { (a, b) -> edges.count { it == a to b } != 1 || edges.count { it == b to a } != 1 }.shouldBeEmpty()
            block.faces.size shouldBeGreaterThan 19
        }
    }

    "it is broken, but still a block: it keeps 70 to 95 percent of its stone, and nothing sticks out" {
        blocks.forEach { block ->
            // (what lies between each triangle and the middle, with its sign: only faces that all look outward add up)
            val stone = block.triangles().toList().chunked(9).sumOf { c ->
                c[0] * (c[4] * c[8] - c[5] * c[7]) + c[1] * (c[5] * c[6] - c[3] * c[8]) + c[2] * (c[3] * c[7] - c[4] * c[6])
            } / 6

            (stone / (4.2 * 2.4 * 2.4)).shouldBeBetween(0.70, 0.95, 0.0)
            block.faces.flatten().filter { abs(it.x) > 2.1 + 1e-9 || abs(it.y) > 1.2 + 1e-9 || abs(it.z) > 1.2 + 1e-9 }.shouldBeEmpty()
        }
    }

    "no two lie broken alike" {
        blocks[0].faces shouldNotBe blocks[1].faces
    }
})
