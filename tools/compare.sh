#!/bin/sh
# Shows whether the game still plays, sounds and looks the way it did in an earlier version. For after tidying up, when
# nothing should have changed.
#   sh tools/compare.sh           # against the last commit
#   sh tools/compare.sh v0.17.0   # against a tag, a branch or any commit
# It needs a JDK and takes about three minutes. What it compares:
#   - tools/Trace.java: the course of 200 matches, the music, and the sound of five flights
#   - tools/ShotRec.java: everything the game draws on each of its screens, as graphics calls
# The tools of this version are used for both, so the old one can't be from before a change that they need.
set -e
root=$(cd "$(dirname "$0")/.." && pwd)
work=$root/build/compare
rm -rf "${work:?}"
mkdir -p "$work/old"
git -C "$root" archive "${1:-HEAD}" app/src/main | tar -x -C "$work/old"
cp -r "$root/tools" "$work/old/tools"
for side in old new; do
  tree=$root
  [ $side = new ] || tree=$work/old
  sh "$tree/tools/run.sh" Trace >"$work/$side.txt"
  mkdir -p "$work/$side-screens"
  sh "$tree/tools/run.sh" ShotRec "$work/$side-screens" audit >/dev/null
done
same=yes
if ! diff "$work/old.txt" "$work/new.txt" >"$work/play.diff"; then
  same=no
  echo "These play or sound different:"
  sed -n 's/^> \(.*\) [0-9a-f]*$/  \1/p' "$work/play.diff"
fi
for f in "$work/old-screens"/*; do
  if ! cmp -s "$f" "$work/new-screens/$(basename "$f")"; then
    same=no
    echo "This is drawn differently: $(basename "$f")"
  fi
done
[ $same = yes ] || exit 1
echo "It plays, sounds and looks the same."
