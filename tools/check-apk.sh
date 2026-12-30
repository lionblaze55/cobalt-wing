#!/bin/sh
# Looks inside a built APK for what the build itself doesn't notice: code the build tools left untranslated, which would
# crash an old phone, code that isn't the game's own, and files that didn't make it in.
#   sh tools/check-apk.sh app/build/outputs/apk/release/app-release.apk
# Methods that Android 8 doesn't have are caught earlier, by lint (NewApi).
set -e
apk=$1
sdk=${ANDROID_HOME:-$(sed -n 's/^sdk.dir=//p' "$(dirname "$0")/../local.properties")}
dexdump=$(ls "$sdk"/build-tools/*/dexdump | sort -V | tail -1)
work=$(mktemp -d)
trap 'rm -rf "${work:?}"' EXIT
unzip -q "$apk" -d "$work"
"$dexdump" -d "$work"/classes*.dex > "$work/code.txt"
if grep -E 'invoke-custom|invoke-polymorphic|Ljava/lang/runtime/|Ljava/lang/invoke/' "$work/code.txt" | head -5 | grep .; then
  echo "The build tools left code in the app that Android 8 can't run (above). Update the Android Gradle plugin." >&2
  exit 1
fi
if grep "Class descriptor" "$work/code.txt" | grep -vE "'L(io/github/lionblaze55/cobaltwing|com/android/tools/r8)/" | head -5 | grep .; then
  echo "There is code in the app that isn't the game's (above). Look at what the build tools added." >&2
  exit 1
fi
for file in sounds.pcm $(cd "$(dirname "$0")/../app/src/main/resources" && find . -type f | sed 's#^\./##'); do
  [ -s "$work/$file" ] || { echo "$file is missing from the app." >&2; exit 1; }
done
echo "The APK is fine for Android 8: $(grep -c "Class descriptor" "$work/code.txt") classes, all translated, and every file is in it."
