#!/bin/sh
# Compiles and runs the headless tests on any machine with a JDK. No Android SDK needed.
set -e
cd "$(dirname "$0")/.."
OUT=$(mktemp -d)
javac -nowarn -Xlint:-options --release 8 -d "$OUT" tools/gl/GLES30.java \
  app/src/main/java/io/github/lionblaze55/cobaltwing/core/*.java app/src/main/java/io/github/lionblaze55/cobaltwing/render/*.java \
  app/src/main/java/io/github/lionblaze55/cobaltwing/game/*.java tools/SimTest.java tools/NetTest.java tools/ShotRec.java tools/SmoothTest.java tools/MusicDemo.java tools/SoundDemo.java tools/ControlTest.java tools/HullTest.java
java -cp "$OUT" SimTest
java -cp "$OUT" NetTest
java -cp "$OUT" SmoothTest
java -cp "$OUT" ControlTest
java -cp "$OUT" io.github.lionblaze55.cobaltwing.render.HullTest
