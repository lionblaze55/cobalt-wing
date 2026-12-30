# Architecture

The game is plain Java 8 on the Android framework, with no libraries. All ships, sound and music are made by code,
so there are no art files to manage.

## Packages

Everything is under `app/src/main/java/io/github/lionblaze55/cobaltwing`.

| Package | What's in it |
|---|---|
| `core` | The rules and content: `World` (simulation), `Bot`, `Data` (ships, weapons, arenas, missions), `Daily` (the mission of the day), `MatchSetup` (who flies on which side, for Bot Battle and the lobby alike), `Net`, the sound (`Synth` mixes, `Sfx` holds the recipe for each effect, `Score` holds the music as text and `Music` plays it), and the vector math. No Android imports. |
| `render` | OpenGL ES 3: `Scene` (camera, world and effects), `Ships` (the ship models), `Capital` (the dreadnought; its solid parts must match `World.CAP_BOXES`), `Structures` (freighters, frigates, generators, the citadel and the shipyard), `Planets` (paints each planet once into a texture), `Meshes` (rocks, sky, terrain and small things), `Gfx` (shaders and buffers), `Ui` (menus and the line font). |
| `game` | The screens, the flight display and the controls. See below. |
| `android` | `MainActivity` (window, touch, sensors, audio, saves), `WifiDirect`, and the updater: `Releases` talks to GitHub, `Installer` hands the APK to Android. |

`core`, `render` and `game` also run on a desktop JVM, which is how the tests and screenshots work.

## The game package

`App` knows which screen is up, runs the frame loop and starts and ends matches. Everything else is a `Part`, which gives
it the match, the settings, the drawing tools, and the buttons, rows and headers every menu is made of.

| Class | What it does |
|---|---|
| `Menus`, `MissionMap`, `Hangar`, `Settings` | The title, briefing, daily patrol and instructions, the map, fitting ships, and the settings with the update popup. |
| `SetupScreen` | Setting up a match. Bot Battle and the host's lobby are the same screen. |
| `Multiplayer` | Hosting, joining, the connection during a match, and the rematch vote. |
| `Hud`, `Controls`, `Sounds` | What you see, touch and hear while flying. |
| `KillCam`, `Replay` | The slow look at a kill, and the clip of how you got shot down. |
| `EndScreen` | The leaderboard, medals and what comes next. |
| `Prefs` | Settings and progress, and the save file. |
| `Touches`, `Tilt`, `Smoother` | Fingers, the motion sensor, and moving ships evenly on fast screens. |
| `Platform`, `Update` | What the game needs from Android, and the state of an update. |

A new screen is a method on a `Part`, a name in `App.Screen` and a line in `App.frameMenu`. Start it with `header`, keep
`edge()` away from the sides, and put what moves on at `barY()`, so it matches the others. A part that remembers something
about the match clears it in `begin()`.

## A frame

`MainActivity.onDrawFrame` calls `App.frame(dt)`. The simulation always runs in steps of 1/60 second
(`World.DT`), however fast the screen is. Before drawing, `Smoother.blendIn` moves everything part way between the last
two steps so it looks smooth at 90 or 120 Hz, and `blendOut` puts it back.

Don't change `World` from drawing code: phones in a match must agree on it.

Objects made every frame turn into pauses when Android cleans them up. In code that runs for every ship or shot, use plain
numbers or a vector that is kept around, and check the distance before anything costlier.

## Networking

The host runs the real simulation. Clients send their controls 30 times a second and get snapshots 20 times a
second, over UDP. Each client predicts its own ship and smooths the others. Events such as shots and kills are sent
several times and counted once, so a lost packet doesn't matter. If you change what's in a packet, raise
`Net.VERSION`.

## Adding things

- **A mission:** add it to `Data.MISSIONS`. Medals are saved by position, so only add at the end.
- **A survival upgrade:** add it to the `PERK_` lists in `Data`, and its effect in `Data.Stats`.
- **A daily twist:** add it to `Daily`, and its effect where `World` checks `cfg.twist`.
- **A module or gun:** add its name, description and numbers in `Data`, and its effect in `Data.Stats` or `World`.
- **A ship:** add it to `Data.SHIPS`, build its model in `Ships` from the parts kit there, and list its engines in `Ships.NOZZLES` and the ends of its gun barrels in `Data.MUZZLES`. The kit has skins with sharp edges (`shell`), rounded ones (`body`), wings and claws (`blade`), plates, rings, guns and engine bells. `tools/render/Showroom.java` draws a model from six sides in a few seconds.
- **A sound:** give it a number in `Synth`, add its recipe to `Sfx.render` and play it from `Sounds` (`reactToEvents`
  for things that happen in the world, `updateAudio` for what your own ship is doing). Build it the way the action
  happens: a hard start, a body, a tail. Crunch comes from short doses of squared-off tones, `crush`, `crackle` and a
  hard final squeeze. Keep it out of anything long or steady, which is what made the old sound harsh, and keep most
  of the energy above 150 Hz, because a phone speaker plays nothing below that. `java SoundDemo <folder>` writes every
  sound, and a mock fight, to WAV files.
- **A piece of music:** add a track to `Score`: a chord per bar, a melody, and bass, arpeggio and drum patterns, all
  written as text. The notes at the top of that file explain the format. Give it a number in `Score` and `Synth`,
  and choose where it plays in `Sounds.updateMusic`. `java MusicDemo <folder>` writes every piece to a WAV file.

Run `sh tools/verify.sh` afterwards: it plays bot matches in every arena and the whole campaign.
