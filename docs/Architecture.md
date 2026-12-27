# Architecture

The game is plain Java 8 on the Android framework, with no libraries. All ships, sound and music are made by code,
so there are no art files to manage.

## Packages

Everything is under `app/src/main/java/io/github/lionblaze55/cobaltwing`.

| Package | What's in it |
|---|---|
| `core` | The rules and content: `World` (simulation), `Bot`, `Data` (ships, weapons, arenas, missions), `Net`, the sound (`Synth` mixes, `Sfx` holds the recipe for each effect), and the vector math. No Android imports. |
| `render` | OpenGL ES 3: `Scene` (camera, world and effects), `Ships` (the ship models), `Meshes` (every other model), `Gfx` (shaders and buffers), `Ui` (menus and the line font). |
| `game` | `App` holds the screens, flight display, input and frame loop. `Platform` is everything it needs from Android. `Update` is what the update popup shows. |
| `android` | `MainActivity` (window, touch, sensors, audio, saves), `WifiDirect`, and the updater: `Releases` talks to GitHub, `Installer` hands the APK to Android. |

`core`, `render` and `game` also run on a desktop JVM, which is how the tests and screenshots work.

## A frame

`MainActivity.onDrawFrame` calls `App.frame(dt)`. The simulation always runs in steps of 1/60 second
(`World.DT`), however fast the screen is. Before drawing, `App.blendIn` moves everything part way between the last
two steps so it looks smooth at 90 or 120 Hz, and `App.blendOut` puts it back.

Don't change `World` from drawing code: phones in a match must agree on it.

## Networking

The host runs the real simulation. Clients send their controls 30 times a second and get snapshots 20 times a
second, over UDP. Each client predicts its own ship and smooths the others. Events such as shots and kills are sent
several times and counted once, so a lost packet doesn't matter. If you change what's in a packet, raise
`Net.VERSION`.

## Adding things

- **A mission:** add it to `Data.MISSIONS`. Medals are saved by position, so only add at the end.
- **A module or gun:** add its name, description and numbers in `Data`, and its effect in `Data.Stats` or `World`.
- **A ship:** add it to `Data.SHIPS`, build its model in `Ships.build` from the parts kit there, and list its engines in `Ships.NOZZLES`.
- **A sound:** add its recipe to `Sfx.render`. Keep to sines and filtered noise: bare square or sawtooth waves are what made the old sound harsh.

Run `sh tools/verify.sh` afterwards: it plays bot matches in every arena and the whole campaign.
