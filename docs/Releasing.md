# Releasing

Releases are published on GitHub, and the app's updater picks them up from there.

## Making a release

1. Add a section for the new version at the top of `CHANGELOG.md` (`## 0.9.0`, then the notes).
2. Raise `versionCode` and `versionName` in `app/build.gradle` and push to `main`.
3. Publish it, in one of two ways:

**From a signed build on your computer.** Set the signing variables below and run `tools/drop-release.sh`. It builds
the signed APK and pushes it to the `apk-drop` branch with its version and the commit it was built from. The
**Publish APK** workflow on that branch (`tools/publish-apk.yml`, copied there by the script) creates the tag and the
GitHub release, with that version's changelog section as notes, then rebuilds the website.

**Fully on GitHub.** If the signing key is in the repository secrets, the **Release** workflow does all of it whenever
`versionName` changes on `main`. Without the secrets it skips quietly.

A version that already has a release is never published twice.

## Signing

Every release must be signed with the same key, or Android refuses to install it as an update. The key is not in this
repository. **Keep a backup: if it's lost, nobody can update without uninstalling first.**

| Name | What it is |
|---|---|
| `COBALTWING_KEYSTORE` (on your computer) | Path to the keystore |
| `COBALTWING_KEYSTORE_BASE64` (GitHub secret) | The keystore, base64-encoded |
| `COBALTWING_KEYSTORE_PASSWORD` | Keystore password |
| `COBALTWING_KEY_ALIAS` | Key alias |
| `COBALTWING_KEY_PASSWORD` | Key password |

Without them, release builds use the debug key.

## The built-in updater

`android/Releases` reads `api.github.com/repos/lionblaze55/cobalt-wing/releases/latest`. For it to keep working:

- tag releases `v<versionName>`, like `v0.9.0`;
- attach one APK with its `.sha256` next to it: a download that doesn't match is thrown away;
- the release text becomes the popup's notes, without the `**Install:**` line.

To try it, set `versionName` to something old, build a release APK with the real key and open it. It should offer the
latest release.

## The website

`site/build.py` builds the site, and the **Website** workflow publishes it to the `gh-pages` branch whenever `site/`,
`docs/`, `CHANGELOG.md` or `README.md` change, and after each release.

- Landing page: `site/pages/index.html`. Shared header and footer: `site/template.html`.
- Styles and pictures: `site/assets/`.
- Wiki pages are the files in `docs/`. Add new ones to the `WIKI` list in `site/build.py`.

Preview it on your computer:

```
pip install markdown
python site/build.py
python -m http.server -d _site
```
