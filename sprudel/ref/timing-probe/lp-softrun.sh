#!/usr/bin/env bash
# soft spec on the current sources (label $1), then on main's sources (5190136a3) labelled main, then back
cd /opt/dev/peekandpoke/klang-exp-finer-t
export JAVA_HOME=/opt/dev/sdkman/candidates/java/21.0.12-amzn
run() {
  taskset -c 0-7 nice -n 19 ionice -c3 ./gradlew --no-daemon :sprudel:jvmTest --tests io.peekandpoke.klang.sprudel.pattern.TickRoundingOnsetSpec --rerun -q > tmp/ft/soft-gradle-$1.log 2>&1; echo "soft $1 rc=$?"
  python3 tmp/ft/fails.py .build-claude/sprudel/test-results/jvmTest > tmp/ft/soft-$1.txt
  cp .build-claude/sprudel/test-results/jvmTest/TEST-io.peekandpoke.klang.sprudel.pattern.TickRoundingOnsetSpec.xml tmp/ft/soft-$1.xml
}
run $1
if [ "$2" = "withmain" ]; then
  git diff --name-only 5190136a3 HEAD -- '*/src/commonMain/*' > tmp/ft/mainfiles.txt
  mkdir -p tmp/ft/cur-snap
  while read f; do mkdir -p tmp/ft/cur-snap/$(dirname $f); cp $f tmp/ft/cur-snap/$f; git show 5190136a3:$f > $f; done < tmp/ft/mainfiles.txt
  run main
  while read f; do cp tmp/ft/cur-snap/$f $f; done < tmp/ft/mainfiles.txt
fi
git status --short | grep -v '^??'
