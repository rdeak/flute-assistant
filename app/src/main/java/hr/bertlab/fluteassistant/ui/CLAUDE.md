# UI conventions

This file holds only what must not be broken. The frame, the look, the sideways layout and tablets,
with the reasons and who decided what, are in `DESIGN.md` beside it (not loaded by itself: read the
part named under "Read first" before you change that part). The rules every screen keeps are in the
root CLAUDE.md, "Kid-friendly UI constraint".

## How a screen is built

- One Activity. `MainScreen` hosts the frame (upright: `TitleBar` and `TabBar`; a phone on its
  side: `SideRail`) and the open tab. All ViewModels are Activity-scoped, so state and playback
  survive tab switches; the two exceptions are the notes round, which the tab bar resets when that
  tab is left (and its game closed, so the next visit opens the grid), and a ♯♭ waiting on the Fingers tab, which leaving drops (`FingersViewModel.leave`).
  What a tab drops when it is left is one branch of `MainScreen`'s `onLeaveTab`, a `when` over every
  tab, so a new tab has to say.
- Each tab is a stateful `XScreen` (ViewModel, permissions, lifecycle) and a stateless `XContent`
  that takes the state and the callbacks; the flute, the notes tab and the tuner take theirs as one object
  (`FluteActions`, `NotesActions`, `TunerActions`). The `*Content` composables are what the UI tests render.
- A ViewModel holds no rules of its own: they are plain classes in `domain/` (root CLAUDE.md,
  "Architecture"), and the ViewModel gives them the clock, the sound, the storage and the log.
