---
paths:
  - "**/*.gradle.kts"
  - "gradle.properties"
  - "gradle/**"
  - "app/src/debug/**"
  - "app/src/release/**"
  - "app/src/testDebug/**"
  - "app/src/main/AndroidManifest.xml"
  - "app/src/main/res/values/themes.xml"
  - "app/src/main/java/hr/bertlab/fluteassistant/MainActivity.kt"
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/common/AppLanguage.kt"
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/common/LanguageSwitch.kt"
---

# Build wiring (AGP 9)

AGP 9 (9.5.3 in `gradle/libs.versions.toml`) uses built-in Kotlin: there is no `kotlin-android` plugin and no kapt. The root
`build.gradle.kts` puts the Kotlin Gradle plugin on the buildscript classpath to raise AGP's
bundled Kotlin to the catalog's `kotlin` version, and the Compose compiler plugin shares that
same version ref; keep the two equal. KSP is the standalone 2.3.x line and runs for Hilt alone
(Room went with the presets on 2026-11-09); Hilt must stay >= 2.59. Since Kotlin 2.5.0 (2026-12-21) the KSP path also
carries `kotlin-metadata-jvm` at the catalog's `kotlin` version: Hilt 2.61 brings 2.4 of it, which refuses Kotlin 2.5's
classes (`hiltJavaCompile` fails, "maximum supported version is 2.4.0"); drop it once a Hilt release brings the matching one.
`compileSdk` is 37.1 (`release(37) { minorApiLevel = 1 }`, the same day): Compose 1.13 asks for it, and `targetSdk` stays 37;
the build fetches the platform itself, on CI too. Android Studio 2026.2 reads Kotlin with its own compiler, 2.4.255-dev, not the
catalog's: it marks `val _ = ...` (an unused result set aside, on by default from Kotlin 2.5) as an experimental feature's error
and shows none of 2.5's unused-result warnings. So `app/build.gradle.kts` hands `-XXLanguage:+UnnamedLocalVariables` to the
compiler options only while Android Studio syncs (`idea.sync.active`): the editor learns the feature, and no build compiles with it
(a build that did would print Kotlin's "unsafe internal compiler arguments" notice). The Gradle build is the judge; drop the flag
once the IDE's Kotlin reaches 2.5. `localeFilters` strips every
library locale except the app's six (en, hr, de, es, it, fr; four added on 2026-12-17): a language added to the app is
added there and to `res/xml/locales_config.xml`.

The build types differ in source: `app/src/debug` holds the "Your turn" session recorder
(`debug/session`, the `RecordingLogger` and the `di/SessionModule` that binds them, plus backup
rules that keep the recordings out of Auto Backup) and `app/src/release` the `di/SessionModule`
that binds the plain logger and no-ops, so the Play build compiles none of the recorder. Unit
tests that touch the recorder live in `app/src/testDebug` (shared `app/src/test` is also compiled
for the release variant's unit tests). The recorder logs through the plain `AndroidLogger`, never
the recording one. Details: the `sessions` skill.

The screen tests in `app/src/androidTest` are also a source folder of the `test` source set
(`sourceSets` in `app/build.gradle.kts`, since 2026-11-10), so `testDebugUnitTest` runs them on the
JVM under Robolectric (4.18.1, with `robolectric.properties` in `app/src/test/resources`: native
graphics and the emulator's 411 x 914 dp window). That needs `unitTests.isIncludeAndroidResources`,
the `--add-exports=java.base/jdk.internal.access=ALL-UNNAMED` JVM argument (Robolectric on Java
17+) and Espresso 3.7 on the test classpath (the one the Compose rule brings calls
`InputManager.getInstance()`, gone since API 34). A test class there needs
`@RunWith(AndroidJUnit4::class)`, which picks Robolectric on the JVM and the device runner on the
emulator. The rules are Compose's v2 ones (`androidx.compose.ui.test.junit4.v2`, since 2026-12-21): effects run on a
`StandardTestDispatcher`, queued until the clock moves, so a test that moves the activity's lifecycle or starts work waits
with `compose.waitForIdle()` before it asserts (`TunerScreenMicrophoneTest`). With the clock paused (`autoAdvance = false`) a
test that taps and then moves the clock lets the tap's work through with `waitForIdle()` first (the notes tests' `tapAt`, the
quick second taps in `FluteWritingScreenTest` and `PianoWritingTest`): under Robolectric with Compose 1.13 a second tap
otherwise reached nothing, or the test passed with the fault it guards put in, while the emulator passed either way; red-check
such a test (put the fault in, see it fail). Android Studio lists a folder under one source set only, so it shows these files as
instrumented tests; Gradle runs them both ways.

The unit test task takes the website's tune library and scales as inputs (`site/public/musicxml`, `site/public/scales`,
`site/src/data/tunes.ts` and `scales.json`, and the `WRITE_SCALES` variable; since 2026-12-02): `LibraryTunesTest` reads
them, and without them a changed file left the task "up to date" and unchecked.

`kxml2` (2.3.0) is a test dependency only (since 2026-11-26, MusicXML): the plain JVM tests of `data/musicxml` read
with `XmlPullParserFactory`, which Android has built in and the JVM lacks (android.jar's copy is a stub). The app adds
no XML library. The MusicXML 4.0 schema the tests check written files against is in `app/src/test/resources/musicxml/schema`
(its `README.md` gives the source and license); it is never built into the app.

LeakCanary (2.14) is in a debug build only when it is made with `-PleakCanary`, and that build goes
to the emulator only: each heap dump freezes the app for seconds and it adds a "Leaks" icon, which the
debug build on the child's phone and the Robolectric runs must not have. Both builds write the same
`app-debug.apk`, so make a plain debug build before installing one on the phone. Its logcat tag is
`LeakCanary`: `Watching instance of ...` per destroyed object, and a line only when one outlives its
five seconds. It does not watch ViewModels with lifecycle 2.11, whose `ViewModelStore.clear()` empties
its map before it clears them, so LeakCanary's watcher finds the map empty; to check them, hand each
one to `AppWatcher.objectWatcher.expectWeaklyReachable` from an `addCloseable` for the run. The
first run (2026-11-10, every tab, re-creations, the service, a finished activity) found no leak.

`androidx.appcompat` is in the build only for the in-app language switch:
`AppCompatDelegate.setApplicationLocales` is the per-app-language backport below Android 13, so
`MainActivity` is an `AppCompatActivity`, the window theme must stay an AppCompat theme
(`Theme.AppCompat.DayNight.NoActionBar`) and the manifest declares
`AppLocalesMetadataHolderService` with `autoStoreLocales`. The choice is stored by the platform
(system on 13+, AppCompat below), not by `SettingsStore`.

`MainActivity` declares `android:configChanges="orientation|screenSize|smallestScreenSize|screenLayout|keyboard|keyboardHidden|navigation"` so
a turn of the phone does not re-create it and a running tune, Your turn, the tuner or the metronome go on
(`TurningThePhoneTest` reads the flags). The locale must stay out of the list: the language switch relies
on the re-creation.
