# Building and testing

## Building

You need JDK 21 or newer and the Android SDK (Android Studio installs both). Debian 13 has the right Java:
`apt install default-jdk-headless`.

```
./gradlew assembleDebug
```

The APK ends up in `app/build/outputs/apk/debug/`. In Android Studio, open the folder and press Run.

## Tests

```
sh tools/verify.sh             # the game, on any computer with a JDK
./gradlew testDebugUnitTest    # the updater, the sound effects and the music
./gradlew lintDebug            # calls to things Android 8 doesn't have, among others
./gradlew format               # lays out the code. checkFormat only looks.
sh tools/check-apk.sh app/build/outputs/apk/release/app-release.apk    # what ended up in the app
```

`verify.sh` runs six programs:

- `Leftovers` finds methods and fields that nothing uses anymore.
- `HullTest` compares every big model with the solids you collide with (`core/Hulls`). Run it after changing a model.
- `SimTest` plays bot matches in every arena and mode, and the campaign with a bot pilot.
- `NetTest` runs a host and two clients over real UDP, with and without lost packets. It runs in real time,
  which a very busy computer can upset, so `verify.sh` gives it a second try.
- `SmoothTest` checks that ships move evenly at 60, 90, 120 and 144 Hz.
- `ControlTest` puts fingers on the real game's stick, buttons and gauge, and tilts and shakes a pretend phone.

GitHub runs all of this on every push, and once a month. See [Upkeep](Upkeep.md).

## Tidying up safely

```
sh tools/compare.sh            # against the last commit
sh tools/compare.sh v0.17.1    # against a release
```

This runs the game as it was and as it is now, and says what differs: the course of 200 matches, the music, the sound of
five flights, and what is drawn on every screen. After tidying up it should say that nothing did. If you meant to change
something, it shows what else changed with it. It takes two to three minutes.

`tools/run.sh` compiles the game for a computer and runs one of the programs in `tools`, such as `sh tools/run.sh SimTest`.
It needs nothing but a JDK.

## Screenshots without a phone

`tools/ShotRec.java` taps through the real game on a desktop JVM and records its OpenGL calls.
`tools/replay.js` plays them back in Chromium and saves PNGs, which also checks the shaders. It needs Node with
Playwright.

```
sh tools/run.sh ShotRec /tmp/frames          # add "site" or "menus" for the website's pictures, "ships" for the models
node tools/replay.js /tmp/frames /tmp/png
```

`audit` records every screen, to look for text that collides. For another screen shape, set `JAVA_OPTS="-Dw=960 -Dh=800"`
for `run.sh` and `W=960 H=800` for `replay.js`.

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
sh tools/run.sh Showroom /tmp/models 0 3 5 2 8 9 10 cap
```

The numbers are ship shapes (see `Ships.build`), `cap` is the dreadnought with its engines, reactor and guns, and `works` is the freighter, the frigate,
the forts, the generator and the shipyard.

## Music and sound without a phone

`tools/MusicDemo.java` plays every piece through the game's synthesizer and writes each one to a WAV file. Battle
pieces are played the way a fight goes: quiet, then heating up, then with an ace about.

```
sh tools/run.sh MusicDemo /tmp/wav
```

`tools/SoundDemo.java` does the same for the sound effects: one WAV per sound, and `scenes.wav`, which plays them in
the order and rhythm of a fight.

```
sh tools/run.sh SoundDemo /tmp/sounds
```
