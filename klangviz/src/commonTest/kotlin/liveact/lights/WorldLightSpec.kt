/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.lights

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.shouldBe
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.tan

private fun near(x: Double) = x plusOrMinus 1e-9

/** Each of three colour shares near the other's. */
private infix fun Triple<Double, Double, Double>.shouldBeNear(other: Triple<Double, Double, Double>) {
    first shouldBe near(other.first)
    second shouldBe near(other.second)
    third shouldBe near(other.third)
}

private val DAY = WorldTime(on = 1.0, night = 0.0, ember = 0.0)
private val NIGHT = WorldTime(on = 1.0, night = 1.0, ember = 0.0)
private val EMBER = WorldTime(on = 1.0, night = 1.0, ember = 1.0)
private val GHOSTS = WorldTime(on = 1.0, night = 1.0, ember = 0.0, ghosts = 1.0)

class WorldLightSpec : StringSpec({

    "with the time off every value is the one the stage was made with, whatever night and ember say" {
        for (off in listOf(WorldTime.OFF, WorldTime(on = 0.0, night = 1.0, ember = 1.0), WorldTime(on = 0.0, night = 0.4, ember = 0.0))) {
            WorldLight.sunStrength(off) shouldBe 1.0
            WorldLight.sunSize(off) shouldBe 1.0
            WorldLight.sunHeight(off) shouldBe 1.3
            WorldLight.sunDimming(off) shouldBe 1.0
            WorldLight.sunColor(off, made = 0x123456, front = 0xff8420, frontLevel = 1.0) shouldBe 0x123456
            WorldLight.frontScale(off) shouldBe 1.0
            WorldLight.frontColor(off, made = 0xff1408) shouldBe 0xff1408
            WorldLight.frontSoftness(off) shouldBe 1.0
            WorldLight.backLean(off) shouldBe 0.0
            WorldLight.backScale(off) shouldBe 1.0
            WorldLight.fillLean(off) shouldBe 0.0
            WorldLight.fillScale(off) shouldBe 1.0
            WorldLight.hazeTint(off) shouldBe Triple(1.0, 1.0, 1.0)
            WorldLight.hazeThickness(off) shouldBe 1.0
            WorldLight.hazeBase(off) shouldBe Triple(0.006, 0.006, 0.009)
            WorldLight.coatRoughness(off) shouldBe 0.05
            WorldLight.gold(off) shouldBe Triple(0.9, 0.64, 0.26)
            WorldLight.roomSun(off) shouldBe Triple(1.6, 0.62, 0.2)
            WorldLight.beyond(off) shouldBe 0.0
            WorldLight.wallCold(off) shouldBe 0.0
            WorldLight.wallLight(off) shouldBe 1.0
        }
    }

    "the light on the walls: by night leaning cold and dimmed to half; by day and at ember as made" {
        WorldLight.wallCold(DAY) shouldBe near(0.0)
        WorldLight.wallLight(DAY) shouldBe near(1.0)
        WorldLight.wallCold(NIGHT) shouldBe near(0.8)
        WorldLight.wallLight(NIGHT) shouldBe near(0.5)
        WorldLight.wallCold(EMBER) shouldBe near(0.0)
        WorldLight.wallLight(EMBER) shouldBe near(1.0)
        // at dusk, halfway
        WorldLight.wallCold(WorldTime(on = 1.0, night = 0.5, ember = 0.0)) shouldBe near(0.4)
        WorldLight.wallLight(WorldTime(on = 0.5, night = 1.0, ember = 0.0)) shouldBe near(0.75)
    }

    "the sun: big, strong and amber by day; a small cold white moon, higher, by night; a deep red furnace at ember" {
        WorldLight.sunSize(DAY) shouldBe near(1.7)
        WorldLight.sunSize(NIGHT) shouldBe near(0.5)
        WorldLight.sunSize(EMBER) shouldBe near(1.1)
        WorldLight.sunStrength(DAY) shouldBe near(0.85)
        WorldLight.sunStrength(NIGHT) shouldBe near(0.9)
        WorldLight.sunStrength(EMBER) shouldBe near(1.6)
        WorldLight.sunHeight(NIGHT) shouldBe near(2.5)
        WorldLight.sunHeight(EMBER) shouldBe near(1.0)
        WorldLight.sunColor(DAY, made = 0, front = 0, frontLevel = 0.0) shouldBe WorldLight.DAY_SUN
        WorldLight.sunColor(NIGHT, made = 0, front = 0, frontLevel = 0.0) shouldBe WorldLight.MOON
        WorldLight.sunColor(EMBER, made = 0, front = 0, frontLevel = 0.0) shouldBe WorldLight.FURNACE
    }

    "the sun leans toward the front lamp's colour by day as made, the moon only a quarter as much" {
        // the full lamp, white: by day 0.7 of the way, by night 0.175
        WorldLight.sunColor(DAY, made = 0, front = 0xffffff, frontLevel = 1.0) shouldBe Sun.mix(from = WorldLight.DAY_SUN, to = 0xffffff, share = 0.7)
        WorldLight.sunColor(NIGHT, made = 0, front = 0x000000, frontLevel = 1.0) shouldBe Sun.mix(from = WorldLight.MOON, to = 0, share = 0.175)
        // a lamp at no number leans nothing
        WorldLight.sunColor(DAY, made = 0, front = 0xffffff, frontLevel = Double.NaN) shouldBe WorldLight.DAY_SUN
    }

    "by day the front lamp is weaker, warmer and its shadows soft; by night and at ember at full, leaning a little" {
        WorldLight.frontScale(DAY) shouldBe near(0.5)
        WorldLight.frontScale(NIGHT) shouldBe near(1.0)
        WorldLight.frontScale(EMBER) shouldBe near(1.0)
        WorldLight.frontSoftness(DAY) shouldBe near(5.0)
        WorldLight.frontSoftness(NIGHT) shouldBe near(1.0)
        WorldLight.frontColor(DAY, made = 0xff1408) shouldBe Sun.mix(from = 0xff1408, to = WorldLight.DAY_FRONT, share = 0.5)
        WorldLight.frontColor(NIGHT, made = 0xff1408) shouldBe Sun.mix(from = 0xff1408, to = WorldLight.NIGHT_FRONT, share = 0.3)
        WorldLight.frontColor(EMBER, made = 0xff1408) shouldBe Sun.mix(from = 0xff1408, to = WorldLight.EMBER_FRONT, share = 0.25)
        WorldLight.sunDimming(DAY) shouldBe near(0.4)
        WorldLight.sunDimming(NIGHT) shouldBe near(1.0)
    }

    "the haze: warm and lit by day, cold and thinner by night, red smoke at ember" {
        val (dr, _, db) = WorldLight.hazeTint(DAY)
        val (nr, _, nb) = WorldLight.hazeTint(NIGHT)
        val (er, eg, eb) = WorldLight.hazeTint(EMBER)

        dr shouldBeGreaterThan db
        nb shouldBeGreaterThan nr
        er shouldBeGreaterThan 2 * eg
        er shouldBeGreaterThan 2 * eb
        WorldLight.hazeThickness(NIGHT) shouldBeLessThan WorldLight.hazeThickness(DAY)
        WorldLight.hazeThickness(EMBER) shouldBeGreaterThan WorldLight.hazeThickness(DAY)
    }

    "the lacquer: glossy and rich gold by day, a duller coat and pale cold gold by night, red gold at ember" {
        WorldLight.coatRoughness(DAY) shouldBe near(0.05)
        WorldLight.coatRoughness(NIGHT) shouldBe near(0.28)
        WorldLight.gold(NIGHT).let { (r, _, b) -> b shouldBeGreaterThan r }
        WorldLight.gold(EMBER).let { (r, g, _) -> r shouldBeGreaterThan 3 * g }
        WorldLight.roomSun(NIGHT).let { (r, g, b) -> (r + g + b) shouldBeLessThan 0.4 * (2.2 + 0.95 + 0.3) }
    }

    "the cold world: none by day and at dusk's start, all of it by night and at ember, smoothly between" {
        WorldLight.beyond(DAY) shouldBe near(0.0)
        WorldLight.beyond(WorldTime(on = 1.0, night = 0.35, ember = 0.0)) shouldBe near(0.0)
        WorldLight.beyond(WorldTime(on = 1.0, night = 0.6, ember = 0.0)) shouldBe (0.5 plusOrMinus 1e-9)
        WorldLight.beyond(NIGHT) shouldBe near(1.0)
        WorldLight.beyond(EMBER) shouldBe near(1.0)
        WorldLight.beyond(WorldTime(on = 0.5, night = 1.0, ember = 0.0)) shouldBe near(0.5)
    }

    "the ghosts: the front lamp and the fill give no light, the lamps behind a little, all in the colour's rim; no sun" {
        WorldLight.frontScale(GHOSTS) shouldBe 0.0
        WorldLight.fillScale(GHOSTS) shouldBe 0.0
        WorldLight.backScale(GHOSTS) shouldBe near(0.03)
        WorldLight.backLean(GHOSTS) shouldBe 1.0
        WorldLight.fillLean(GHOSTS) shouldBe 1.0
        WorldLight.lampTint(GHOSTS) shouldBe GhostLight.Cold.rim
        WorldLight.lampTint(GHOSTS.copy(ghostLight = GhostLight.Red)) shouldBe GhostLight.Red.rim
        WorldLight.sunStrength(GHOSTS) shouldBe 0.0
        WorldLight.wallLight(GHOSTS) shouldBe near(0.2)
        WorldLight.frontSoftness(GHOSTS) shouldBe 1.0
    }

    "the ghosts: the haze glows in the colour, the figures in its pale, the surface in its deep; the band mirrors little" {
        val red = GHOSTS.copy(ghostLight = GhostLight.Red)
        val (r, g, b) = GhostLight.Red.glow

        WorldLight.hazeBase(red) shouldBeNear Triple(WorldLight.GHOST_GLOW * r, WorldLight.GHOST_GLOW * g, WorldLight.GHOST_GLOW * b)
        WorldLight.hazeTint(red) shouldBe Triple(1.0, 1.0, 1.0)
        WorldLight.ghostDepth(red) shouldBe GhostLight.Red.depth
        WorldLight.roomLight(red) shouldBe near(0.35)
        WorldLight.roomSun(red) shouldBeNear Triple(WorldLight.GHOST_ROOM * r, WorldLight.GHOST_ROOM * g, WorldLight.GHOST_ROOM * b)
        WorldLight.roomLight(NIGHT) shouldBe 1.0
        WorldLight.roomLight(WorldTime.OFF) shouldBe 1.0
    }

    "the ghosts' figures are there all the time and as far as the time has gone over; none outside the ghosts" {
        WorldLight.ghostShare(GHOSTS) shouldBe 1.0
        WorldLight.ghostShare(GHOSTS.copy(ghosts = 0.25)) shouldBe 0.25
        WorldLight.ghostShare(GHOSTS.copy(on = 0.5)) shouldBe 0.5
        WorldLight.ghostShare(NIGHT) shouldBe 0.0
        WorldLight.ghostDepth(NIGHT) shouldBe Triple(0.0, 0.0, 0.0)
        // the windows open fully in the ghosts, also from the day, where the night opens none
        WorldLight.beyond(GHOSTS) shouldBe 1.0
        WorldLight.beyond(DAY.copy(ghosts = 1.0)) shouldBe 1.0
        WorldLight.beyond(DAY.copy(ghosts = 0.5)) shouldBe near(0.5)
        WorldLight.beyond(DAY) shouldBe 0.0
    }

    "in the ghosts the haze stays parted before the figures, but only part of the way: a veil of the glow stays" {
        WorldLight.ghostClearing(GHOSTS) shouldBe near(WorldLight.GHOST_CLEARING)
        WorldLight.ghostClearing(GHOSTS.copy(ghosts = 0.5)) shouldBe near(WorldLight.GHOST_CLEARING / 2)
        WorldLight.ghostClearing(NIGHT) shouldBe 0.0
    }

    "the turn into the ghosts is even: halfway, every value halfway between the night's and the ghosts'" {
        val half = NIGHT.copy(ghosts = 0.5)

        WorldLight.backScale(half) shouldBe near((0.8 + 0.03) / 2)
        WorldLight.sunStrength(half) shouldBe near(0.9 / 2)
        WorldLight.hazeThickness(half) shouldBe near((0.6 + 1.1) / 2)
        // night 1 to ghosts 5 halfway; ember 3 to ghosts 5 a quarter of the way
        WorldLight.blend(half, made = 9.0, day = 0.0, night = 1.0, ember = 3.0, ghosts = 5.0) shouldBe near(3.0)
        WorldLight.blend(EMBER.copy(ghosts = 0.25), made = 9.0, day = 0.0, night = 1.0, ember = 3.0, ghosts = 5.0) shouldBe
            near(3.5)
    }

    "values blend evenly from the day to the night to the ember, and from the stage as made by on" {
        val ends = { world: WorldTime, made: Double ->
            WorldLight.blend(world, made = made, day = 0.0, night = 1.0, ember = 3.0, ghosts = 5.0)
        }

        ends(WorldTime(on = 1.0, night = 0.5, ember = 0.0), 9.0) shouldBe near(0.5)
        ends(WorldTime(on = 1.0, night = 1.0, ember = 0.5), 9.0) shouldBe near(2.0)
        ends(WorldTime(on = 0.5, night = 0.0, ember = 0.0), 4.0) shouldBe near(2.0)
    }

    "the drift: day at 0 s, night at half the round, day again at its end; it rests at each end" {
        WorldLight.drift(t = 0.0) shouldBe near(0.0)
        WorldLight.drift(t = WorldLight.DRIFT_PERIOD / 2) shouldBe (1.0 plusOrMinus 1e-12)
        WorldLight.drift(t = WorldLight.DRIFT_PERIOD) shouldBe (0.0 plusOrMinus 1e-12)
        WorldLight.drift(t = WorldLight.DRIFT_PERIOD / 4) shouldBe (0.5 plusOrMinus 1e-12)
        // a tenth of the way from an end moves less than a plain cosine would: it rests there
        WorldLight.drift(t = WorldLight.DRIFT_PERIOD / 20) shouldBeLessThan 0.5 - 0.5 * cos(PI / 10)
        WorldLight.drift(t = 15.0, period = 30.0) shouldBe (1.0 plusOrMinus 1e-12)
    }

    "in the ghosts the front lamp creeps toward the band at a steady pace for a whole visit, and goes back as they fade" {
        val way = WorldLight.GHOST_APPROACH

        // coming: steadily, the whole way in a visit's length, never past it
        WorldLight.ghostCreep(from = 0.0, coming = true, dt = 1.0) shouldBe (way / WorldLight.GHOST_APPROACH_SECONDS plusOrMinus 1e-12)
        WorldLight.ghostCreep(from = 0.0, coming = true, dt = WorldLight.GHOST_APPROACH_SECONDS / 2) shouldBe (way / 2 plusOrMinus 1e-12)
        WorldLight.ghostCreep(from = way / 2, coming = true, dt = 1000.0) shouldBe way

        // going: back from its farthest over the stage's turn back, never behind where it stands
        WorldLight.ghostCreep(from = way, coming = false, dt = WorldLight.GHOST_RETREAT_SECONDS / 2) shouldBe (way / 2 plusOrMinus 1e-12)
        WorldLight.ghostCreep(from = way / 3, coming = false, dt = 1000.0) shouldBe 0.0
        WorldLight.ghostCreep(from = 0.0, coming = false, dt = 1.0) shouldBe 0.0

        // no time moves nothing; no place is the lamp's own
        WorldLight.ghostCreep(from = 1.0, coming = true, dt = 0.0) shouldBe 1.0
        WorldLight.ghostCreep(from = 1.0, coming = true, dt = Double.NaN) shouldBe 1.0
        WorldLight.ghostCreep(from = Double.NaN, coming = true, dt = 0.0) shouldBe 0.0
        WorldLight.ghostCreep(from = Double.NaN, coming = false, dt = 1.0) shouldBe 0.0
    }

    "a main lamp's mood has a set of colours for each time of day, and its own on the stage as made" {
        val lamp = MoodLamp(color = 0x102030, offset = Triple(0.0, 0.0, 0.0), day = 0xff0000, twilight = 0x00ff00, night = 0x0000ff)

        WorldLight.moodColor(WorldTime.OFF, lamp) shouldBe 0x102030
        WorldLight.moodColor(WorldTime(on = 1.0, night = 0.0, ember = 0.0), lamp) shouldBe 0xff0000
        WorldLight.moodColor(WorldTime(on = 1.0, night = 0.5, ember = 0.0), lamp) shouldBe 0x00ff00
        WorldLight.moodColor(WorldTime(on = 1.0, night = 1.0, ember = 0.0), lamp) shouldBe 0x0000ff
        // between two of them, a mix of just those two
        WorldLight.moodColor(WorldTime(on = 1.0, night = 0.25, ember = 0.0), lamp) shouldBe 0x808000
        WorldLight.moodColor(WorldTime(on = 1.0, night = 0.75, ember = 0.0), lamp) shouldBe 0x008080
        // at ember the twilight's again; half on, half the stage's own
        WorldLight.moodColor(WorldTime(on = 1.0, night = 1.0, ember = 1.0), lamp) shouldBe 0x00ff00
        WorldLight.moodColor(WorldTime(on = 0.5, night = 0.0, ember = 0.0), lamp) shouldBe 0x881018
        // what is no number: the day, or the stage as made
        WorldLight.moodColor(WorldTime(on = 1.0, night = Double.NaN, ember = 0.0), lamp) shouldBe 0xff0000
        WorldLight.moodColor(WorldTime(on = Double.NaN, night = 1.0, ember = 0.0), lamp) shouldBe 0x102030
    }

    "the lamp as shown follows its creep softly, and eases into the way back" {
        // steady creep: it follows, a little behind, and arrives
        var shown = 0.0

        repeat(500) { shown = WorldLight.ghostEase(from = shown, to = 2.0, dt = 0.02) }
        shown shouldBe (2.0 plusOrMinus 1e-3)

        // the creep turns round and goes back at its pace: the shown lamp starts slowly and then follows
        var creep = 2.0
        val steps = mutableListOf<Double>()

        repeat(100) {
            creep = WorldLight.ghostCreep(from = creep, coming = false, dt = 0.02)

            val next = WorldLight.ghostEase(from = shown, to = creep, dt = 0.02)

            steps += shown - next
            shown = next
        }

        steps.first() shouldBeLessThan steps.last() / 10
        steps.zipWithNext().all { (a, b) -> b >= a - 1e-12 } shouldBe true
        // no time, or no number: where it was
        WorldLight.ghostEase(from = 1.0, to = 2.0, dt = 0.0) shouldBe 1.0
        WorldLight.ghostEase(from = 1.0, to = Double.NaN, dt = 0.02) shouldBe 1.0
        WorldLight.ghostEase(from = Double.NaN, to = 2.0, dt = 0.0) shouldBe 0.0
    }

    "the drift rests at dusk and dawn too, half way between the day and the night" {
        val period = WorldLight.DRIFT_PERIOD
        val dusk = period / 4

        fun pace(t: Double): Double = abs(WorldLight.drift(t = t + 0.5) - WorldLight.drift(t = t - 0.5))

        WorldLight.drift(t = dusk) shouldBe (0.5 plusOrMinus 1e-12)
        // slower at dusk than on the way to it and on the way on from it
        pace(dusk) shouldBeLessThan pace(dusk - period / 12) / 3
        pace(dusk) shouldBeLessThan pace(dusk + period / 12) / 3
        pace(3 * dusk) shouldBeLessThan pace(3 * dusk - period / 12) / 3
        WorldLight.drift(t = Double.POSITIVE_INFINITY) shouldBe 0.0
    }

    "the front lamp's cone opens as it creeps, so it covers the surface as before and one piece more at the end" {
        // a lamp 8 m before the band, the surface 10 m behind it, a cone of 0.6
        fun covered(creep: Double, angle: Double): Double = (8.0 - creep + 10.0) * tan(angle)

        val made = covered(creep = 0.0, angle = 0.6)

        WorldLight.ghostCone(creep = 0.0, lamp = 8.0, wall = -10.0, angle = 0.6, wider = 3.0) shouldBe 0.6

        val half = WorldLight.GHOST_APPROACH / 2
        val all = WorldLight.GHOST_APPROACH

        covered(creep = half, angle = WorldLight.ghostCone(creep = half, lamp = 8.0, wall = -10.0, angle = 0.6, wider = 3.0)) shouldBe
            (made + 1.5 plusOrMinus 1e-9)
        covered(creep = all, angle = WorldLight.ghostCone(creep = all, lamp = 8.0, wall = -10.0, angle = 0.6, wider = 3.0)) shouldBe
            (made + 3.0 plusOrMinus 1e-9)
        // what is no number, or a lamp behind the surface, leaves the cone as made
        WorldLight.ghostCone(creep = Double.NaN, lamp = 8.0, wall = -10.0, angle = 0.6, wider = 3.0) shouldBe 0.6
        WorldLight.ghostCone(creep = 19.0, lamp = 8.0, wall = -10.0, angle = 0.6, wider = 3.0) shouldBe 0.6
        WorldLight.ghostCone(creep = 1.0, lamp = 8.0, wall = -10.0, angle = 0.6, wider = Double.NaN) shouldBe 0.6
    }

    "the camera goes back as far as keeps the ghosts their size in the picture" {
        // a lamp 8 m before the band, the surface 10 m behind it, the camera 10 m before it
        fun shadowSeen(creep: Double, pull: Double): Double = ((8.0 - creep + 10.0) / (8.0 - creep)) / (10.0 + pull + 10.0)

        WorldLight.ghostPull(creep = 0.0, lamp = 8.0, wall = -10.0, band = 0.0, camera = 10.0) shouldBe 0.0

        for (creep in listOf(0.5, 2.0, 3.0)) {
            val pull = WorldLight.ghostPull(creep = creep, lamp = 8.0, wall = -10.0, band = 0.0, camera = 10.0)

            shadowSeen(creep = creep, pull = pull) shouldBe (shadowSeen(creep = 0.0, pull = 0.0) plusOrMinus 1e-12)
        }

        // by hand: the lamp 4 m nearer, the shadow is 3.5 over 2.25 as large, the camera's 20 m become 31.1
        WorldLight.ghostPull(creep = 4.0, lamp = 8.0, wall = -10.0, band = 0.0, camera = 10.0) shouldBe (20.0 * (3.5 / 2.25 - 1) plusOrMinus 1e-9)
    }

    "the camera goes back only part of that way, so the ghosts grow on the wall while the band still shrinks" {
        fun shadowSeen(creep: Double, pull: Double): Double = ((8.0 - creep + 10.0) / (8.0 - creep)) / (10.0 + pull + 10.0)
        fun bandSeen(pull: Double): Double = 1.0 / (10.0 + pull)

        (WorldLight.GHOST_PULL_SHARE > 0.0 && WorldLight.GHOST_PULL_SHARE < 1.0) shouldBe true

        var shadow = shadowSeen(creep = 0.0, pull = 0.0)
        var band = bandSeen(pull = 0.0)

        for (creep in listOf(0.5, 1.0, 2.0, 3.0)) {
            val pull = WorldLight.GHOST_PULL_SHARE * WorldLight.ghostPull(creep = creep, lamp = 8.0, wall = -10.0, band = 0.0, camera = 10.0)

            (shadowSeen(creep = creep, pull = pull) > shadow) shouldBe true
            (bandSeen(pull = pull) < band) shouldBe true
            shadow = shadowSeen(creep = creep, pull = pull)
            band = bandSeen(pull = pull)
        }
    }

    "no camera moves for what is no number, or for a lamp that has passed the band" {
        WorldLight.ghostPull(creep = Double.NaN, lamp = 8.0, wall = -10.0, band = 0.0, camera = 10.0) shouldBe 0.0
        WorldLight.ghostPull(creep = -1.0, lamp = 8.0, wall = -10.0, band = 0.0, camera = 10.0) shouldBe 0.0
        WorldLight.ghostPull(creep = 9.0, lamp = 8.0, wall = -10.0, band = 0.0, camera = 10.0) shouldBe 0.0
    }

    "in the glow the stage is almost dark: sun, front lamp and fill give nothing, a trace is left behind for the highlights" {
        val night = WorldTime(on = 1.0, night = 1.0, ember = 0.0)
        val glow = night.copy(glow = 1.0)

        WorldLight.glowShare(night) shouldBe 0.0
        WorldLight.glowShare(glow) shouldBe 1.0
        // (the time of day off: the stage as made, whatever the glow says)
        WorldLight.glowShare(glow.copy(on = 0.0)) shouldBe 0.0
        WorldLight.glowShare(glow.copy(glow = Double.NaN)) shouldBe 0.0

        WorldLight.sunStrength(glow) shouldBe near(0.0)
        WorldLight.frontScale(glow) shouldBe near(0.0)
        WorldLight.fillScale(glow) shouldBe near(0.0)
        WorldLight.backScale(glow) shouldBe near(WorldLight.GLOW_BACK * WorldLight.backScale(night))
        WorldLight.wallLight(glow) shouldBe near(WorldLight.GLOW_WALL * WorldLight.wallLight(night))
        WorldLight.roomLight(glow) shouldBe near(WorldLight.GLOW_ROOM * WorldLight.roomLight(night))
        WorldLight.ambientScale(glow) shouldBe near(WorldLight.GLOW_AMBIENT)
        WorldLight.ambientScale(night) shouldBe near(1.0)
        WorldLight.hazeTint(glow).first shouldBe near(WorldLight.GLOW_HAZE * WorldLight.hazeTint(night).first)
        // the band's shadows are no windows on the wall there: they would read as the front lamp being on
        WorldLight.beyond(night) shouldBe near(1.0)
        WorldLight.beyond(glow) shouldBe near(0.0)

        // half way there, half of what goes is gone
        WorldLight.frontScale(night.copy(glow = 0.5)) shouldBe near(0.5 * WorldLight.frontScale(night))
        WorldLight.backScale(night.copy(glow = 0.5)) shouldBe near((1 - 0.5 * (1 - WorldLight.GLOW_BACK)) * WorldLight.backScale(night))
    }

    "the glow is a world of its own: the night, gone dark; it comes and goes at the turn's pace" {
        WorldLook.Glow.target(t = 10.0) shouldBe WorldTime(on = 1.0, night = 1.0, ember = 0.0, glow = 1.0)
        WorldLook.entries.filter { it != WorldLook.Glow }.forEach { look ->
            look.target(t = 10.0).glow shouldBe 0.0
        }

        val fade = WorldFade(start = WorldTime(on = 1.0, night = 1.0, ember = 0.0))

        fade.follow(target = WorldLook.Glow.target(t = 0.0), dt = 1.5).glow shouldBe 0.5
        fade.follow(target = WorldLook.Night.target(t = 0.0), dt = 0.75).glow shouldBe 0.25
    }

    "the drift at no time is the day; at no period, or none above 0, the period as made" {
        WorldLight.drift(t = Double.NaN) shouldBe near(0.0)
        WorldLight.drift(t = 60.0, period = Double.NaN) shouldBe WorldLight.drift(t = 60.0)
        WorldLight.drift(t = 60.0, period = 0.0) shouldBe WorldLight.drift(t = 60.0)
        WorldLight.drift(t = 60.0, period = Double.POSITIVE_INFINITY) shouldBe WorldLight.drift(t = 60.0)
    }

    "while the dark shadows show nobody walks nearer the front lamp than its room; in the ghosts they may pass it" {
        // (the maintainer, 2026-12-17: "the ghosts is fine and we keep the movement of the 'shadow-lamp' ... But for
        // the shadows she should not step over that shadow-lamp")
        // the lamp at rest, at 10.5: the limit at 8.7, beyond every walk (hers ends at about 8.1)
        WorldLight.shadowReach(lamp = 10.5, ghosts = 0.0) shouldBe (8.7 plusOrMinus 1e-12)
        // the ghosts gone and the lamp still where it crept to, at 7.5: she comes no nearer than 5.7
        WorldLight.shadowReach(lamp = 7.5, ghosts = 0.0) shouldBe (5.7 plusOrMinus 1e-12)
        // in the ghosts, the lamp crept all its way: the limit lies where the lamp stands at rest, beyond every walk
        WorldLight.shadowReach(lamp = 7.5, ghosts = 1.0) shouldBe (10.5 plusOrMinus 1e-12)
        // between them it comes down evenly, never by a jump: half way, half the lift
        WorldLight.shadowReach(lamp = 7.5, ghosts = 0.5) shouldBe (5.7 + 2.4 plusOrMinus 1e-12)
        // no number is no limit
        WorldLight.shadowReach(lamp = Double.NaN, ghosts = 0.0) shouldBe Double.POSITIVE_INFINITY
        WorldLight.shadowReach(lamp = 7.5, ghosts = Double.NaN) shouldBe Double.POSITIVE_INFINITY
    }

    "where the lamp's creep and its ease come to rest: settling puts it there, coming or going (KLANG-00542)" {
        listOf(true, false).forEach { coming ->
            var creep = if (coming) 0.0 else WorldLight.GHOST_APPROACH
            var shown = creep

            repeat(5000) {
                creep = WorldLight.ghostCreep(from = creep, coming = coming, dt = 0.02)
                shown = WorldLight.ghostEase(from = shown, to = creep, dt = 0.02)
            }

            WorldLight.ghostRest(coming) shouldBe creep
            WorldLight.ghostRest(coming) shouldBe (shown plusOrMinus 1e-9)
        }
    }
})
