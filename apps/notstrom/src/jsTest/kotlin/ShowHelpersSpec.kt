/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.notstrom

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.apps.common.BuiltInSongs
import io.peekandpoke.klang.viz.liveact.PicturePreset
import io.peekandpoke.klang.viz.liveact.Switch
import io.peekandpoke.klang.viz.liveact.Switches
import kotlin.random.Random

class ShowHelpersSpec : StringSpec({

    "the programme goes round: after the last song the first, before the first the last" {
        stepSong(now = 0, by = 1, songs = 2) shouldBe 1
        stepSong(now = 1, by = 1, songs = 2) shouldBe 0
        stepSong(now = 0, by = -1, songs = 2) shouldBe 1
        stepSong(now = 0, by = -1, songs = 3) shouldBe 2
        stepSong(now = 2, by = 5, songs = 3) shouldBe 1
        stepSong(now = 4, by = 1, songs = 0) shouldBe 0
    }

    "the programme opens with Der Schmetterling, then Kokon and Noch seltsamere Dinge, each with a score" {
        PROGRAMME.map { it.song.title } shouldBe listOf(
            BuiltInSongs.derSchmetterling.title,
            BuiltInSongs.kokon.title,
            BuiltInSongs.nochSeltsamereDinge.title,
        )
        SHOW_SCORE shouldBe PROGRAMME.first().score
    }

    "a tempo is said in rounds a minute, without a fraction where it has none" {
        // (a tempo given here: a song's own moves freely)
        tempoLine(BuiltInSongs.derSchmetterling.copy(rpm = 35.0)) shouldBe "35 rpm"
        tempoLine(BuiltInSongs.kokon.copy(rpm = 19.0)) shouldBe "19 rpm"
        tempoLine(BuiltInSongs.kokon.copy(rpm = 19.5)) shouldBe "19.5 rpm"
    }

    "the stroboscope switched off on the start screen sets nostrobe, and the address's other switches stay" {
        val switches = showSwitches(query = "?seed=7&still", strobe = false)

        switches.has(Switch.NoStrobe) shouldBe true
        switches[Switch.Seed] shouldBe "7"
        switches.has(Switch.Still) shouldBe true
    }

    "the stroboscope switched on takes nostrobe away, also where the address had it" {
        val switches = showSwitches(query = "?nostrobe&still", strobe = true)

        switches.has(Switch.NoStrobe) shouldBe false
        switches.has(Switch.Still) shouldBe true
    }

    "an address without switches gives only what the app decides: no line of text at the top, and the stroboscope" {
        showSwitches(query = "", strobe = true) shouldBe Switches.parse("nohud&look=new&opening=night")
        showSwitches(query = "?", strobe = false) shouldBe Switches.parse("nostrobe&nohud&look=new&opening=night")
    }

    "the line of text at the top shows only where the address asks for it with dev" {
        showSwitches(query = "?seed=3", strobe = true).has(Switch.NoHud) shouldBe true
        showSwitches(query = "?nohud", strobe = true) shouldBe Switches.parse("nohud&look=new&opening=night")
        showSwitches(query = "?dev&seed=3", strobe = true) shouldBe Switches.parse("seed=3&look=new&opening=night")
        showSwitches(query = "?dev&nohud", strobe = true).has(Switch.NoHud) shouldBe false
    }

    "the former hud names nothing now: no line at the top, and a result is still kept" {
        val switches = showSwitches(query = "?hud&seed=3", strobe = true)

        switches.has(Switch.NoHud) shouldBe true
        switches[Switch.Seed] shouldBe "3"
        keepsTest("?hud") shouldBe true
    }

    "notest in the address skips the machine's tests, and is not handed on to the live act" {
        skipsTests("?seed=3&notest") shouldBe true
        skipsTests("?notesting&seed=3") shouldBe false
        skipsTests("") shouldBe false
        showSwitches(query = "?notest&dev", strobe = true) shouldBe Switches.parse("look=new&opening=night")
    }

    "the test's picture detail is handed on, unless the address sets it by hand; high sets nothing" {
        showSwitches(query = "", strobe = true, quality = PicturePreset.Medium)[Switch.Quality] shouldBe "medium"
        showSwitches(query = "", strobe = true, quality = PicturePreset.Low)[Switch.Quality] shouldBe "low"
        showSwitches(query = "", strobe = true, quality = PicturePreset.High).has(Switch.Quality) shouldBe false
        showSwitches(query = "?quality=max", strobe = true, quality = PicturePreset.Low)[Switch.Quality] shouldBe "max"
        // one setting of the address is handed on beside the test's quality, and wins over it in the live act
        showSwitches(query = "?fog=off", strobe = true, quality = PicturePreset.Medium)[Switch.Fog] shouldBe "off"
        setsQuality("?quality=low") shouldBe true
        setsQuality("?qualityx=low") shouldBe false
    }

    "the test's oversampling is handed on apart from the detail, unless the address sets it by hand; 1 sets nothing" {
        showSwitches(query = "", strobe = true, oversample = 2)[Switch.Oversample] shouldBe "2"
        showSwitches(query = "", strobe = true, oversample = 1).has(Switch.Oversample) shouldBe false
        showSwitches(query = "?oversample=4", strobe = true, oversample = 2)[Switch.Oversample] shouldBe "4"

        val both = showSwitches(query = "", strobe = true, quality = PicturePreset.Low, oversample = 2)

        both[Switch.Quality] shouldBe "low"
        both[Switch.Oversample] shouldBe "2"
        setsOversample("?seed=1&oversample=1") shouldBe true
        setsOversample("?seed=1") shouldBe false
    }

    "the machine test's detail: high where the high picture holds 55 at 1x, else medium where the medium one does, else low" {
        presetFor(fpsHigh = 60.0, fpsMedium = null) shouldBe PicturePreset.High
        presetFor(fpsHigh = 55.0, fpsMedium = null) shouldBe PicturePreset.High
        presetFor(fpsHigh = 54.9, fpsMedium = 58.0) shouldBe PicturePreset.Medium
        presetFor(fpsHigh = 40.0, fpsMedium = 54.9) shouldBe PicturePreset.Low
        presetFor(fpsHigh = 40.0, fpsMedium = null) shouldBe PicturePreset.Low
        presetFor(fpsHigh = Double.NaN, fpsMedium = Double.NaN) shouldBe PicturePreset.Low
    }

    "the medium part runs where the high picture is slow, and not where the address sets the detail" {
        measuresMedium(fpsHigh = 54.9, query = "") shouldBe true
        measuresMedium(fpsHigh = Double.NaN, query = "?seed=2") shouldBe true
        measuresMedium(fpsHigh = 55.0, query = "") shouldBe false
        // the oversampling is no detail: it does not stop the medium part
        measuresMedium(fpsHigh = 30.0, query = "?oversample=2") shouldBe true

        for (query in listOf("?quality=low", "?fog=low", "?fog=off", "?shadows=low", "?reflections=off")) {
            measuresMedium(fpsHigh = 30.0, query = query) shouldBe false
        }
    }

    "the address's frozen time is not taken; the app's is" {
        showSwitches(query = "?t=62.1&seed=3", strobe = true).has(Switch.Time) shouldBe false
        showSwitches(query = "?t=62.1", strobe = true, frozenAt = 0.0).double(Switch.Time) shouldBe 0.0
    }

    // the maintainer, 2026-11-27: a retina screen measured at its full pixels chose low for a machine that plays high
    "the machine test's stage stands frozen at the start, at 1x, at the fewest pixels, without the stroboscope" {
        val switches = testSwitches(query = "")

        switches.double(Switch.Time) shouldBe 0.0
        switches[Switch.Oversample] shouldBe "1"
        switches.has(Switch.Soft) shouldBe true
        switches.has(Switch.Sharp) shouldBe false
        switches.has(Switch.NoStrobe) shouldBe true
    }

    "the machine test's stage keeps the address's switches, its oversampling at 1x whatever the address says" {
        val switches = testSwitches(query = "?oversample=2&fog=low&sharp")

        switches[Switch.Oversample] shouldBe "1"
        switches[Switch.Fog] shouldBe "low"
        switches.has(Switch.Sharp) shouldBe true
        switches.has(Switch.Soft) shouldBe true
    }

    "the seed is the address's where it gives one, else drawn" {
        showSeed(switches = Switches.parse("seed=42"), random = Random(1)) shouldBe 42
        showSeed(switches = Switches.parse("seed=x"), random = Random(1)) shouldBe Random(1).nextInt(100_000)
        showSeed(switches = Switches(), random = Random(5)) shouldBe Random(5).nextInt(100_000)
    }

    "the address's fog is handed on beside the test's quality, and wins over it in the live act" {
        showSwitches(query = "?fog=off", strobe = true, quality = PicturePreset.Low)[Switch.Fog] shouldBe "off"
        showSwitches(query = "?fog=off", strobe = true) shouldBe Switches.parse("fog=off&nohud&look=new&opening=night")
        setsFog("?seed=1&fog=low") shouldBe true
        setsFog("?fog=off") shouldBe true
        setsFog("?nofog") shouldBe false
        setsFog("?foggy&seed=1") shouldBe false
    }

    "a test's result is kept only under an address with no switch but the app's own" {
        keepsTest("") shouldBe true
        keepsTest("?nostrobe&dev&notest") shouldBe true
        keepsTest("?fog=off") shouldBe false
        keepsTest("?shadows=low") shouldBe false
        keepsTest("?reflections=off") shouldBe false
        keepsTest("?reflections=on&dev") shouldBe false
        keepsTest("?fog=low&nostrobe") shouldBe false
        keepsTest("?nosky") shouldBe false
        keepsTest("?seed=3") shouldBe false
        keepsTest("?t=5&nohud") shouldBe true
        // the look notstrom shows anyway changes nothing; another look does
        keepsTest("?look=new&dev") shouldBe true
        keepsTest("?look=today") shouldBe false
        keepsTest("?look=new&world=night") shouldBe false
    }

    "dev is the app's own: it shows the line at the top and the drawer's look controls, and is not handed on" {
        showsDev("?notest&dev") shouldBe true
        showsDev("?dev=1") shouldBe true
        showsDev("?devices&seed=1") shouldBe false
        showsDev("") shouldBe false
        showSwitches(query = "?dev&seed=3&notest", strobe = true) shouldBe Switches.parse("seed=3&look=new&opening=night")
        keepsTest("?dev&notest") shouldBe true
    }

    "keys that name no live-act switch (a shared link's) do not stop a result from being kept" {
        keepsTest("?fbclid=x") shouldBe true
        keepsTest("?utm_source=feed&nostrobe") shouldBe true
        keepsTest("?fbclid=x&still") shouldBe false
    }

    "the address's shadows are carried into the show; the test chooses none" {
        showSwitches(query = "?shadows=low", strobe = true, quality = PicturePreset.High)[Switch.Shadows] shouldBe "low"
        showSwitches(query = "", strobe = true, quality = PicturePreset.Low).has(Switch.Shadows) shouldBe false
    }

    "the address's reflections are carried into the show; the test's quality sets them only through the quality" {
        showSwitches(query = "?reflections=off", strobe = true, quality = PicturePreset.High)[Switch.Reflections] shouldBe "off"
        showSwitches(query = "", strobe = true, quality = PicturePreset.Low).has(Switch.Reflections) shouldBe false
    }

    "the result's line says the detail and the oversampling the test chose, or which of them the address sets" {
        qualityLine(query = "", preset = PicturePreset.Low, oversample = 1) shouldBe "low"
        qualityLine(query = "?seed=2", preset = PicturePreset.High, oversample = 2) shouldBe "high, 2x"
        qualityLine(query = "?oversample=4", preset = PicturePreset.Medium, oversample = 2) shouldBe
            "medium, custom oversampling"

        for (query in listOf("?quality=max", "?fog=off", "?fog=low", "?shadows=low", "?reflections=high")) {
            qualityLine(query = query, preset = PicturePreset.Medium, oversample = 2) shouldBe "custom, 2x"
        }
    }

    "the new look is notstrom's own, and an address that sets the look wins" {
        showSwitches(query = "", strobe = true)[Switch.Look] shouldBe "new"
        showSwitches(query = "?look=today", strobe = true)[Switch.Look] shouldBe "today"
        showSwitches(query = "?look=new&world=night", strobe = true)[Switch.Look] shouldBe "new"
    }

    "the show opens in the night, unless the address sets the opening; a frozen show (the picture test's) has none" {
        showSwitches(query = "", strobe = true)[Switch.Opening] shouldBe "night"
        showSwitches(query = "?opening=off", strobe = true)[Switch.Opening] shouldBe "off"
        showSwitches(query = "?opening=night&look=today", strobe = true)[Switch.Opening] shouldBe "night"
        showSwitches(query = "", strobe = false, frozenAt = 0.0).has(Switch.Opening) shouldBe false
        showSwitches(query = "?opening=ember", strobe = false, frozenAt = 0.0)[Switch.Opening] shouldBe "ember"
        setsOpening("?seed=1&opening=off") shouldBe true
        setsOpening("?openings&seed=1") shouldBe false
    }

    "the opening never stops a result from being kept: the test's stage stands at the song's start, where none opens" {
        keepsTest("?opening=ember") shouldBe true
        keepsTest("?opening=off&dev") shouldBe true
        keepsTest("?opening=night&nostrobe") shouldBe true
        keepsTest("?opening=ember&seed=3") shouldBe false
        // nor does the smooth clock: it changes which moment a frame draws, not what drawing it costs
        keepsTest("?clock=smooth") shouldBe true
        keepsTest("?clock=smooth&fog=off") shouldBe false
    }
})
