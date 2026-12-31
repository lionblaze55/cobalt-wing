#!/bin/sh
# Runs the headless tests, on any computer with a JDK. No Android SDK needed.
set -e
cd "$(dirname "$0")/.."
for test in Leftovers HullTest SimTest NetTest SmoothTest ControlTest; do
  sh tools/run.sh $test
done
