#!/usr/bin/env bash
# under the same low priority conditions: ptime for main's T and for V17, then V323 back
cd /opt/dev/peekandpoke/klang-exp-finer-t
F=common/src/commonMain/kotlin/math/CycleTime.kt
git show 1d64f719d:$F > $F; tmp/ft/lp-run3.sh mainLP ptime
git show 2c9a707b2:$F > $F; tmp/ft/lp-run3.sh V17LP ptime
git show HEAD:$F > $F
git status --short | grep -v '^??'
