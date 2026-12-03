#!/usr/bin/env bash
# Compiles sources and runs the smoke tests. Requires JDK 17+.
set -e
rm -rf out out-test && mkdir out out-test
javac -d out $(find src/main -name '*.java')
javac -cp out -d out-test $(find src/test -name '*.java')
java -cp out:out-test com.edimonitor.SmokeTests
