#!/bin/sh
# Runs the headless tests, on any computer with a JDK. No Android SDK needed.
set -e
cd "$(dirname "$0")/.."
for test in Leftovers HullTest SimTest SmoothTest ControlTest; do
  sh tools/run.sh $test
done
# This one plays over a real connection in real time, so a very busy computer can trip it. A real fault fails twice.
sh tools/run.sh NetTest || sh tools/run.sh NetTest
