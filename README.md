# Cobalt Wing

A space dogfighting game for Android. Tilt the phone to fly, hold an enemy in the ring until your missiles
lock, and break away before theirs do. Play the campaign, or fight friends nearby with no internet.

**[Website](https://lionblaze55.github.io/cobalt-wing/)** ·
**[Download](https://lionblaze55.github.io/cobalt-wing/download.html)** ·
**[Wiki](https://lionblaze55.github.io/cobalt-wing/wiki/)**

[![The trailer: a Talon in a dreadnought's trench](site/assets/video/trailer.webp)](https://lionblaze55.github.io/cobalt-wing/#trailer)

[Watch the trailer](https://lionblaze55.github.io/cobalt-wing/#trailer) (56 seconds)

## Features

- **Tilt or touch:** fly with the phone's motion sensor or an on-screen stick.
- **Two ways to fly any ship:** as an interceptor, banking with a level horizon, or as a fighter, rolling and pulling in any
  direction. Change with a tap in flight.
  Change between them in flight.
- **Four ships** with four guns, three kinds of missile, a railgun and eight modules to fit. Save the loadouts you like under a name.
- **Campaign:** 16 missions, two tutorials and free flight, all open from the start.
- **Local multiplayer** for up to eight: phones connect to each other directly, with no router, server or
  internet. Team deathmatch, capture the flag, king of the hill, duels and co-op survival.
- **Lobby and rematches:** set the sides, add bots, pick how good each one is, and vote to go again after the
  leaderboard.
- **Dreadnoughts:** shoot off the engines, then fly the trench to the reactor.
- **Daily patrol:** a new mission every day, the same on every phone, with a score to beat.
- **Survival upgrades:** pick one of three after every wave.
- **Wingmen** who take orders, and bots in every multiplayer mode, so you can play all of it alone.
- **Eight arenas**, from Earth orbit to the surface of Titan.
- **First person, cockpit or chase view**, with a field of view slider.
- **Sound made entirely by code**, in stereo. Nine pieces of music, one for each part of the game, with battle
  music that builds as enemies close in.
- **Updates itself** from GitHub releases, if you want it to.
- Free and open source, no ads, no accounts, no tracking.

## Install

Download the APK from the [download page](https://lionblaze55.github.io/cobalt-wing/download.html) or the
[releases](https://github.com/lionblaze55/cobalt-wing/releases/latest) on your phone and open it. It needs
Android 8.0 or newer.

## Building

```
./gradlew assembleDebug        # the APK
sh tools/verify.sh             # the game and network tests
./gradlew testDebugUnitTest    # the updater and sound tests
```

It's plain Java 21 and OpenGL ES with no libraries, and needs JDK 21 or newer to build. To change something, start at
[Finding your way in the code](docs/Finding-your-way.md), then [Building and testing](docs/Building-and-testing.md). The whole wiki is in [docs/](docs/Home.md).

## Support

If you enjoy Cobalt Wing, you can support its development on [Ko-fi](https://ko-fi.com/lionblaze55).

## Credits

Cobalt Wing is a tribute to StarPagga by Funsuma Games, a phone game from around 2010 that is no longer
available. It isn't affiliated with Funsuma Games and uses none of StarPagga's code, art or sound.

The ship models are original. Their style owes something to the small fighters in [Naev](https://naev.org) and to
the worn, machine-covered ships of film space opera: sharp-edged armor, engines and guns that are things of their
own, and spiky enemies.

## License

GPL-3.0. See [LICENSE](LICENSE).
