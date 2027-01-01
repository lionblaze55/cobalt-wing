# Finding your way in the code

For changing something by hand. Everything is under `app/src/main/java/io/github/lionblaze55/cobaltwing`, and the names
below are files in there. [Architecture](Architecture.md) explains how the parts work together.

## From an idea to your phone

1. Open the folder in Android Studio, or edit the files in anything you like.
2. Find the place in the tables below and change it.
3. Try it: press Run in Android Studio, or `./gradlew installDebug` with the phone plugged in. A debug build is signed
   with another key, so Android asks you to uninstall the released game first, and its save goes with it. Export the save
   in the settings before you do.
4. `sh tools/verify.sh` plays the game by itself for a few minutes and says if something broke.
5. `./gradlew format` lays the code out, and then you can commit.

[Building and testing](Building-and-testing.md) has the details, and [Releasing](Releasing.md) says how to publish.

## Numbers to play with

| To change | Look in |
|---|---|
| Damage, speed, rate of fire, heat and the reset window of a gun | `content/Gun` |
| Missiles, torpedoes and the railgun: damage, lock time, blast, how many | `content/Secondary` |
| Hull, shield, speed and turning of a ship, and what fits on it | `content/ShipClass` |
| What modules and survival upgrades do | `core/Stats`. Their names are in `content/ShipModule` and `content/Perk`. |
| How good and how pushy enemies are on each difficulty | `content/Difficulty` |
| Missions: their text, arena, waves and wingmen | `content/Mission` |
| The tutorials: the lessons, their order and their words | `content/Lesson`. What a lesson sets up and when it is done is in `core/School`, and how it looks in `game/Coach`. |
| Arenas: sky, sun, fog, rocks, size | `content/Env` |
| Paint jobs and what unlocks them | `content/PaintJob` |
| The pace of the whole game, and boost | `PACE`, `TURN_PACE` and `BOOST` in `core/Flight` |
| The size of the lock ring | `LOCK_CONE_DEG` in `core/Targeting` |
| How much shots bend toward the target | `assist` in `content/Gun`, and `softLock` in `core/Targeting` for when they do |
| Which enemies come in which survival wave | `core/Survival` |
| Rounds, the hill, flags | `core/Duel`, `core/Hill`, `core/Flags` |

## Controls

| To change | Look in |
|---|---|
| How the stick feels | `game/Stick` |
| What rests in menus to save battery | `game/Power` |
| How tilting feels | `shapeTilt` in `game/Controls`, and `game/Tilt` for reading the phone |
| Where the round buttons are | `place` in `game/Controls`. `game/Gauges` draws them. |
| Shaking to roll | `jolt` in `game/Tilt` |

## Screens

| To change | Look in |
|---|---|
| Title, briefing, daily patrol, instructions | `game/Menus` |
| The campaign map | `game/MissionMap` |
| The hangar | `game/Hangar`, with the lists of parts in `game/Picker` and saved loadouts in `game/Loadouts` |
| Settings | `game/Settings`. A new one also needs a field, a line for reading and one for writing in `game/Prefs`. |
| Bot Battle and the host's lobby | `game/SetupScreen` |
| Hosting, joining, the lobby, the rematch vote | `game/Multiplayer` |
| What you see while flying | `game/Hud`, and a file for each piece: `Crosshair`, `Markers`, `Gauges`, `Radar`, `Comms`, `KillBanner`, `ZoneWarning` |
| The pause menu | `pauseMenu` in `game/App` |
| The score sheet and the leaderboard | `game/EndScreen`. The remarks are in `core/Remark`. |
| Buttons, rows, headers and sliders everywhere | `game/Part` |
| Colors, letters, panels | `render/Ui` |

Sizes are not pixels. The screen counts as about 360 units high, and `ui.w` and `ui.h` say how big it is.

## Looks and sound

| To change | Look in |
|---|---|
| A ship | `render/models`: `Dart`, `Talon`, `Broadside`, `Bulwark` and `HollowShips` |
| The big ones | `render/models`: `Freighter`, `Frigate`, `Fortress`, `Generator`, `Yard`, and `Capital` for the dreadnought. If the shape changes, change its solid parts in `core/Hulls` too. |
| The parts they are made of | `render/models/Kit` |
| Exhaust, shots, trails, flags | `render/Scene`, under Glow |
| Explosions, sparks and smoke | `render/Particles` |
| The inside of the cockpit | `render/models/Cockpit` |
| Planets | `planet.frag`, with the other shaders in `app/src/main/resources/shaders` |
| Which sound plays when | `game/Sounds` |
| How a sound sounds | `tools/sounds/SoundRecipes.java` |
| The music | `sound/Score` for the notes, `sound/Music` for the instruments |

## How the files are laid out

- The comment at the top says what the class is for.
- Then come its numbers and what it remembers, then its methods.
- Longer files are split by lines like `// ---- Buttons and rows ----`. Search for `----` to jump from one to the next.
- A big step is a short method that calls others in order, so start reading at `App.frame`, `World.step`, `Bot.think` or
  `Scene.drawWorld`.

Angles are in radians, distances in meters and times in seconds, unless a comment says otherwise. Forward is -Z and up is
+Y.
