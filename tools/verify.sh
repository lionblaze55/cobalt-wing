#!/bin/sh
# Runs the headless tests, on any computer with a JDK. No Android SDK needed.
set -e
for test in SimTest NetTest SmoothTest ControlTest HullTest; do
  sh "$(dirname "$0")/run.sh" $test
done
