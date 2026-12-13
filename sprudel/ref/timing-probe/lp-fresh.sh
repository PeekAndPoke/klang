#!/usr/bin/env bash
# after the crash: rebuild every compile output the measurement uses, non-incremental, all tasks rerun
cd /opt/dev/peekandpoke/klang-exp-finer-t
export JAVA_HOME=/opt/dev/sdkman/candidates/java/21.0.12-amzn
taskset -c 0-7 nice -n 19 ionice -c3 ./gradlew --no-daemon -Pkotlin.incremental=false -Pkotlin.incremental.js.ir=false -Pkotlin.incremental.js.klib=false -Pkotlin.incremental.js=false --rerun-tasks -q \
  :common:jvmTestClasses :sprudel:jvmTestClasses :sprudel:compileTestDevelopmentExecutableKotlinJs :common:compileTestDevelopmentExecutableKotlinJs :apps:studio:jvmTestClasses > tmp/ft/fresh-$1.log 2>&1; echo "fresh rc=$?"
