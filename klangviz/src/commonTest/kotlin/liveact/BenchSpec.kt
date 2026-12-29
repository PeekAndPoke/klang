/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.peekandpoke.klang.viz.liveact.stage.VistaLook

class BenchSpec : StringSpec({
    "a run goes through every cut of every land, and each step's line is the mean of the frames after it settled" {
        val bench = Bench(lands = listOf(VistaLook.Ocean, VistaLook.Peaks), settle = 100.0, measure = 200.0)

        bench.steps.size shouldBe 2 * BenchCut.entries.size
        bench.current shouldBe null

        // the first frame starts the first step
        bench.frame(1000.0) shouldBe true
        bench.current shouldBe BenchStep(vista = VistaLook.Ocean, cut = BenchCut.None)

        // while it settles, a frame's cost is not counted: this slow one (a program compiled) leaves no trace
        bench.frame(1050.0) shouldBe false
        bench.took(90.0)

        // measured from 100 ms on: two frames of 4 and 6 ms
        bench.frame(1100.0) shouldBe false
        bench.took(ms = 4.0, cpu = 1.0)
        bench.frame(1200.0) shouldBe false
        bench.took(ms = 6.0, cpu = 2.0)

        // after 300 ms the step ends and the next begins, settling again
        bench.frame(1300.0) shouldBe true
        bench.current shouldBe BenchStep(vista = VistaLook.Ocean, cut = BenchCut.HalfPixels)
        bench.took(50.0)

        bench.table(head = "head") shouldContain Regex("""ocean +5\.0 +- """)
        // (and below it the processor's share of those frames)
        bench.table(head = "head") shouldContain Regex("""ocean +5\.0[ -]+\n  cpu +1\.5 +- """)
        bench.done shouldBe false
    }

    "after the last step the run is done, shows no step, and takes nothing more" {
        val bench = Bench(lands = listOf(VistaLook.Desert), settle = 10.0, measure = 10.0)
        var now = 0.0

        bench.frame(now)

        for (k in bench.steps.indices) {
            now += 10.0
            bench.frame(now)
            bench.took(2.0 + k)
            now += 10.0
            bench.frame(now) shouldBe true
        }

        bench.done shouldBe true
        bench.current shouldBe null
        bench.frame(now + 100.0) shouldBe false
        bench.took(999.0)
        bench.table(head = "head") shouldContain Regex("""desert +2\.0 +3\.0 +4\.0 +5\.0 +6\.0 +7\.0""")
    }

    "the lands asked for: the one named, else the closed wall and every land, never the tour" {
        Bench.lands("peaks") shouldBe listOf(VistaLook.Peaks)
        // a word of before opens the same land
        Bench.lands("abbey") shouldBe listOf(VistaLook.Ruins)
        Bench.lands(null) shouldBe VistaLook.entries - VistaLook.Tour
        Bench.lands("nowhere") shouldBe VistaLook.entries - VistaLook.Tour
    }
})
