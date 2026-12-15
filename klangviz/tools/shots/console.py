#!/usr/bin/env python3
# Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
# SPDX-License-Identifier: AGPL-3.0-or-later
"""app-shot with the browser's console kept: Chrome logs to stderr, written to the file CONSOLE names.

shots.py runs app-shot through this, so every round of stills also reads the console: no spec compiles the shaders,
and a broken one draws nothing but the sky (docs/tasks/_incidents.md, 2026-12-15). app_shot.py itself stays as it is.
Usage: CONSOLE=<log file> console.py <plan.json>
"""
import os
import subprocess
import sys

sys.path.insert(0, os.path.join(os.path.dirname(__file__), "..", "..", "..", "console", "tools", "app-shot"))

import app_shot  # noqa: E402

_popen = subprocess.Popen


def _logged(command, **kwargs):
    if "--headless=new" in command:
        command = [*command[:-1], "--enable-logging=stderr", "--v=0", command[-1]]
        kwargs["stderr"] = open(os.environ["CONSOLE"], "w")

    return _popen(command, **kwargs)


# (this replaces subprocess.Popen for the whole process, which only runs app_shot: it calls Popen with a list and
# keyword arguments, and its GPU lock runs this file again, so the patch holds there too)
app_shot.subprocess.Popen = _logged

if __name__ == "__main__":
    app_shot.main()
