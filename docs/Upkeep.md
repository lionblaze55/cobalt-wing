# Upkeep

What keeps the game building and running over the years. Nothing here is urgent if it's a few months late.

## Once a year

1. Build it: `./gradlew check assembleRelease`, then `sh tools/verify.sh` and
   `sh tools/check-apk.sh app/build/outputs/apk/release/app-release.apk`.
2. If GitHub's monthly build turned red since the last time, read why. It uses the Java version the game is written for
   and the next one, so a problem with the next one shows up early. GitHub stops the monthly build when a repository has
   been quiet for two months. It can be turned on again on the Actions page.
3. Update the tools below, one at a time, building in between.
4. Install the result on a phone and play a match, and one against a second phone.

## The tools

| What | Where the version is | How to update |
|---|---|---|
| Gradle | `gradle/wrapper/gradle-wrapper.properties` | `./gradlew wrapper --gradle-version <new> --gradle-distribution-sha256-sum <sum>`, twice. The sums are on gradle.org. |
| Android Gradle plugin | `build.gradle` | Raise the number. Its release notes say which Gradle it needs. |
| Android SDK to build with | `compileSdk` in `app/build.gradle` | Raise it when the plugin supports it. This doesn't change how the game behaves. |
| Java | `app/build.gradle` (twice), `tools/run.sh`, `.github/workflows` | See below. |
| Formatter, JUnit, org.json | The end of `app/build.gradle` | Raise the numbers. After a new formatter, run `./gradlew format` and commit that on its own. |

None of these end up in the app. The app is only the game's own code, and `check-apk.sh` fails if that changes.

## Java

The game is written in Java 21, and a phone never runs Java itself: the Android plugin translates the code for Android 8
and up. Three things keep that safe:

- Lint stops the build at a method that Android 8 doesn't have.
- `check-apk.sh` stops it at code the plugin left untranslated. An older plugin did that without saying so.
- The tests in `tools` run the same code on a computer.

To move to a newer Java, wait until the Android plugin's release notes list it, raise the numbers and run all three.

## Android versions

- **`minSdk` 26** (Android 8). Raise it only if something needs it.
- **`targetSdk` 32.** This one changes how Android treats the game. From 33 on, Wi-Fi Direct needs the
  `NEARBY_WIFI_DEVICES` permission in place of location, so `WifiDirect`, `MainActivity` and the manifest have to change
  with it, and that needs testing with two real phones. New Android versions refuse to install apps with a very old
  target: Android 14 wants at least 23, Android 15 at least 24. When that number gets close to 32, it's time.

## Developer verification

Google is starting to ask that apps on most phones come from a developer who has registered with them, also when they are
installed from a website. It reaches the whole world during 2027. Registering means proving who you are and listing the
app's name (`io.github.lionblaze55.cobaltwing`) with the fingerprint of its signing key. Without it, installing takes more
steps. The rules are at [developer.android.com/developer-verification](https://developer.android.com/developer-verification).

## The signing key

Everything else can be made again. The key can't: without it no phone accepts an update. Keep a copy, with its password,
in two places that don't depend on each other. See [Releasing](Releasing.md#signing).

## Keeping the code easy to change

- [Finding your way in the code](Finding-your-way.md) lists which file does what. Add a line when there is a new one.
- In a file, fields come first and then the methods, split by lines like `// ---- Buttons ----` once it gets long. Put new
  things under the line they belong to.
- One class for each topic, and one method for each step. When a method no longer fits on a screen or two, give its parts
  names of their own.
- Tidy up in a commit of its own, and check it with `sh tools/compare.sh`. See
  [Building and testing](Building-and-testing.md#tidying-up-safely).
- `verify.sh` fails when something isn't used anymore. Delete it: git remembers.
- Leave a comment where the reason isn't obvious from the code, and update it with the code.

## Code layout

`./gradlew format` lays out every Java file the same way, and the build on GitHub fails if one is out of line. Don't
arrange code by hand; it saves the discussion and keeps changes small.
