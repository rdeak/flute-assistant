# UI conventions: design and history

The long text: the frame, the look, the sideways layout and tablets, why they are as they are, and
who decided what. It was `ui/CLAUDE.md` until 2026-11-10 (and part of the root one until
2026-11-05); `CLAUDE.md` beside it now holds only the rules that must not be broken and says which
part of this file to read before changing what. It is not loaded by itself: open it when you change
the frame, a shared piece or a sideways or tablet layout. Each tab's own screen is in its folder
(`CLAUDE.md` for the rules, `DESIGN.md` for the flute and the notes tab's long text); the rules every
screen keeps are in the root CLAUDE.md, "Kid-friendly UI constraint". User-visible strings: the root
CLAUDE.md too.

The top bar shows the app icon and names the open tab; the tab bar is five emoji-and-word buttons.
That is the upright frame. On a phone on its side a rail stands in for both ("Sideways", at the end).
On a tablet the same frames stay phone-sized and the tab between them grows ("Tablets", after it).

- One Activity, which sets `volumeControlStream` to the media stream so the volume keys adjust
  the app's sound even while nothing is playing. `MainScreen` hosts a top bar (the app icon, `AppLogo`, and the open tab's name plus, at the end, the `ThemeSwitch` and the `LanguageSwitch`: since 2026-11-05 one
  flag button that opens a list of the flags, with no words and sized in dp so they keep to their circles at any text size, over `ui/common/AppLanguage`;
  since 2026-12-17 six flags two to a row, 🇺🇸 🇭🇷 / 🇪🇸 🇮🇹 / 🇩🇪 🇫🇷 (the user's "two columns, three rows": a column of six was
  386 dp, taller than the 264 dp Material's menu leaves in a phone on its side, where it would scroll; `LanguageSwitchTest`); selecting one calls
  `AppCompatDelegate.setApplicationLocales`, which re-creates the Activity) and a bottom bar
  switching between the five tabs (`AppTab`: flute, metronome, tuner, notes, fingers; since 2026-11-04 the
  flute is first and the app opens on it, the first entry always being the start tab, and the drum
  sits beside it as the tab the speed knob opens; before that the order was just the build order,
  never a decision; Play screenshots follow the same order; the fingering chart came last on 2026-11-17, a
  teacher's ask, so the four a child knew stayed where they were). With five the bar's cells are 73 dp wide on a
  412 dp phone and 62 on a 360 one: its emoji (26, 28 until 2026-11-25), its word (14, growing to 1.3 times at most)
  and the word's floor (9) are in dp and its line height relative, the rail's rules, as a floor of 10 sp cut
  "Metronome" at 360 dp and at a little larger text. The open tab's fill (the chosen color) and its ink outline stand around its emoji
  only, a 60 x 40 dp pill with round ends, the word 3 dp under it in the same ink as every tab's and at the same size
  where its cell has room: on the user's phone (412 dp) all five Croatian words, `TabBarTest`; English "Metronome" is
  a tenth smaller there, and a 360 dp phone shrinks both long words, as a word's size gives way to its cell (since
  2026-11-25, the user's pick B from true-size renders of the app's own code: "go with b"). Until then the whole cell
  was the pill, the word stood low in it where the 22 dp corners curve in, and the longest word ran into the outline:
  "Metronom" on a 412 dp phone, "Metronome", and at large text any word grown to fill its cell (the user: "metronom
  in croatian looks different when selected than all other tabs"). A first fix that day gave the word 10 dp either
  side and a floor of 8; it cleared the corners but drew Metronom smaller than the rest ("I don't like how metronom
  look now"), and no room, floor and corner kept every word full size (a throwaway probe over the three). The
  options shown were A (tabs closer, corners 18: Metronom full size but under 1 dp from the outline), B and C (every
  word 12.5). Every tab lays its pill out, open or not, so opening one moves nothing; the press shows on the pill, the
  whole cell is the button. The five tabs stand on the same lines (2026-11-28; the user: "position of all tabs labels
  and images in bottom toolbar are not placed same"): each cell centered its own picture and word, so a word that gave
  way to its cell made a shorter stack: on the emulator at 412 dp, English "Metronome" stood 1 px higher than its
  neighbors with its drum 2 px lower, and at 1.3 times the text 2 px higher with the drum 9 px lower; where the cell
  was short its pill came out larger too (`TabBarTest`'s first run, on the JVM). Now every cell keeps, under its pill,
  the line a word takes at its full size, measured once for all five (`TAB_WORD_LINE`), and stands its word on that
  line's baseline; the pill's size comes from that line too (`assertTabsStandAlike`). On the user's phone in Croatian
  at normal text nothing moved: its five words are one size there. The words' gaps are not equal (the long words leave
  less room between them) because the cells are: the pictures keep an even step and every tab is as wide a target, and
  the pill every cell lays out is wider than most words, so cells sized by their words would barely differ. The user
  kept equal cells on 2026-11-28 ("keep"): do not size the tabs by their words. The pill is laid out at the size it is drawn, so its outline is 3 dp on a short window too, no wider than its cell
  (320 dp phones), and its emoji is drawn to fit it, never squeezed (`drawnToFit`; the JVM's emoji stand taller than
  the pill); a press shows on the pill from its center (`showPressesOnPill`). The pill stays still while the drum hops, and does not clip it: the 8 dp hop lifts the
  drum over the pill's top, where a clip cut its sticks off in the first renders (`the_drum_hops_whole_out_of_its_pill`). On
  the rail it hops 5 dp (`RailHop`): with the bar's 8 its sticks reached the letters of the tab above on the short
  rail (`the_drum_at_the_top_of_its_hop_stays_under_the_word_above_*`). `assertTabFits` holds a tab: its word whole, inside the cell and under the pill, the pill
  inside the cell, the emoji inside the pill. `TabBarTest` hosts the bar at its own height, as the Scaffold does (a
  host that stretched its cells to 78 dp had hidden the corners), and reports every miss at once. The JVM's fonts
  are not a phone's: the emulator judges a size. All ViewModels are
  Activity-scoped so state and playback survive tab switches and that re-creation; a turn of the
  phone re-creates nothing (`configChanges` in the manifest, "Sideways" below);
  the one exception is the game's round, which the tab bar resets (`NotesViewModel.leaveTab`)
  when the notes tab is left, closing the game too, so the child always comes back to the grid and a zero score. The screen
  neither dims nor locks while the app is in front (`ui/common/KeepScreenAwake`, the user's call on
  2026-11-17: a child plays with both hands on the flute, often reading the staff from a stand). It
  stays on while the phone sounds (the metronome, a tune played back, the tuner's reference note) or
  hears a note (the tuner's reading, Your turn's `heardNow`), and for five minutes after that or after
  the last touch, key or return to the front (`MainActivity.onUserInteraction` and `onResume`); then
  the phone's own timeout takes over, so a phone left open still locks itself. A note heard counts, an
  open microphone does not: the tuner listens whenever its tab is open and Your turn waits for its first
  note without end. In the background the phone sleeps as usual. Before 2026-11-17 the screen stayed on
  only while the metronome played, the tuner listened or the flute's tune ran. While the metronome plays, the bottom bar's 🥁 hops on every beat
  on every tab (since 2026-11-03: `TabBar` with `rememberBeatFlash` / `hopOnBeat` from
  `ui/common/BeatFlash.kt`, the same hop as the ring's animal), so a running drum is visible
  everywhere and one tap on it reaches Stop; a screen reader hears that tab as "Playing"
  (`tab_metronome_playing`).
- The day/night switch (`ui/common/ThemeSwitch`, the user's call on 2026-11-07, "add theme change button
  near flags"): a round button just before the flag, a moon by day (tap it for night) and a sun by night, the
  picture saying what the tap does as Play shows while stopped, no words, and sized in dp like the flag. A
  screen reader hears a "Dark theme" switch (`theme_dark`). The choice is `ThemeChoice` in `SettingsStore`:
  `SYSTEM` (the phone's night setting) until the first tap, then `LIGHT` or `DARK` for good, a two-way switch
  with no way back to the phone's setting, as a child needs none. `ThemeViewModel` holds it and `MainScreen`
  applies it: it computes `dark` and wraps the frame in `FluteAssistantTheme(darkTheme = dark)` itself
  (`MainActivity` only calls `MainScreen()`), so a tap changes the colors in place; it never goes through
  AppCompat's night mode, which would re-create the Activity and stop a playing tune. `SystemBarsFollowTheme`
  (`ui/common/SystemBars.kt`) calls `enableEdgeToEdge` again with the app's answer, so the phone's bar icons
  match the app and not the phone. The rail has no theme switch: the short rail (360 dp) has no spare height
  (another 38 dp button would take the tabs from about 60 to 49 dp, and at large text the words would be squeezed
  under the pills; until 2026-11-25 onto the open tab's outline), and sideways is for playing, not settings; a child turns the phone upright to
  change it. `ThemeSwitchTest` covers the button and its place before the flag.
- Each screen is split into a stateful `MetronomeScreen` / `TunerScreen` / `NotesScreen` /
  `FluteScreen` (ViewModel, permissions, lifecycle) and a stateless `MetronomeContent` /
  `TunerContent` / `NotesContent` / `FluteContent` taking state plus callbacks (`FluteScreen` is also handed the metronome's state and
  ViewModel, for the flute's speed knob, its panel and the book switch). The `*Content` composables are what the Compose
  UI tests render, wrapped in the test-only `LocaleProvider` to pin the language.
- The look comes from the Claude Design canvas (see `.superpowers/design/flute-assistant-screens/`):
  white cards (`Stage`) on sky blue, or navy in dark mode, with dynamic color off; the tokens that
  change with the theme are `FluteColors` (read through `FluteTheme.colors`), the bright fills that
  never change are `Sun` (yellow = now: the current note's ring and band, a pressed key's ring, the sounding beat, the
  current balloon, the stars, the speed knobs; and three pictures, not states, kept yellow as builder's calls: the
  language list's ring round the chosen flag, the microphone card's disc and the tuning guide's flute head; until 2026-12-01 also what was chosen, which is `FluteColors.chosen`
  since, sky by day and a light pill at night, the user's "b light, a dark", spec `2026-12-01-tick-tints-chosen-design.md`),
  `Go` (the Sound switch), `Stop` and `NoteLetterColors`, one per letter
  (Rainbow since 2026-12-01, the user's pick: full-strength colors that read on the white card and the night's, beside
  the night's staff lines and under their black names, E a gold and no longer `Sun`; the pastels before; spec
  `2026-12-01-note-colors-rainbow-design.md`), which `noteColor(midi)` applies wherever a note is named (not to the notes on the flute's staff, which are ink like paper
  since 2026-11-30 but for the current one, in its letter's color, `FluteColors.litNote` (since 2026-12-01),
  `flute/DESIGN.md`; a sharp takes the letter below, a flat the letter above:
`NoteSpelling`, C♯ E♭ F♯ G♯ B♭ since 2026-11-16). Text on a
  bright fill is always `InkOnFill`, with one exception (2026-11-07): the notes tab's keys (picker and summary) sit on `noteTint`
  (`ui/common/Labels.kt`, the letter's candy tint, `FluteColors.noteTints`, since 2026-12-01; the letter color at 0.3
  over the card color before), which in dark mode is a dark surface and
  not a bright fill, so a key's label takes `colors.text` there (`NoteKey`, `ui/notes/DESIGN.md`). Everything pressable is a `ChunkyButton` / `Modifier.chunky`
  (thick ink outline, solid shadow, sinks 3 dp when pressed; a faded one goes through `fadedUnless`, as `Modifier.alpha` cuts the shadow off flat, but a key: an off key is a crisp gray key since 2026-12-01, `track` with its outline and shadow whole, its name in the muted text (about 6 to 1 on the gray in both themes) and an emoji or a picture at 0.45, as the whole key at 45 percent showed its Rainbow color muddy through the card at night; spec `2026-12-01-speed-ring-and-off-keys-design.md`); big actions are `BigActionButton`,
  the one place with white on color: a drawn icon and the word in `OnAction` on `ActionGo` (deep
  green: Play, OK, Again, Yes), `ActionStop` (deep red: Stop) or `ActionListen` (deep blue: the
  flute's Your turn), for contrast (canvas, 2026-10-24); the flute's Play and Your turn stack the
  icon over the word (`stacked`), since two pills with the word beside the icon do not fit a phone.
  Contrast audit of the light theme (2026-11-11, WCAG 2.x on the tokens): the palette passes except two things,
  fixed and pinned by `ThemeContrastTest`. Material's `error` (the tuner's "microphone failed" text) is the coral
  `Stop` in dark but `ActionStop` with `OnAction` on it in light, as the coral is 2:1 on white; the tempo wheel's
  neighbors keep `NEIGHBOR_ALPHA` (0.75) of the muted text, as 0.45 was 2:1. Left as the canvas drew them, on
  purpose: the pale `border` (1.3 to 1.5:1, only on things that cannot be pressed, bar the microphone card's quiet
  pill), the `track` and `staffSpace` fills, the tempo bands (one sky blue since 2026-12-01, deeper as it gets faster,
  the user's "ring A": the pastel rainbow before was a second rainbow beside the notes', its red the C's and Stop's),
  the ghosted clef and the note-colored ring (the
  note's name is inside it). A chosen `ModeChoice` / sideways pill / open book is `FluteColors.chosen` (since
  2026-12-01; `Sun` before, 1.38:1 on white): 1.44:1 from a plain white pill by day, with the same outline, so by day
  the state is carried by the fill alone, and 10.8:1 at night.
  The font is Nunito (three static weights in `res/font`, license in `docs/licenses/`); the canvas
  used Fredoka, which has no č, ć or đ. Icons are emoji (`Emoji`, hidden from accessibility), plus
  the chevrons, arrows and tick of the tuner and the big buttons' play, stop, done, again and
  microphone icons in `AppIcons`. The app icon's picture is one vector, `@drawable/ic_app_art` (the Android
  robot playing a flute, since 2026-11-07; Google's robot, modified under
  CC BY 3.0, so the credits show the attribution line `credits_android_robot`): the launcher insets it
  into the adaptive icon's safe zone, `AppLogo` puts it on the golden rounded square in the top bar,
  and `tools/IconGen.java` draws the same shapes for the PNGs and the Play listing. Note names are shown with the octave raised as every canvas board draws it, a `sup` at 0.48 of the
letter, its top level with the letter's top, 1 sp after it (`noteText`, matched on 2026-11-02, built from
  `noteLabelParts`) in a round `NoteBubble`; English keeps scientific octaves (C⁴), Croatian the
  school ones (c¹), and accessibility and tests still read the plain `noteLabel`.
- On a short screen (360 x 640 dp, large text) the ring and the tuner's pitch window shrink to
  fit, so Play and the status line stay in view; only below a tab's minimum height
  does `Modifier.fitOrScroll` make it scroll (a fixed-height column, so weights still work). The
  notes tab scrolls a little on such phones rather than shrink the staff's places, and the flute
  scrolls below its screens' own least heights as before (`RunningFitsHeight` until stage 3 of 2026-12-10; since that day
  the first screen's `PageGeometry.LEAST_SCALE`, a run's too since stage 3, and the writing screen's 582, `WritingKeysGeometry`, since stage 4; `WritingFitsHeight`, 574, from 2026-12-10) (its speed panel, like the metronome tab, only
  below the least height `MetronomeStageColumn` keeps).
- The credits (`ui/common/Credits.kt`, the user's call on 2026-11-05): a long press on the app icon
  (`CreditsLogo`, in the top bar or at the top of the rail) opens a `Dialog` with the version, the
  website's address (`credits_website_url`, flute-assistant.bertlab.hr), the copyright, the
  Android robot's line and, since 2026-11-30, the flute's (`credits_flute_sound`, the user's "add credit line", first
  for Ixox Flute, CC BY 4.0, and since the voice became a soundfont's flute the same day for MuseScore General and its
  makers, Frank Wen, Michael Cowgill and S. Christian Collins, MIT; a line of words like the robot's, no link), and no repository address (the user's call: users do not need it). On
  2026-11-11 the user dropped the privacy policy's address and the whole license part (the GPL line
  and its address): the website's footer leads to the policy. Play asks to find the policy inside
  the app; the user chose the website's address over it, so if a Play review flags the policy,
  look here first. A visible entry was drawn and turned
  down the same day as more load than it is worth. Nothing on screen shows it can, and a tap does
  nothing, so the main screens stay as sparse as ever; a screen reader is offered the long press as
  an action. On 2026-11-28 the user weighed a tap and kept the long press: a tap would put the Tune
  library's browser two taps from a child while the Teacher Approved review is open. Keep it: section 7(b) of `NOTICE` has forks keep this credit, the flute's line names the makers of its sound (their MIT notice itself is in the app as `assets/flute/LICENSE.txt`), the robot's CC BY line
  must be shown, and it is the only place the app names the website. The address was plain text, never a link, until
  2026-11-28, when the user asked: "make web page clickable to open in browser". Now it is underlined in the text
  color, 48 dp tall to tap, and opens the home page in the app's language (`credits_website_link`: each language's own, `/hr/`, `/es/`, `/it/`, `/de/` or `/fr/`, and `/` in English, since the site speaks the six on 2026-12-18) the
  way Tune library opened its page (the flute's Load drawer's 🌍 since 2026-12-11). It is not logged: `CreditsLogo` opens it
  itself, because `MainScreen`, which logged the library's until 2026-12-11, was being edited by another session that day. From stage 2 (2026-11-26, spec `2026-11-26-musicxml-tunes-in-design.md`, "The
  credits") until 2026-12-11 it held two buttons over the small print: 🌍 Tune library ↗, which opened the website's tunes
  page in the browser (logged `flute.library_open` from `MainScreen`), and, after the stage's last gate, 📂 Open a tune
  file, Android's own file picker. On 2026-12-11 both went to the flute's Load drawer, opened by the tune's tab's 📂 (the
  redesign's stage 6; `flute/CLAUDE.md`, "Load"), with the same page, the same picker (`MainActivity`'s, handed down as
  `onOpenFile` to the flute) and the same log line. The credits are not a main screen, so their numbers are fine.
  Its strings are read before the `Dialog`, whose own window `LocaleProvider` does not reach. It stays
  open across a turn (the open state lives in `MainScreen`, see below), and it scrolls on a short window.
  The look since 2026-11-28 (the user said "buttons look off": the Croatian "Otvori datoteku s pjesmom" spilled out of
  its pill. They picked version A of three true-size mockups; spec `2026-11-28-credits-tidy-design.md`): a
  `CreditsCard` as wide as a tab's column (the window less 20 dp a side, at most 372 dp, so a tablet or a phone on its
  side keeps the phone's size). From the top: the logo at 72 dp, the name and the version (the two buttons stood under
  them, `track`-filled rows with a drawn ↗ on the library's, until 2026-12-11); then the small print above OK: the address
  as a link (underlined, in the text color), then the copyright, the robot's line and the flute's in `mutedText`. `CreditsTest` holds the width, and every word whole at 360 dp
  and twice the text in both languages.
- `ui/common/ValueWheel` is the snapping three-row drum behind the metronome's `TempoWheel`. Its
  content description stays on the `LazyColumn` node: the UI tests scroll it with
  `performScrollToIndex`.
- `ui/common/ModeChoice` is the pair of chunky pills on top of a tab (64 dp, 12 apart, the chosen one in the chosen color, a
  selectable group for a screen reader), lifted from the tuner's `TunerModeChoice` on 2026-11-07 and shared by the
  tuner's two modes and the notes tab's games until 2026-12-03, when the notes tab's grid of tiles took its games' place:
  it is the tuner's alone now. Change it for the tuner.

## The tour

Since 2026-12-23; spec `docs/superpowers/specs/2026-12-22-onboarding-tour-design.md`, which holds the words in six languages and the user's picks; the
rules that must not break are in `tour/CLAUDE.md`.

- **Why.** The user: "today user is overwhelmed with options and many tabs and buttons, one will close app very soon if one don't
  know what is looking for". A new install opens on Twinkle in slot 1 with the tour standing: the child plays before reading.
- **First and again.** The first tour (Tunes) ends at the robot, "tap me for help", on ✕ and Back too; a tour played again just
  ends. Each tab's own is short: the metronome's speed and beat; the tuner's window and Tune, or its microphone card; the notes
  tab's two kinds of games, or the open game's one line, or the scales' pictures or stickers; the Fingers tab's letters and first
  chart.
- **What it does to a tab** it gives back: the child's tune, the metronome's speed (`MetronomeSettings.putAside`), its sound. The
  tuner's guide and the notes' picker close first; a balloon's or a scale's round goes on under its line.
- **Not measured in the app** (no analytics, the user's pick "a"): Play Console's figures only.

## The phone's Back

Since 2026-11-10 (the review of that day: on the emulator, Back on the notes picker and on the shelf dropped to the
launcher, and no `BackHandler` stood anywhere; the user's phone has three navigation buttons, so Back is one tap
under the tab bar). Each panel that takes a tab's place takes Back as its own way back, and nothing new is drawn:

- the notes picker: as its OK (`OpenGame`, in `NotesContent`); a notes game: as its ⬅️, to the grid (since 2026-12-03; the picker's own
  Back, above, goes first); the grid has none, so Back there is the phone's;
- the flute's speed panel: as its OK, after an open tempo wheel, which closes first; the flute's writing screen: as its
  ✓ OK, to the first screen (since 2026-12-10, `flute.write_ok` with `how=back`; the first screen has none, so Back there
  is the phone's); the slot drawer (since 2026-12-10; the shelf's tap on the open book before): it closes with nothing
  changed (`flute.shelf_close`; the Load drawer, since 2026-12-11, the same way with `flute.load_close`), before the screen
  under it, as it is composed last over every screen (and writing's Back is off while it is open: a turn composes writing after it, and the last handler added is asked first); the microphone card: as Not now; a tune that runs, Play or Your turn: as Stop
  (`FluteContent`, a handler in each branch, and Compose asks the one composed last first);
- the metronome tab: an open tempo wheel closes (`MetronomeContent`);
- the tuner tab: the guide to tuning the flute closes (`TuningGuide`, since 2026-11-14);
- the tuner opened from the Fingers tab's flute: back to the Fingers tab, its note still chosen (since 2026-11-18, the
  user: "go back from tuner to fingering when user land on tuner from fingering"). `MainScreen` keeps the way back
  (`TabRoute.back`) and takes Back with `BackToTab`, composed before the tab, so an open guide closes first; a tab
  chosen on the bar or the rail forgets it (`TabRouteTest`, `BackToTabTest`);
- the language list and the credits are a popup and a dialog and always closed on Back. A tune opened from a file
  closes both too and shows the flute tab, through `TabRoute.select`, so a way back to the Fingers tab is forgotten
  (since stage 2; `MainScreen`'s `LaunchedEffect` on the inbox).

With nothing open Back is the phone's: it leaves the app, as before, and a running metronome plays on. The tuner
takes none but for its guide and the way back to the Fingers tab (its microphone card has no way back: the tab is the microphone). The handlers stand above each
`LocalSideways` branch, so a phone on its side has them too. Tests press it with `BackKey` (androidTest, `ui/common`):
`Watch()` in the content, `press`, and `taken` for "Back is the phone's here"; a Back nothing takes would close the
test's own Activity, so `press` refuses one.

## Sideways (a phone on its side)

Since 2026-11-05; the design, the mockups and who decided what are in
`docs/superpowers/specs/2026-11-05-landscape-design.md`. Each tab's sideways screen is described in
its own folder's CLAUDE.md; this is what they share. Before it the app rotated but had no sideways
layout: the bars left about 209 of 411 dp, so every tab was cut off. The moment it is for is a
child who props the phone on a music stand and plays with both hands on the flute, so the metronome,
the tuner and the flute's Your turn must read from arm's length and need no tap until Stop.

- **When.** `SidewaysGeometry.isSideways(width, height)`: the window is wider than tall and at least
  600 dp wide, in both sideways directions. It follows the window, not the device, so a narrow pane of
  a split screen keeps the upright layouts (which already scroll there). `MainScreen` reads the window in a
  `BoxWithConstraints` and provides `LocalSideways` (static: it changes only with the window, and then the
  whole screen is laid out again anyway). Screens read `LocalSideways` and branch inside their `*Content`: the
  metronome, tuner and notes with an early `return` into a `*Sideways` composable (the upright body is untouched),
  the flute inside `FluteContent` over the same lambdas for the tune, the keys and the Play row, and the
  microphone card by itself, which gives the tuner and the flute theirs; never
  `LocalConfiguration`, which the tests' `SidewaysHost` does not move. The one thing that reads a
  configuration is the flag (`AppLanguageSwitch`): it reads `LocalResources.current.configuration`, the
  resources the words come from, so the flag cannot disagree with them after a turn. The orientation is
  never locked.
- **`SidewaysGeometry`** (`ui/common/Sideways.kt`): the sideways sizes as plain dp floats, like
  `StaffGeometry`, so `SidewaysGeometryTest` pins what the three phones it was drawn for get (915 x 411,
  800 x 360, 640 x 360). The screens read these: the rail (92 wide, 84 under 400 dp tall,
  `isShort`), the right column (116, 100), the card, the keys, the running staff's scale, the ring, the
  big beats' gaps and cap, the tuner's window and where its fingering stands. Some sizes stay local
  to the screen that draws them (the metronome's panel and well, the picker's keys), and `bigBeatUnit`
  is what the tests hold `BeatBubbles` to: no screen calls it. `CARD_CHROME` is 38 (the card's padding
  and border) although the border takes no layout room, so the real inset is 32: upright's least heights
  (`RunningFitsHeight` until stage 3 of 2026-12-10, and `WritingFitsHeight` until stage 4) counted the same 38, and the spare 6 dp gives c3's stem its room.
- **The frame.** `SideRail` replaces `TitleBar` and `TabBar`: from the top the logo (`CreditsLogo`, its
  long press opens the credits), the five tabs as emoji over word in `AppTab` order with the open one's
  emoji in a pill of the chosen color (`TabItem`, shared with the tab bar; the whole tab was the pill until 2026-11-25), and the flag (`AppLanguageSwitch`). It never
  rearranges, not even when a tune starts. The drum hops on every beat as in the tab bar, and a screen
  reader still hears "Playing". There is no title: the open tab's pill says which is open, and a screen reader
  hears it as the selected tab. The rail's words may shrink to 7 dp (the bar's floor is 9 dp) because
  "Metronome" was cut short at large text and a cut word is worse than a small one. The rail's sizes are
  in dp where the text size would break a cell: the floor and the emoji over the word do not grow with the text (a
  floor of 7 sp is 14 dp at twice the text, wider than "Metronome" has room for), and the word grows only a little
  (at twice the emoji and the word took the whole cell and the open tab's outline cut the word). With five tabs
  (2026-11-17) a cell is about 48 dp tall on the short rail and 55 on the 411 dp one (60 and 66 with four): the
  short rail's emoji is 20 dp at the most and its word does not grow (`RailLookShort`, `wordGrowth` 1.0), the taller
  rail's emoji is 24 at the most and its word grows to 1.1 times (`RailLook`), the most `SideRailTest` passed with at
  twice the text. Each tab fits its emoji to its own cell (`TabItem`, since the review of 2026-11-17): it measures
  its word, which keeps its size, and draws the emoji in what the word leaves (in its pill since 2026-11-25: 52 x 36
  dp on the taller rail, 46 x 30 on the short one, both drawn smaller together), through a layer's scale, down to 0.6
  of its size (12 dp of the 20), so the word keeps clear of the pill at any height. An emoji's
  line is about 1.37 times its size on a phone (the emulator, 2026-11-17), and so the 360 dp rail draws its emoji at
  about 19 dp and the 411 dp rail at about 23.5 (`SideRailTest` holds nine tenths and nineteen twentieths); a window shorter than the rail was drawn for (a phone on its side
  with the display size set larger, about 320 dp) draws it smaller still. Until then the rail worked the cell's
  height out by hand from its paddings and gaps, counted an emoji's line as 1.2 times its size and the cell's other
  needs as 24 dp (`RailCellRoom`), and cut the size to a whole number of sp: the documents said 20 at 360, the rail
  drew 19, and five tabs' numbers would have had to be searched again for a sixth. The bar's tabs fit themselves the
  same way; at twice the text its 66 dp are just enough (40 for the pill, 3, and the grown word's 22.75). The language list
  opens beside the rail (`LanguageSwitch.listOffset`): above the flag it would cover the tabs. A camera
  cutout: the rail's background runs under the one on its side and its contents stand clear, and the tab's
  box clears the one on the other (`EndCutout`); sideways `Scaffold` gets `WindowInsets.systemBars` rather
  than its default, which also takes the cutout and would double it. The emulator has no cutout of its
  own: `adb shell cmd overlay enable --user 0 com.android.internal.display.cutout.emulation.hole` (also
  `.tall`, `.corner`, `.double`; `disable` afterwards) shows the rail and the right column clearing it in both
  sideways directions, but only a real phone's camera settles it.
- **`SidewaysPage`** (`ui/common/SidewaysPage.kt`): the shape every tab has, where am I on the left (the
  rail), the thing itself in the middle (the white card, `Stage`, 8 dp margins), what to do on the right
  (a column, `column = null` for none). Its first child sits at the top, its last low, the same spot on every
  tab (near the stand's ledge, under the right hand), and a lone child goes low too
  (`Arrangement.SpaceBetween` alone would send it to the top). `SidewaysActionButton` is the stacked
  `BigActionButton` (116 x 104), `SidewaysPlainButton` the quieter emoji-over-word one (84 tall, or 92 and
  80 for the tuner's modes; no emoji means the word alone, for "Not now"). The flute's writing screen has no
  column, so it does not use the page. Words shrink with `autoSize` and use relative line heights: before
  Android 14 font scaling is linear, and a fixed line would not fit.
- **`HideSystemBars`** (`ui/common/SystemBars.kt`): while a phone is sideways the status and navigation bars
  hide, which gives the running staff its full size (with them 48 dp of the height goes); a tablet keeps them
  ("Tablets"). A swipe from the edge brings them
  back for a moment (`BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE`). They return upright and stay in split screen, where
  they are not the app's to take. The activity handles the change into and out of split screen itself, so
  the effect also listens to it: `enabled` does not change when a wide pane is dragged to full screen.
  **Android shows its own one-time "Viewing full screen / To exit, swipe down from the top" prompt with a
  "Got it" button the first time the bars hide.** It covers the middle of the screen until it is tapped, shows
  once, and an app cannot turn it off; a child on the stand meets it once. Kept on purpose (the staff needs the
  height); the user decides whether it is worth it. Another system overlay: when the microphone opens (the
  tuner, Your turn) Android draws its green microphone chip, with the clock, over the top of the rail and of
  the right column for a few seconds, bars hidden or not; there is nothing to do about it.
- **A turn re-creates nothing.** `MainActivity` declares `orientation|screenSize|smallestScreenSize|screenLayout`
  and, since 2026-11-06, `keyboard|keyboardHidden|navigation` in `configChanges`, and not the locale: the language
  switch relies on re-creation. The keyboard flags are for a tablet's keyboard case attached during a tune; Android
  17 does that by itself for an app targeting 37 (Google's Android 17 beta post, and seen on the emulator, where
  a manifest without them still reported them), older Android does not. So a tune, Your turn, the
  tuner and the metronome run on through a turn, and an open panel (speed, the flute's slot drawer and Load drawer, picker) stays open. Going
  to the background (Home) still stops the flute (`flute.stop reason=leave`). `TurningThePhoneTest` reads the
  flags the activity reports and `ManifestFlagsTest` the manifest's own, as on API 37 the two differ.
- **One call site for the tab.** `MainScreen` writes the `when (selectedTab)` once and hands it to the stateless
  `MainFrame` as its `tab` slot; `MainFrame` calls it in one place, a `BoxWithConstraints` in a `Row` that holds the rail only
  when sideways, so a turn only recomposes it. Were the tab composed in an `if (sideways) ... else ...`, it would
  leave the composition on a turn and `FluteScreen`'s lifecycle effect would call `leaveTab()` and stop the tune:
  the same loss the manifest flag prevents, by another road. `MainFrameTest` guards it: a tab with a
  `DisposableEffect` and a `remember`ed object is flipped upright to sideways and back, and must be entered once,
  never disposed and made once (checked by putting `tab()` in two branches, which fails it). The real run is still
  worth a look after a change to the frame: a turn during Play with no `flute.stop reason=leave` in
  `adb logcat -s FA.Flute`. For the same reason the credits' and the language list's open state is held in
  `MainScreen` (one `BarPanels`: `creditsOpen`, `languageOpen`) and passed to whichever bar shows: the logo and the flag move
  between the top bar and the rail, and state kept inside them would be lost.
- **Tests.** `SidewaysHost(width, height, fontScale, sideways)` (androidTest) forces a window size and
  `LocalSideways`; it takes the rail off the width, so a test with `SideRail` beside a tab forces its own full
  size. Its density is floored, so it is about 0.5 % larger than asked. **`assertIsDisplayed` does not prove a
  fit**: what spills past a window is still displayed, and a word cut short still has its node. Compare
  `getUnclippedBoundsInRoot()` with the room, and ask `GetTextLayoutResult` about words (`hasVisualOverflow`, line
  breaks only at whitespace; for a plain `Text` this action hands back a paragraph as wide as the room and a box as
  wide as the word, so `hasVisualOverflow` is always true there: see `TabletFitTest.assertWhole`). Text also measures a little differently at the phone's real density, so a tight fit
  is worth one run with the emulator itself sideways (the rail's "Metronome" failed only there). A flip of
  `LocalSideways` alone cannot show that a key held through a turn is released: the Compose test dispatcher
  handles the gesture's cancel at once, where a phone throws it; `FluteSidewaysTest` cancels the gesture by a
  density change instead, and the real rotation is checked by hand (`ui/flute/DESIGN.md`).

## Tablets

Since 2026-11-06; the design, the numbers and who decided what are in
`docs/superpowers/specs/2026-11-06-tablet-design.md`. The reason is the Play Store, not a child: the user
has no tablet and wants the app to look right to someone choosing it on one, so a tablet screen is judged
as a screenshot. Before it nothing was broken, but every control stayed phone-sized in a big empty card.
The user picked this over one uniform scale of the whole app.

- **When.** `TabletGeometry.isTablet(width, height)` (`ui/common/Tablet.kt`): the window's shortest side is at
  least 600 dp. It follows the window, not the device, and `MainScreen` reads it where it reads `isSideways`.
  Upright or sideways is decided exactly as on a phone.
- **The tab zooms, the frame does not.** `MainFrame` draws the tab at a higher `LocalDensity`, by
  `TabletGeometry.tabZoom` of the room the bars leave, so the phone layouts are laid out in a smaller logical
  area and come out bigger: about 560 x 745 upright and 830 x 526 sideways on a 10-inch tablet, a zoom of 1.43.
  One provider covers every tab, panel, picker and summary, words and touch included, and `SidewaysGeometry`
  needs no change, as it is handed logical sizes like any other layout. `TitleBar`, `TabBar`, `SideRail`, the
  language list, the credits and the snackbar are outside it and keep their phone sizes. The provider stands on
  a phone too, at 1, for the one call site ("One call site for the tab"). A window too short to grow, a foldable
  or a split pane, stays at 1 with its phone sizes; the zoom stops at 2.
- **What a tab adjusts on top of it** reads `LocalTabZoom`, which is 1 on a phone: the flute's keys and staff
  (`ui/flute/DESIGN.md`). The rest is simply the phone layout, zoomed; keep it that way unless a screen shows
  why.
- **The density.** `Density.zoomedBy`: at 1 it is the frame's own density object, so a phone is untouched by
  construction. When zoomed it is a plain `Density`, which keeps Android's curve for large text (at twice the
  text 24 sp is 36 dp, not 48): measured equal to Android's own at every font scale on 2026-11-06, and
  `TabletDensityTest` holds it there, as a Compose update could change that.
- **Bars.** `TabletGeometry.hidesSystemBars`: a tablet keeps them sideways, as hiding them only ever bought
  height on 360 to 411 dp phones, and so it never meets Android's "Viewing full screen" prompt.
- **Tests.** `TabletHost(size, fontScale)` (androidTest) forces a `TabletSize`'s logical area, with the limits of
  `SidewaysHost`. The sizes are the tab areas of Google's test sizes, after the bars. A real tablet has not seen
  this app: the emulator fakes one (the `emulator` skill), so the look and the audio on real hardware are unchecked.
