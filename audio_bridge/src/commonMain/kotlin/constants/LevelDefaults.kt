/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.audio_bridge.constants

/**
 * The attack of a chain's `Kat.level()` follower, in seconds (KLANG-00497, the maintainer's redesign of 2026-11-29):
 * the time it covers 63 percent of a rise of the loudness it reads (the engine's one smoother law,
 * `timeConstantCoeff`). Fast, so a noise that goes with the notes opens with a note's onset.
 */
const val LEVEL_ATTACK_SECONDS_DEFAULT: Double = 0.005

/**
 * The release of a chain's `Kat.level()` follower, in seconds: the time it covers 63 percent of a fall. A quarter of
 * a second, so a noise that goes with the notes stays through a short gap between them and fades after the last.
 */
const val LEVEL_RELEASE_SECONDS_DEFAULT: Double = 0.25