- Shared pieces are in `ui/common` and never import a tab's package; a tab hands them what they
  need (the flute gives `rememberSharedWordSize` its two words and its buttons' size).

## Rules

- **One call site for the tab.** `MainFrame` calls its `tab` slot in one place. Composing the tab
  in an `if (sideways) ... else ...` makes it leave the composition on a turn, and the flute then
  stops its tune (`MainFrameTest` guards it). For the same reason the credits' and the language
  list's open state lives in `MainScreen`.
- **A turn re-creates nothing.** `MainActivity`'s `configChanges` hold the orientation, size and
  keyboard flags and never the locale: the language switch relies on re-creation.
- Screens read `LocalSideways` and `LocalTabZoom`, never `LocalConfiguration` (the tests' hosts do
  not move it). State that must survive a turn sits above the sideways branch.
- **Tablets:** the tab zooms (`MainFrame` raises `LocalDensity` by `TabletGeometry.tabZoom`), the
  frame does not. Only the flute adjusts anything on top; keep the rest "the phone layout, zoomed".
- The day/night switch never goes through AppCompat's night mode, which would re-create the
  Activity and stop a playing tune: `MainScreen` wraps the frame in `FluteAssistantTheme` itself.
- Text on a bright fill is `InkOnFill`; a note's color is `noteColor(midi)` for a sound and `noteColor(pitch)` for a written note (its letter's: D♯ is D's,
  since 2026-12-02). Everything pressable
  is a `ChunkyButton` / `Modifier.chunky` (but places on a page, which keep no raised look: the staff's lines and steps,
  the empty staff's dashed hint and, since 2026-12-10, the flute's first screen's dashed 🎹 ＋ strip and, since 2026-12-17, its folded piano's strip and the ▾ ▴ chips that
  fold and show the piano, `flute/CLAUDE.md`, "The piano folded"; since 2026-12-15 a
  chosen part's ✕ and handles on that page, drawn in the caret's blue as a phone's text handles, each 48 dp to the touch,
  `flute/CLAUDE.md`, "A part of the tune"); a key that is off (`ChunkyKey`, the flute's and Fingers' keys) is a crisp
  gray key, `track` with its whole outline and shadow, its name in the theme's muted text, whole, and an emoji or a
  picture at 0.45 (since 2026-12-01, the user's "keys B"; do not fade a whole key again); any other faded one goes through `fadedUnless` (`Modifier.alpha`
  cuts the shadow off flat). Emoji that are pictures are sized in dp, so large text does not grow
  them out of their room: `Emoji` (`ui/common/Emoji.kt`) takes a size in dp and nothing else since 2026-12-22, when its
  overload in sp went with the places that still used it (the tuner's sparkles, the microphone card's disc and pill,
  `SidewaysPage`'s column, the notes tab's stars, trophy and picker, the metronome's knob, ring and beat animal): at
  twice the text those drew twice as large in rooms that had not grown. The tuning guide's pictures used it too, inside
  their own fixed text scale (`TuningGuidePictures`), so there only the unit changed and nothing on screen. At the usual
  text size every one is drawn as before, to the pixel. The smallest a shrinking word gets is a size in dp too (`Dp.asTextSize()` and `WordFloor`,
  `ui/common/TextFloor.kt`): a floor in sp doubles at the largest text and pushes the word out. A word that shrinks says so with
  `shrinkTo(floor, max)` (the same file, since 2026-12-04; the tabs' one line, `LineText`, too since 2026-12-19: its own steps drew a
  line that fits a quarter sp under its size), whose floor is a `Dp`: do not hand `TextAutoSize.StepBased` a floor in sp in
  a new place. No place does since the same day: the twelve that did (the title bar, the tuner window's note name, the big action
  button's word, the microphone card's three, the flute's name pill, mark bubble and empty-staff hint, the metronome's sideways figure,
  the notes tab's sideways picker title and summary headline) became sizes in dp at the user's word, looked at on the emulator at twice the
  text, where the title and the flute's signed names had been cut ("Metrono", "ci") and are whole now.
- **A tap on the logo is the robot's tour** (since 2026-12-23, the user's pick; `tour/CLAUDE.md`): `AppTour` joins the layer and the
  tabs, and a tab gets only `tourStop` and `onTourDone`. A new control the tour lights marks itself with `Modifier.tourTarget`.
- The credits stay behind a long press on the logo (a tap for them was weighed and turned down on 2026-11-28), and since
  2026-11-11 hold no privacy or license lines (the user's call; Play asks for the policy
  in the app, so a review that flags it starts here, see `DESIGN.md`). Keep them: `NOTICE` section 7(b)
  needs the author credit and CC BY the robot's line; and keep the flute's line (`credits_flute_sound`, since
  2026-11-30: the sound is the flute of the soundfont MuseScore General, and the line names its three makers and the
  MIT License; since 2026-12-08 the same line names the piano's sound, from the same soundfont; the license's own
  condition, its notice in every copy, is met by `assets/flute/LICENSE.txt` and `assets/piano/LICENSE.txt` in the app
  and by `NOTICE`, so no license text comes onto a screen). The website's address is a link since 2026-11-28 (the user: "make
  web page clickable to open in browser"; plain text before): a tap opens the home page in the app's language
  (`credits_website_link`: each language's own, `/hr/`, `/es/`, `/it/`, `/de/` or `/fr/`, and `/` in English, since the site speaks the six on 2026-12-18) through `openInBrowser`, not logged. The credits keep the version, the address as
  a link, the copyright and the sound lines, and nothing else: the two buttons they held from stage 2 (🌍 Tune library ↗ and
  📂 Open a tune file) went on 2026-12-11 to the flute's Load drawer (the user: "review is less important than this
  feature"; `flute/CLAUDE.md`, "Load"), which opens the website's tunes page (`credits_library_url`, the name kept) in the
  browser, logged as `flute.library_open`, and Android's own file picker (`MainActivity`'s `OpenDocument` through
  `pickAnyFile`, handed to the flute as `onOpenFile`). That drawer is a child's screen: since that day a child's screen
  leads to the web (stage 2's rule that none did is history, spec `2026-12-10-flute-tab-redesign-design.md`, "Stage 6 and
  the Teacher Approved review"). The website's practice guide
  pictures the credits (its grown-ups' corner, `site/src/assets/guide/<lang>/credits.jpg`): a change to them retakes
  it with `tools/play-screenshots.sh guide credits` and reads the corner's words in `site/src/i18n/guide/<lang>.ts`. Beside the address and the
  Load drawer's 🌍, the one button that leaves the app, the microphone card's Settings, shows only once the phone will not ask again (`tuner/CLAUDE.md`,
  "Asking for the microphone").
- **A tune opened from a file** (a MusicXML file "opened with" the app, since stage 2) is read by
  `data/musicxml/FileOpener` and put in the `TuneInbox`; the flute's view model puts it into the open slot at once (since
  2026-12-10; a refusal's line instead) and says so (`FluteUiState.fileCame`); `MainScreen` then closes the credits and the
  language list, shows the flute tab on its first screen (`TabRoute.select`) and tells it so (`fileSeen`; `flute/CLAUDE.md`).
- **The phone's Back** is the way back the screen itself shows, wherever one is open: OK on the
  notes picker and the flute's speed panel, ✓ OK on the flute's writing screen (since 2026-12-10, to its first screen), the ⬅️ on a notes game (the picker's closes the picker, a game's goes to the
  grid, since 2026-12-03; the scales game's goes one step back, to the stickers, the four pictures and then the grid, since 2026-12-22,
  `NotesViewModel.scaleBack`), closing the flute's slot drawer (since 2026-12-11 its Load drawer too, since 2026-12-17 its clear drawer) before the screen under it (since 2026-12-10,
  `BottomDrawer`: composed last, its Back is added last and asked first, and writing's is off while it is open, as a turn
  composes writing after it), Not now on the
  flute's microphone card and on the notes tab's Hold card (since 2026-11-28) and scales card (since 2026-12-03; to the stickers since 2026-12-22), Stop while a tune runs, ✕ or OK on the tuner's guide, and it closes an open
  tempo wheel first. On the tuner the Fingers tab's flute opened, it goes back to the Fingers tab (since 2026-11-18,
  the user's ask; `MainScreen`'s `BackToTab`, composed before the tab so the guide takes Back first) until a tab is
  chosen on the bar or the rail. With
  nothing open it is the phone's and leaves the app. A new panel gets a `BackHandler` and a test
  with `BackKey` (androidTest): `DESIGN.md`, "The phone's Back".
- **The flute is the drawn concert flute, never the 🪈 emoji** (since 2026-12-24, the user: "everytime use just concert flute
  everywhere"; phones draw a wooden flute that reads as a recorder). A string may hold 🪈, as the sign: `LineText` and the
  drawers' `DrawerLine` draw the flute there (`common/FlutePicture`), a plain `Text` would show the emoji, and
  `FlutePictureTest` lists the strings that may have it. On the page, the card and the bar the drawing is `FluteColors.flute`
  (light lines at night); on a fill that is light at night too, `ic_part_flute`.
- `ValueWheel`'s content description stays on the `LazyColumn` node: the tests scroll it by it.
- `ModeChoice` is the tuner's alone since 2026-12-03: the notes tab's games shared it (two pills, three from 2026-11-28)
  until its grid of tiles took their place (`notes/CLAUDE.md`), and the flute's level used it from 2026-11-16 until the
  levels went, 2026-11-17. Change it for the tuner. Its pills' emoji is a size in dp since 2026-12-04 (the user's go, looked at on the
  emulator: at twice the text the picture doubled and the word ran into the pill's edge).
  `FingeringDiagram` (the fingering chart, its numbers in `FingeringGeometry`: since 2026-11-25 the fifteen touch keys as the
  child's teacher draws them on her sheet, a book's strip on a tube line from 2026-11-24, the whole flute from 2026-11-17) is
  shared by the tuner, the Fingers tab, the notes tab's Hold (since 2026-11-28, with the
  tuner's `quietKeys`, now beside it) and the notes tab's scales game (since 2026-12-03: its hero row shows the fingering of a
  note shown after a second miss, `FingeringDiagram(pitch)`, named as the note is written, and since 2026-12-08 it fills the name's row);
  the flute's Listen to me showed it after a wrong note from 2026-11-17 until 2026-12-11, when the user dropped it from the
  running screens (`flute/CLAUDE.md`). `AdviceLine` (the tuner's advice line until its one line took the advice on
  2026-11-18, then the flute's line on its side) went on 2026-12-11 with the flute's old running screen on its side: the
  flute's words row says that line on both. A key (`KeyLook.kt`: its look, `KeyShape`, `KeyDepth`,
  `drawKeyRing`, `SharpFlatPicture`, and the key itself, `ChunkyKey`, with `TapKey`, `SharpFlatKey` and
  `KeyName`) and the staff's signs (`StaffSigns.kt`) are in `ui/common` since 2026-11-17, as the flute's keys and the
  Fingers tab's are the same keys. So is `KeySignaturePlaces.of` since 2026-12-03, where a key signature's signs stand on the treble
  staff: it moved out of the flute's `StaffGeometry` so the notes tab's scales staff places its signs the same way (a tab never imports
  another tab's `ui` package), and the flute's staff is unchanged to the pixel (`StaffGeometryKeySignsTest`, `FluteScreenTest`);
  so are a staff's five lines, a note's ledger lines and a small staff's place heights since 2026-12-04 (`StaffLines.kt`:
  `drawStaffLines`, `drawLedgerLines`, `staffY`; the Fingers tab's staff, the notes game's, the scales game's, the game tile's and
  the flute's ledger lines each had their own loops): a staff hands them its own heights and sizes, so every staff's numbers stay
  its own, and the flute's tune still draws its five lines itself; text measured for a picture and drawn with its middle on a
  point goes through `drawTextCentered` (`CanvasText.kt`, the same day); every note-name pill's corners are `NamePill`'s
  (`NamePill.kt`, since 2026-12-12, the user's pick A from the emulator's pictures): 7/36 of the pill's height (about a fifth), the flute's 7 dp on
  its 36 dp names, which `StaffGeometry.PILL_RADIUS` reads, and so the piano writing stage's pills, Fingers' pill (`NotePill`) and the
  scales game's names; only the corner is shared, each pill stays its own, and the round things that carry a name (the bubbles, the
  beads, the balloons) and every key and button keep their shapes;
  `noteInWords` (`Labels.kt`) is the words of a string with a written note in it, its octave figure small and raised: the flute's
  "Get ready" and the scales game's lines say a note through it. `ChunkyKey` draws and speaks; each key brings its own gesture in its modifier.
- **Five tabs.** The bar and the rail take their words' floor, their emoji and the word's growth with the text size
  in dp (one `TabLook` each: `TabBar`'s `BarLook`, `SideRail`'s `RailLook` and `RailLookShort`; `TabItem` turns it
  into text sizes): with five, a floor in sp cut "Metronome". `TabBarTest` and
  `SideRailTest` hold every word whole at 360 and 412 dp wide, on the 360 and 411 dp rails, at twice the text.
  The flute's tab says "Tunes" / "Pjesmice" since 2026-12-17 (the user's yes to a name for what the tab holds, as the tuner
  and Fingers are about the flute too; "Flute" / "Flauta" before; the code keeps `FLUTE` and `flute` names). The j of
  "Pjesmice" hangs under the baseline the drum's hop is held to; a device test counts the gap in pixels on both rails
  (`SideRailTest`'s `assertTheDrumAtTheTopOfItsHopClearsTheWordsInk`).
  A tab measures its own cell (`TabItem`): the word first, at its size, and the emoji in what is left, drawn smaller
  where that is too little, so the rail's emoji sizes are the most and not what a 360 dp rail shows (about 19 of the
  20). Do not work a cell's height out from the bar's paddings again, or guess a line's height: a line is as tall as
  its font makes it, not its `lineHeight` (an emoji's is about 1.37 times its size, where the rail counted 1.2).
  The open tab's fill (`FluteColors.chosen`, sky by day and light at night since 2026-12-01: yellow means now, the
  user's "b light, a dark") and outline stand around its emoji only, a pill (`TabLook.pill`), the word under it (the
  user's pick B of 2026-11-25, after "Metronom" ran into a whole-cell pill's rounded corners and a fix that drew it
  smaller was turned down): do not put a word inside an outline again, or give a word less room to clear one. On the
  user's phone (412 dp) the five Croatian words are one size (`TabBarTest`); where a cell is narrow for a word it still
  gives way (English "Metronome" a tenth at 412, both long words at 360). Every tab lays its pill out, open or not, so opening one moves nothing (`TabBarTest`).
  The notes tab's 🎼, which phones draw black (`AppTab.drawnBlack`), is drawn white at night where its tab is not open
  (`FluteColors.blackEmoji`, `Modifier.drawnIn`; since 2026-12-04, the user: "on dark notes tab unselected is not visible,
  instead of black make it white when it's not selected, but when it's selected keep today styles"): on the open tab's
  light pill and by day it is the phone's own (`TabBarTest`, on a device). The other four tabs' emoji are in color: never tint them.
  Every tab stands on the same lines (2026-11-28, after the user: "position of all tabs labels and images in bottom
  toolbar are not placed same"): under the pill each cell keeps the line a word takes at its full size, measured
  (`TAB_WORD_LINE`) and the same in all five, and stands its word on that line's baseline, so a word that gave way is
  smaller on its neighbors' baseline and its picture stays where theirs are. Do not lay a cell out round its own word's
  height again: it centered a shorter stack, the picture lower and the word higher (`assertTabsStandAlike`, in `TabBarTest`
  and `SideRailTest`, compares the five cells; `assertTabFits` looks at one). `assertTabFits`
  holds word, pill and emoji; `TabBarTest` hosts the bar at its own height, as the Scaffold does (a stretching host
  hid the bug), and the JVM's fonts pass what the emulator does not, so a change to a tab's sizes is checked there.
- **One order** (the user, 2026-11-18: "idea is to make all tabs and views with same structure or order of
  elements"). Upright, a tab reads from the top: its choice pills, the line of words saying what to do, the buttons,
  then the card with the content. The tuner: Which?/Tune, its one line, then its card with the window and the flute
  (since the calmer Tune view of 2026-11-18 it has no buttons of its own: the window is Hear and the line opens the
  guide); the notes tab: the grid of games, or, in a game (since 2026-12-03, in place of Find/Hear/Hold pills), its ⬅️ with
  the feedback line beside it, the hero row (flames, the note, Pick; Hold's: the fingering and
  Pick; the scales game's: the scale's name and how far, or after a second miss the fingering, the row's whole width, with no
  Pick since 2026-12-22; before a round, the four pictures with their title beside the ⬅️ and no hero row or card, then a kind's stickers in
  the card under its title in the hero row: `notes/CLAUDE.md`), the card with the staff,
  Hold's balloon or the scales staff. The grid holds the notes tab's four games since 2026-12-03: Find, Hear, Hold and Scales. The
  flute's first screen follows it since 2026-12-11: at rest the knob and the tune's tab, then the page; while a tune runs, and
  while a refused file's words stand, its words in that row's place over the page (`flute/CLAUDE.md`, "One place for words";
  under the fingering from 2026-11-18, the user's one exception, until the fingering went from its running screens). A new tab
  or view follows the order; sideways layouts keep their own.
- **The one line speaks** (since 2026-12-02, the TalkBack walk-through; the user: "yes, start on the announcing lines and
  talking tuner"; spec `2026-12-02-announcing-lines-design.md`). Every tab's one line goes through `AnnouncedLine`
  (`ui/common`): the visible text is hidden from the screen reader and a layer over it says the words without the emoji
  (`spokenWords`: "A little higher", not "up arrow") as a polite live region. A screen reader is told only of a change
  to a line it already knows, never of a line that comes (Compose sends nothing for a new node; `AnnouncedLineEventsTest`
  reads the events): so a line stays one call whose words change (the flute's was two branches until the final review,
  and the ended run's line was never said), and a line whose coming is news is said on arrival (`sayOnArrival`: quiet
  for `SAY_ANEW_MS`, then its words), the flute's running line ("Get ready"), a refused file's (the shelf's until 2026-12-10;
  both are the first screen's words row since 2026-12-11, on its side since stage 5 of the redesign), Hold's (the balloon
  game starting) and the scales game's ("Start on G4": the staff's spoken name names no note, so the line is how a screen reader's user is
  told the tonic, at a sticker's tap, on Yes at the microphone card and on Again). The tuner, the notes game's Find and Hear and a reopened tab say nothing as they come. The tuner holds its whole line
  a second (`rememberSteady`, `LINE_SAID_AFTER_MS`: its words and its "How to tune" button together), as its advice can
  flip many times a second; the others change at once. The notes game says "Try again" again for a second miss
  (`sayAgainFor`), and the scales game for each miss (`ScaleState.missCount`: the words are the same for a miss on another note). Today: the tuner's `StatusLine`, the notes game's `FeedbackLine`, Hold's `HoldLineText`, the scales game's `ScalesLine`, the flute's
  words row (`flute/FluteFirstScreen.kt`'s `WordsRow`, upright since 2026-12-11 and on its side since stage 5 of the redesign,
  the same day: the run's words, the ended run's and a refused file's; `AdviceLine` said the run's on its side until then,
  and `RefusalLine` a refused file's there, over Play in writing's column, the shelf's `ShelfLine` until 2026-12-10). The line itself is written once since 2026-12-03, `TabLine` (`ui/common/TabLine.kt`,
  with its `LineLook` and the bare `LineText`; it was the notes tab's `GameLine`, and the tuner's line was a copy of it): the
  tuner's and the notes tab's three are calls to it, the flute's words row too (since 2026-12-11: a refusal's words a button to a
  screen reader, "OK", which clears them, as they cover the knob and the tab); `AdviceLine` and `RefusalLine` kept their own
  `AnnouncedLine` round `LineText` until they went, 2026-12-11. A new line is a `TabLine`: do not build one from `Text` again. A new line goes through it, its hiding modifier last on its text (first,
  the text's node took its outer box and a fit test failed); do not put a live region on a text of its own again.
  What TalkBack does with all this is for a phone: the ear checklist in `2026-12-02-talkback-walkthrough.md`.
- **A tab opens another only through `MainScreen`.** The Fingers tab's flute opens its note in the tuner
  (`onTuneNote`, since 2026-11-18): the Fingers tab gets a callback and knows no tuner, and `MainScreen` sets the
  tuner first and then shows it, and keeps the way back for the phone's Back (`TabRoute`, the open tab and its way
  back as one saved value, pinned by `TabRouteTest`; cleared by any tab
  chosen on the bar or the rail).
- **A test of a fit compares bounds.** `assertIsDisplayed` does not prove one: what spills past a
  window is still displayed. Compare `getUnclippedBoundsInRoot()` with the room, and ask
  `GetTextLayoutResult` about words (`assertWhole`, `ui/common/WholeText.kt` in androidTest). The measuring kit the sideways
  tests share (`bounds`, `width`, `height`, `assertNear`, `assertNearBySize`, `assertInside` a phone's window, `layoutOf`,
  `assertWholeWords`) is `ui/common/Bounds.kt` in androidTest since 2026-12-03, when four test classes each had a copy: add to it, do not copy it. What a layer
  scales (a tab's emoji) keeps its full size in `getUnclippedBoundsInRoot()`: read `boundsInRoot` there.

## Sideways

A phone on its side (the window wider than tall and at least 600 dp wide,
`SidewaysGeometry.isSideways`). Each tab keeps the pieces it shows upright and arranges them in a
`*Sideways.kt` file; `SidewaysPage` is the shape they share (the rail, the card, a column on the
right). The flute is the one exception since stage 5 of its redesign (2026-12-11): its first screen and writing each
arrange themselves for `LocalSideways` (`FirstScreen`, `WritingScreen`), and `FluteSideways.kt` holds its speed panel
alone (`flute/CLAUDE.md`). Its width goes to size and air, never to more things.

## Tablets

The shortest side at least 600 dp (`TabletGeometry.isTablet`). Judged as a Play Store screenshot:
the user owns no tablet, and no real one has seen the app.

## Read first (`DESIGN.md`)

| Before changing | Read |
|---|---|
| The top bar, the tab bar, the theme switch, the look, the credits | the list under the first heading |
| Anything on a phone on its side: the rail, `SidewaysPage`, system bars, a turn, its tests | "Sideways (a phone on its side)" |
| The zoom, the density, tablet tests | "Tablets" |
