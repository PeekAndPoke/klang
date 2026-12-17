/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.notstrom

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class TeamSpec : StringSpec({

    "six cards, two full rows of three: the one who is here first, then the open positions" {
        TEAM.size % 3 shouldBe 0
        TEAM.map { it.open } shouldBe listOf(false, true, true, true, true, true)
        TEAM.map { it.name }.distinct().size shouldBe TEAM.size
    }
})
