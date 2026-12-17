/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.notstrom

import io.peekandpoke.kraft.routing.RootRouterBuilder
import io.peekandpoke.kraft.routing.Route1
import io.peekandpoke.kraft.routing.Static
import kotlinx.browser.window

/**
 * Notstrom's pages, by path (Kraft's router with the path strategy, as the studio's `Nav`). The start screen is the root; the
 * pages for working on the band live under [DEV_BASE] (the maintainer, 2026-11-27: "a dedicated route for dev things
 * like the hands, maybe /dev/hands"). The address's switches (`?seed=7`, `?dev`) stay switches: they change how a page
 * looks, not which page it is.
 *
 * Every path that is no file is answered with the page (`index.html`): by the site's `.htaccess`, and by the dev
 * server's history fallback.
 */
object Nav {
    /** The start screen and the tests ([NotstromApp]); the show itself has a path of its own ([show]). */
    val start = Static("/")

    /**
     * The show itself ([NotstromApp] opened on it, the maintainer, 2026-12-11): the start screen hands over to it.
     * Linked straight to or reloaded, it shows the start screen, as the sound may only start in a click.
     */
    val show = Static("/show")

    /**
     * The page "Meet the band" ([NotstromApp] opened on it): the band one by one, no sound; from the start screen's
     * button, or linked straight to.
     */
    val band = Static("/band")

    /** The merch page, pretend for now ([MerchPage]): opened by "Buy Merch" on the start screen. */
    val merch = Static("/merch")

    /** The team's page ([TeamPage]): who is behind the band, and the open positions; from the start screen's link. */
    val team = Static("/meet-the-team")

    /** The pages for working on the band, all under one base. */
    const val DEV_BASE = "/dev"

    /** The index of the dev pages and the show's switches ([DevIndexPage]). */
    val devIndex = Static(DEV_BASE)

    /** The same index with a slash at the end (`/dev/`): the router matches whole paths only. */
    val devIndexSlash = Static("$DEV_BASE/")

    /** The hands' page ([HandsPage], KLANG-00495), both hands relaxed. */
    val devHands = Static("$DEV_BASE/hands")

    /** The hands' page with both hands in a preset (`/dev/hands/fist`; another word: relaxed, [handsPreset]). */
    val devHandsIn = Route1("$DEV_BASE/hands/{preset}")

    /** The guitar hand's page ([GuitarHandPage], KLANG-00495): a neck and the left hand playing a part. */
    val devGuitarHand = Static("$DEV_BASE/guitar-hand")

    /** The walk's page ([WalkPage], KLANG-00500): one member walking round, the feet held on the floor. */
    val devWalk = Static("$DEV_BASE/walk")
}

/** Mounts [Nav]'s pages; any other path shows the start screen. */
fun RootRouterBuilder.mountNav() {
    mount(Nav.start) { NotstromApp(query = window.location.search) }
    mount(Nav.show) { NotstromApp(query = window.location.search, show = true) }
    mount(Nav.band) { NotstromApp(query = window.location.search, meet = true) }
    mount(Nav.merch) { MerchPage() }
    mount(Nav.team) { TeamPage() }

    mount(Nav.devIndex) { DevIndexPage() }
    mount(Nav.devIndexSlash) { DevIndexPage() }
    mount(Nav.devHands) { HandsPage(preset = null) }
    mount(Nav.devHandsIn) { HandsPage(preset = handsPreset(it["preset"])) }
    mount(Nav.devGuitarHand) { GuitarHandPage() }
    mount(Nav.devWalk) { WalkPage() }

    catchAll { NotstromApp(query = window.location.search) }
}
