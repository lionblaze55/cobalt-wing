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

`verify.sh` runs three programs:

- `SimTest` plays bot matches in every arena and mode, and the campaign with a bot pilot.
- `NetTest` runs a host and two clients over real UDP, with and without lost packets. It depends on timing and
  fails now and then on a busy computer. Run it again before you worry.
- `SmoothTest` checks that ships move evenly at 60, 90, 120 and 144 Hz.

GitHub runs all of this on every push.

## Screenshots without a phone

`tools/ShotRec.java` taps through the real game on a desktop JVM and records its OpenGL calls.
`tools/replay.js` plays them back in Chromium and saves PNGs, which also checks the shaders. It needs Node with
Playwright.

```
J=app/src/main/java/io/github/lionblaze55/cobaltwing
javac -d /tmp/shots tools/gl/GLES30.java $J/core/*.java $J/render/*.java $J/game/*.java tools/ShotRec.java
java -cp /tmp/shots ShotRec /tmp/frames          # add "site" for the website's pictures, "ships" for the models
node tools/replay.js /tmp/frames /tmp/png
```
