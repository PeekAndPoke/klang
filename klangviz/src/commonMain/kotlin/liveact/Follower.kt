/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

/**
 * A part of the show that keeps state and eases toward a target frame by frame (KLANG-00542): the time of day, the
 * scenery and its fog, a fade. Its `follow` takes the frame's targets, `dt` and `settle` (a [ShowStep]'s); the targets
 * differ from follower to follower, so there is no common method, only this contract:
 * - it steps by the show's time ([ShowStep.dt]), never by the page's clock, so it stands while the show stands;
 * - on a settling frame ([ShowStep.settle]) it forgets the way it came and stands where stepping toward this frame's
 *   targets would come to rest at last: what a page opened at this moment shows once it has stood a while;
 * - where it takes its own first frame where it belongs at once (one made in the middle of a show), that first frame
 *   is a settle too: one way to come to rest, not two.
 */
interface Follower
