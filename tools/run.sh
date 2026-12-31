#!/bin/sh
# Compiles the game for a computer and runs one of its tools. All it needs is a JDK, 21 or newer.
#   sh tools/run.sh SimTest
#   sh tools/run.sh ShotRec /tmp/frames site
#   JAVA_OPTS="-Dw=960 -Dh=800" sh tools/run.sh ShotRec /tmp/frames audit
# With no name it only compiles. The classes go to build/tools and are made again when something changed.
set -e
root=$(cd "$(dirname "$0")/.." && pwd)
out=$root/build/tools
game=$root/app/src/main/java/io/github/lionblaze55/cobaltwing
if [ -z "$(find "$out/done" 2>/dev/null)" ] || [ -n "$(find "$root/app/src/main" "$root/tools" -newer "$out/done" -type f)" ]; then
  rm -rf "${out:?}"
  mkdir -p "$out"
  # Everything but the android package, which only makes sense on a phone. GLES30 stands in for the phone's graphics.
  javac -nowarn --release 21 -d "$out" "$root/tools/gl/GLES30.java" \
    $(find "$game/content" "$game/core" "$game/net" "$game/sound" "$game/render" "$game/game" "$root/tools" -name '*.java' ! -path '*/gl/*')
  cp -r "$root/app/src/main/resources/." "$out"
  java -cp "$out" io.github.lionblaze55.cobaltwing.sound.MakeSounds "$out"
  touch "$out/done"
fi
[ $# -gt 0 ] || exit 0
name=$1
shift
class=$(cd "$out" && find . -name "$name.class" | head -1 | sed 's#^\./##; s#\.class$##; s#/#.#g')
[ -n "$class" ] || { echo "There is no tool called $name." >&2; exit 1; }
exec java ${JAVA_OPTS:-} -cp "$out" "$class" "$@"
