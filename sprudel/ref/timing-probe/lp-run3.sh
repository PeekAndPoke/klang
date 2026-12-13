#!/usr/bin/env bash
# Inside ONE lock call: run.sh <label> [tests] [songs] [probe]: digests, the onset probe and the song dump on this tree.
cd /opt/dev/peekandpoke/klang-exp-finer-t
export JAVA_HOME=/opt/dev/sdkman/candidates/java/21.0.12-amzn
L=$1; shift
for what in "$@"; do case $what in
tests)
  python3 console/tools/test-digest/test_digest.py run --root . --own-package io.peekandpoke.klang -- taskset -c 0-7 nice -n 19 ionice -c3 ./gradlew --no-daemon -Pkotlin.incremental=false -Pkotlin.incremental.js.ir=false -Pkotlin.incremental.js.klib=false -Pkotlin.incremental.js=false :sprudel:jvmTest :common:jvmTest --rerun --continue > tmp/ft/digest-$L.txt 2>&1; echo "jvm rc=$?"
  python3 console/tools/test-digest/test_digest.py run --root . --own-package io.peekandpoke.klang -- taskset -c 0-7 nice -n 19 ionice -c3 ./gradlew --no-daemon -Pkotlin.incremental=false -Pkotlin.incremental.js.ir=false -Pkotlin.incremental.js.klib=false -Pkotlin.incremental.js=false :sprudel:jsBrowserTest :common:jsBrowserTest --rerun --continue > tmp/ft/digest-js-$L.txt 2>&1; echo "js rc=$?" ;;
probe)
  cp tmp/ft/probe/ProbeSpec.kt sprudel/src/jvmTest/kotlin/ProbeSpec.kt
  rm -f tmp/ft/probe-run.txt
  taskset -c 0-7 nice -n 19 ionice -c3 ./gradlew --no-daemon -Pkotlin.incremental=false -Pkotlin.incremental.js.ir=false -Pkotlin.incremental.js.klib=false -Pkotlin.incremental.js=false :sprudel:jvmTest --tests io.peekandpoke.klang.sprudel.ProbeSpec --rerun -q > tmp/ft/gradle-probe-$L.log 2>&1; echo "probe rc=$?"
  rm -f sprudel/src/jvmTest/kotlin/ProbeSpec.kt
  mv tmp/ft/probe-run.txt tmp/ft/probe-$L.txt
  grep -o 'testcase name="[^"]*" classname="[^"]*" time="[^"]*"' .build-claude/sprudel/test-results/jvmTest/TEST-io.peekandpoke.klang.sprudel.ProbeSpec.xml >> tmp/ft/ptime-$L.txt ;;
ptime)
  cp tmp/ft/probe/ProbeSpec.kt sprudel/src/jvmTest/kotlin/ProbeSpec.kt
  for r in 1 2 3 4 5; do
    rm -f tmp/ft/probe-run.txt
    taskset -c 0-7 nice -n 19 ionice -c3 ./gradlew --no-daemon -Pkotlin.incremental=false -Pkotlin.incremental.js.ir=false -Pkotlin.incremental.js.klib=false -Pkotlin.incremental.js=false :sprudel:jvmTest --tests io.peekandpoke.klang.sprudel.ProbeSpec --rerun -q > tmp/ft/gradle-ptime-$L.log 2>&1; echo "ptime $r rc=$?"
    grep -o 'testcase name="[^"]*" classname="[^"]*" time="[^"]*"' .build-claude/sprudel/test-results/jvmTest/TEST-io.peekandpoke.klang.sprudel.ProbeSpec.xml >> tmp/ft/ptime-$L.txt
  done
  rm -f sprudel/src/jvmTest/kotlin/ProbeSpec.kt tmp/ft/probe-run.txt ;;
probe23)
  cp tmp/ft/probe23/ProbeSpec.kt sprudel/src/jvmTest/kotlin/ProbeSpec.kt
  rm -f tmp/ft/probe23-run.txt
  taskset -c 0-7 nice -n 19 ionice -c3 ./gradlew --no-daemon -Pkotlin.incremental=false -Pkotlin.incremental.js.ir=false -Pkotlin.incremental.js.klib=false -Pkotlin.incremental.js=false :sprudel:jvmTest --tests io.peekandpoke.klang.sprudel.ProbeSpec --rerun -q > tmp/ft/gradle-probe23-$L.log 2>&1; echo "probe23 rc=$?"
  rm -f sprudel/src/jvmTest/kotlin/ProbeSpec.kt
  mv tmp/ft/probe23-run.txt tmp/ft/probe23-$L.txt ;;
spec)
  python3 console/tools/test-digest/test_digest.py run --root . --own-package io.peekandpoke.klang -- taskset -c 0-7 nice -n 19 ionice -c3 ./gradlew --no-daemon -Pkotlin.incremental=false -Pkotlin.incremental.js.ir=false -Pkotlin.incremental.js.klib=false -Pkotlin.incremental.js=false :sprudel:jvmTest --tests io.peekandpoke.klang.sprudel.pattern.TickRoundingOnsetSpec --rerun --continue > tmp/ft/spec-$L.txt 2>&1; echo "spec jvm rc=$?"
  python3 console/tools/test-digest/test_digest.py run --root . --own-package io.peekandpoke.klang -- taskset -c 0-7 nice -n 19 ionice -c3 ./gradlew --no-daemon -Pkotlin.incremental=false -Pkotlin.incremental.js.ir=false -Pkotlin.incremental.js.klib=false -Pkotlin.incremental.js=false :sprudel:jsBrowserTest --tests io.peekandpoke.klang.sprudel.pattern.TickRoundingOnsetSpec --rerun --continue > tmp/ft/spec-js-$L.txt 2>&1; echo "spec js rc=$?" ;;
songs)
  cp tmp/ft/SongOnsetProbeSpec.kt apps/studio/src/jvmTest/kotlin/SongOnsetProbeSpec.kt
  taskset -c 0-7 nice -n 19 ionice -c3 ./gradlew --no-daemon -Pkotlin.incremental=false -Pkotlin.incremental.js.ir=false -Pkotlin.incremental.js.klib=false -Pkotlin.incremental.js=false :apps:studio:jvmTest --tests io.peekandpoke.klang.studio.SongOnsetProbeSpec --rerun -q > tmp/ft/gradle-songs-$L.log 2>&1; echo "songs rc=$?"
  rm -f apps/studio/src/jvmTest/kotlin/SongOnsetProbeSpec.kt
  mv tmp/ft/songs-run.txt tmp/ft/songs-$L.txt ;;
esac; done
git status --short | grep -v "^ M\|^??" ; [ -e sprudel/src/jvmTest/kotlin/ProbeSpec.kt ] || [ -e apps/studio/src/jvmTest/kotlin/SongOnsetProbeSpec.kt ] && echo "PROBE LEFT" || echo "probes-removed"
