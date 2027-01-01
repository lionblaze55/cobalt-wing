# Architecture

To find the file for something you want to change, see [Finding your way in the code](Finding-your-way.md).

The game is plain Java 21 on the Android framework, with no libraries. All ships, sound and music are made by code, so
there are no art files to manage.

## Packages

Everything is under `app/src/main/java/io/github/lionblaze55/cobaltwing`.

| Package | What's in it |
|---|---|
| `content` | The tables: `ShipClass`, `Gun`, `Secondary`, `ShipModule`, `Perk`, `PaintJob`, `Env`, `Mission` and `Difficulty`. Most tuning happens here. |
| `core` | The rules. `World` is a match, and hands the work to one class per topic (below). `Bot` flies. `Daily` is the mission of the day, and `MatchSetup` says who flies on which side. |
| `net` | Multiplayer: `Host`, `Client`, `Discovery`, and what they send each other (`Protocol`, `Lobby`, `Snapshot`, `Link`). |
| `sound` | `Synth` mixes, `Sound` lists the effects, `Score` holds the music as text and `Music` plays it. |
| `render` | OpenGL ES 3. `Scene` draws the world with the help of `Camera`, `LitShader`, `Glow`, `Particles`, `Fence` and `DreadnoughtView`. `Planets` paints each planet once into a texture. `Ui` draws the menus and the line font. |
| `render.models` | What things look like. Each fighter is a `ShipModel` in a file of its own, and so is each of the big ones (`Freighter`, `Frigate`, `Fortress`, `Generator`, `Yard`, `Capital`). All are built with the parts in `Kit`. |
| `game` | The screens, the flight display and the controls. See below. |
| `android` | `MainActivity` is the window and passes on what the game asks for. `MotionSensor`, `SoundOutput`, `RefreshRate`, `FilePicker` and `WifiDirect` each do one job for it. The updater is `Releases`, which talks to GitHub, and `Installer`, which hands the APK to Android. |

The shaders are files in `app/src/main/resources/shaders`. The sound effects are rendered when the app is built, by the
recipes in `tools/sounds`.

Everything but `android` also runs on a desktop JVM, which is how the tests and screenshots work.

## The world

Each part of a match keeps its own rules and its own state:

| Class | What it does |
|---|---|
| `Builder`, `Spawner` | Fill the arena before the match, and bring ships into it. |
| `Flight`, `Collisions` | How ships fly, and what they fly into. |
| `Targeting`, `Weapons`, `Guidance`, `Damage` | Locks and aim, guns and launching, missiles on their way, and what a hit does. |
| `Remark` | The line about each pilot in the table after a match. |
| `Dreadnought`, `Orders` | The big ship, and what you tell your wingmen. |
| `Campaign`, `Survival`, `Hill`, `Duel`, `Flags` | The rules of each mode. |
| `School` | The lessons of the tutorials: what each one sets up, and when it is done. |

## The game package

`App` knows which screen is up, runs the frame loop and starts and ends matches. Everything else is a `Part`, which gives
it the match, the settings, the drawing tools, and the buttons, rows and headers every menu is made of.

| Class | What it does |
|---|---|
| `Menus`, `MissionMap`, `Settings` | The title, briefing, daily patrol and instructions, the map, and the settings with the update popup. |
| `Hangar`, `Picker`, `Loadouts`, `Question` | Fitting ships, the list of parts for one place, the loadouts saved under a name, and the box that asks before something is lost. |
| `SetupScreen` | Setting up a match. Bot Battle and the host's lobby are the same screen. |
| `Multiplayer` | Hosting, joining, the connection during a match, and the rematch vote. |
| `Hud` | What you see while flying. Each piece is a class of its own: `Crosshair`, `Markers`, `Gauges`, `Radar`, `Comms`, `KillBanner`, `UpgradeCards`, `ZoneWarning`, `Awards`. |
| `Controls`, `Stick`, `Sounds` | What you touch and hear while flying. |
| `KillCam`, `Replay` | The slow look at a kill, the clip of how you got shot down, and the last look before the score sheet. |
| `EndScreen` | The leaderboard, medals and what comes next. |
| `Prefs` | Settings and progress, and the save file. |
| `Touches`, `Tilt`, `Smoother` | Fingers, the motion sensor, and moving ships evenly on fast screens. |
| `Coach` | Shows the lessons of the tutorials: the words, the marks, and where the control is. |
| `Power` | Tells the phone how much the screen that is up needs, to spare the battery. |
| `Platform`, `Update` | What the game needs from Android, and the state of an update. |
| `Debug` | Lets the tests and the screenshots look inside and jump to any screen. |

`App.frameGame` is one frame of a match, step by step: read the controls and move the match along (`advance`), play what
happened, then draw the kill cam (`KillCam.film`) or the flight (`drawFlight`). `Bot.think` is laid out the same way.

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
`Protocol.VERSION`.

What a client sees is always a little old. With its controls it sends the host's clock as of its own screen, and the
host judges its shots by where the ships were at that moment (`Ship.seenBy`), up to a third of a second back. The
railgun's timing is judged by the phone it was fired on.

## Adding things

- **A mission:** add it to `Mission.ALL`. Medals are saved by position, so only add at the end.
- **A survival upgrade:** add it to `Perk`, and its effect in `Stats`.
- **A daily twist:** add it to `Daily`, and its effect where the code checks `twist`.
- **A module:** add it to `ShipModule`, and its effect in `Stats`.
- **A gun or missile:** add it to `Gun` or `Secondary`. Most of what they do is in the numbers there; the rest is in `Weapons`
  and `Guidance`.
- **An arena:** add it to `Env.ALL`.
- **A ship:** add it to `ShipClass.ALL`, with the ends of its gun barrels. Build its model as a new `ShipModel` from the
  parts in `Kit`, and list it and its engines in `Ships`. The kit has skins with sharp edges (`shell`), rounded ones (`body`),
  wings and claws (`blade`), plates, rings, guns and engine bells. `tools/render/Showroom.java` draws a model from six
  sides in a few seconds.
- **A sound:** add it to `Sound`, give it a recipe in `tools/sounds/SoundRecipes.java` and play it from `Sounds` (`reactToEvents`
  for things that happen in the world, `updateAudio` for what your own ship is doing). Build it the way the action
  happens: a hard start, a body, a tail. Crunch comes from short doses of squared-off tones, `crush`, `crackle` and a
  hard final squeeze. Keep it out of anything long or steady, which is what made the old sound harsh, and keep most
  of the energy above 150 Hz, because a phone speaker plays nothing below that. `sh tools/run.sh SoundDemo <folder>` writes every
  sound, and a mock fight, to WAV files.
- **A piece of music:** add a track to `Score`: a chord per bar, a melody, and bass, arpeggio and drum patterns, all
  written as text. The notes at the top of that file explain the format. Give it a number in `Score` and `Synth`,
  and choose where it plays in `Sounds.updateMusic`. `sh tools/run.sh MusicDemo <folder>` writes every piece to a WAV file.

Anything that can't be undone asks first with `app.question.ask`. Colors have names in `Ui`, and `Ui.fit` keeps a long name
inside its box.

Run `sh tools/verify.sh` afterwards: it plays bot matches in every arena and the whole campaign. Then run
`./gradlew format`, which lays out the code.
