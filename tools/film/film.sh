#!/usr/bin/env bash
# Films the trailer and the loop at the top of the website: battles set up shot by shot (Shots.java), played in the real
# game with its own sound and music, and drawn in Chromium. Needs a JDK, ffmpeg and Node with Playwright.
#   tools/film/film.sh                  everything, into site/assets/video (about ten minutes)
#   tools/film/film.sh lock roll        only these shots again, then joined with the ones filmed before
#   tools/film/film.sh join             nothing filmed, only joined
#   tools/film/film.sh draft lock       a small sheet of pictures of a shot, build/film/lock-draft.jpg
set -euo pipefail
cd "$(dirname "$0")/../.."
J=app/src/main/java/io/github/lionblaze55/cobaltwing; D=build/film; OUT=site/assets/video
mkdir -p $D/classes $OUT
javac -nowarn -Xlint:-options -d $D/classes tools/gl/GLES30.java $(find $J/core $J/render $J/game -name '*.java') tools/film/*.java
film() { java -Xmx2g -cp $D/classes io.github.lionblaze55.cobaltwing.game.Film "$@"; }
export NODE_PATH="${NODE_PATH:-$(npm root -g)}"
W=1920 H=1080 HOW=film
if [ "${1:-}" = draft ]; then W=640 H=360 HOW=draft; shift; fi
if [ "${1:-}" != join ]; then
  shots=("$@"); [ $# -gt 0 ] || mapfile -t shots < <(film $D 0 0 names | cut -d' ' -f1)
  for s in "${shots[@]}"; do
    film $D $W $H $HOW "$s"
    node tools/film/film.js $D $W $H $HOW "$s"
    rm "${D:?}"/"${s:?}".calls  # Big, and of no use once it is a film
  done
fi
[ $HOW = film ] || exit 0

film $D 0 0 sound
film $D 0 0 names | sed "s/^\([^ ]*\).*/file '\1.mp4'/" > $D/all.txt
film $D 0 0 names | sed -n "s/^\([^ ]*\) loop$/file '\1.mp4'/p" > $D/loop.txt
ff() { ffmpeg -y -loglevel error "$@"; }
ff -f concat -i $D/all.txt -f s16le -ar 44100 -ac 2 -i $D/trailer.pcm -map 0:v -map 1:a -c:v libx264 -preset veryfast -crf 29 -pix_fmt yuv420p \
  -af loudnorm=I=-16:TP=-1.5 -ar 48000 -c:a aac -b:a 160k -shortest -movflags +faststart $OUT/trailer.mp4
# The loop has no sound, and a small version for phones. It is seen darkened, so it can be packed tightly.
ff -f concat -i $D/loop.txt -an -vf scale=1280:-2 -c:v libx264 -preset veryfast -crf 31 -pix_fmt yuv420p -movflags +faststart $OUT/loop.mp4
ff -f concat -i $D/loop.txt -an -vf scale=854:-2 -c:v libx264 -preset veryfast -crf 32 -pix_fmt yuv420p -movflags +faststart $OUT/loop-small.mp4
# The picture each one starts as.
ff -i $OUT/loop.mp4 -frames:v 1 -c:v libwebp -quality 60 $OUT/loop.webp
ff -i $OUT/loop-small.mp4 -frames:v 1 -c:v libwebp -quality 60 $OUT/loop-small.webp
ff -ss 2 -i $D/trench.mp4 -frames:v 1 -vf scale=1600:-2 -c:v libwebp -quality 80 $OUT/trailer.webp
ls -la $OUT
