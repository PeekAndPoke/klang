#!/bin/bash
# Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
# SPDX-License-Identifier: AGPL-3.0-or-later
# Stills of the live act, under the render rules (CLAUDE.md, 2026-12-12, GPU 2026-12-13): on the graphics card under
# Mission Control's GPU lock (app-shot takes it; WEBGL=soft for software), the lowest priority, at most half the cores.
#
# Usage: shoot.sh <absolute out dir> <land>...     (a land: space, sea, wall, forest, ...; the vista= switch)
# Env:   CAMS=wide,reverse   only these of the named cameras (see shots.py)
#        CAMQ='cam=x,y,z&at=x,y,z'   one camera of your own instead
#        EXTRA='&front=1'    more switches on every url
#        WAITS=28,40         seconds after "Start the show" (one shot per wait)
#        WORLD=twilight      the world= switch
# Needs the built app: ./gradlew :apps:notstrom:jsBrowserDistribution (through console/with-build-lock.sh). Never build
# while shots run.
exec taskset -c 0-$(( $(nproc) / 2 - 1 )) nice -n 19 ionice -c3 python3 "$(dirname "$0")/shots.py" "$@"
