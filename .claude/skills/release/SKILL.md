---
name: release
description: Use when cutting or checking a Flute Assistant release, bumping fluteAssistant.versionName, changing the release GitHub workflow, signing secrets, the Play upload, store graphics or Play screenshots.
---

# Release

Versions live in `gradle.properties`. Pushing a new `fluteAssistant.versionName` to `main` makes
`.github/workflows/release.yml` tag `v<name>` and publish a GitHub Release with the signed bundle,
APK and mapping file; every push to `main` runs the full check (`testDebugUnitTest lintRelease
bundleRelease assembleRelease`, signed; no instrumented tests). Three jobs (build, then play,
then release; only a release run keeps a 7-day artifact for the later two) so "Re-run failed
jobs" repeats only what failed. `tools/release.sh` derives the versionCode from the name (major * 10000 +
minor * 100 + patch), checks both outputs carry the upload certificate (a build without the
secrets comes out unsigned on purpose, so the check is what stops it being published), writes
the notes from the git log, and `tools/release.sh secrets` sets the four signing secrets from
`keystore.properties` without showing them. The Play store listing is changed by hand in Play Console,
in six languages, from `docs/release/play-listing/` (the text in `text/<lang>/`, icon, feature
graphic, screenshots), and "Send for review" makes it public; no workflow does this. Which folder goes to which of
Play's nine languages (`en-US` the default, `hr`, `de-DE`, `es-ES`, `es-419` and `es-US` from `es`, `it-IT`, `fr-FR` and `fr-CA`
from `fr`), when (with the release that carries them, once the website speaks them), the AI labels (none) and the release
notes box (one tag per language, each on its own line): `docs/release/play-console.md`, "Six listings". A release also uploads the bundle to the Play
internal testing track through Workload Identity Federation (no key file; repository variables
`PLAY_WORKLOAD_IDENTITY_PROVIDER` and `PLAY_SERVICE_ACCOUNT`, both required); closed test and
production stay manual. Release signing reads the
`FLUTE_ASSISTANT_STORE_FILE / STORE_PASSWORD / KEY_ALIAS / KEY_PASSWORD` env vars, then the
gitignored `keystore.properties`; without either the release build is produced unsigned. Never
read or print the keystore password. Release builds use whole-app R8 (a package-scoped
optimization crashed at startup inside androidx.startup). Process, Play Console answers and the
Secrets Manager backup recipe are in `docs/release/`. Launcher PNGs and the Play icon come from
`java -Djava.awt.headless=true tools/IconGen.java /tmp/icons`. Raw phone captures (one per tab and the Load drawer, in each
listing language, padded to 9:16, not uploaded) come from `tools/play-screenshots.sh` into `play-listing/captures/` with the emulator
up and a debug APK built, and the uploaded store pictures and feature graphic are drawn from them, with the words in `text/<lang>/pictures.json`, by `cd site && npm run store-shots` into
`play-listing/screenshots/` and `play-listing/feature-graphic/` (upload the listing when the version it shows reaches
production);
`tools/play-screenshots.sh tablet` writes the shots for the tablet slots into `screenshots-tablet/` (then
`tools/guide-shots/draw.sh tablet` adds Listen to me and Hold to lead the 7-inch slot), and
`tools/play-screenshots.sh guide` the website guide's own pictures (`site/README.md`, "The guide's pictures": after a
run, read the site's words against the new shots).
