# Building and testing

## Building

You need JDK 17 or newer and the Android SDK (Android Studio installs both).

```
./gradlew assembleDebug
```

The APK ends up in `app/build/outputs/apk/debug/`. In Android Studio, open the folder and press Run.

## Tests

```
sh tools/verify.sh             # the game, on any computer with a JDK
./gradlew testDebugUnitTest    # the updater
```

`verify.sh` runs five programs:

- `HullTest` compares every big model with the solids you collide with (`core/Hulls`). Run it after changing a model.
- `SimTest` plays bot matches in every arena and mode, and the campaign with a bot pilot.
- `NetTest` runs a host and two clients over real UDP, with and without lost packets. It depends on timing and
  fails now and then on a busy computer. Run it again before you worry.
- `SmoothTest` checks that ships move evenly at 60, 90, 120 and 144 Hz.
- `ControlTest` puts fingers on the real game's stick, buttons and gauge, and tilts and shakes a pretend phone.

GitHub runs all of this on every push.

## Screenshots without a phone

`tools/ShotRec.java` taps through the real game on a desktop JVM and records its OpenGL calls.
`tools/replay.js` plays them back in Chromium and saves PNGs, which also checks the shaders. It needs Node with
Playwright.

```
J=app/src/main/java/io/github/lionblaze55/cobaltwing
javac -d /tmp/shots tools/gl/GLES30.java $J/core/*.java $J/render/*.java $J/game/*.java tools/ShotRec.java
java -cp /tmp/shots ShotRec /tmp/frames          # add "site" or "menus" for the website's pictures, "ships" for the models
node tools/replay.js /tmp/frames /tmp/png
```

`audit` records every screen, to look for text that collides. For another screen shape, add `-Dw=960 -Dh=800` to the
`java` command and set `W=960 H=800` for `replay.js`.

## The trailer

`tools/film/film.sh` films the website's trailer and the silent loop at the top of its front page. The shots are set up in
`tools/film/Shots.java` and played in the real game, with its own sound and music. It needs ffmpeg as well, and takes
about ten minutes.

```
tools/film/film.sh               # all of it, into site/assets/video
tools/film/film.sh draft lock    # a small sheet of pictures of one shot, to look at first
tools/film/film.sh lock          # one shot again, then joined with the rest
```

Every cut falls on a bar of the music, so shots are measured in bars. Shots without words make up the loop.

## Looking at a ship model

`tools/render/Showroom.java` is a small software renderer. It draws each ship from six sides, lit the way the game
lights it, and writes a PNG per ship. It takes a few seconds, so it is the quick way to check a change to a model.

```
J=app/src/main/java/io/github/lionblaze55/cobaltwing
javac -d /tmp/show tools/gl/GLES30.java $J/core/*.java $J/render/*.java tools/render/Showroom.java
java -cp /tmp/show io.github.lionblaze55.cobaltwing.render.Showroom /tmp/models 0 3 5 2 8 9 10 cap
```

The numbers are ship shapes (see `Ships.build`), `cap` is the dreadnought with its engines, reactor and guns, and `works` is everything in `Structures`.

## Music and sound without a phone

`tools/MusicDemo.java` plays every piece through the game's synthesizer and writes each one to a WAV file. Battle
pieces are played the way a fight goes: quiet, then heating up, then with an ace about.

```
J=app/src/main/java/io/github/lionblaze55/cobaltwing
javac -d /tmp/music $J/core/*.java tools/MusicDemo.java
java -cp /tmp/music MusicDemo /tmp/wav
```

`tools/SoundDemo.java` does the same for the sound effects: one WAV per sound, and `scenes.wav`, which plays them in
the order and rhythm of a fight.

```
javac -d /tmp/music $J/core/*.java tools/SoundDemo.java
java -cp /tmp/music SoundDemo /tmp/sounds
```
