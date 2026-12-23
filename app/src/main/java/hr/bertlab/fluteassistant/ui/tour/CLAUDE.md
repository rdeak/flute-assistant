# The tour

Since 2026-12-23 (spec `docs/superpowers/specs/2026-12-22-onboarding-tour-design.md`). The rules (stops, order, how it ends) are
`domain/tour`; this package shows them and knows no tab; `ui/AppTour.kt` joins the two; a tab's own part is beside the tab
(`FluteTour.kt`, `MetronomeTour.kt`, `NotesTour.kt`; the tuner's and the Fingers tab's are a line or two in their screens).

- **The lit control gets the child's own finger.** Four boxes round the opening take the other touches. One box with a hole would
  not do: a touch that hits a box reaches nothing under it.
- **A tab does one thing at a stop** (`tourActions`), and says it was done from its view model's state, never from the screen's
  copy, which is a moment behind when the app comes back.
- **The child's tune is only put aside** (`FluteViewModel.beginTour`/`endTour`): nothing is saved meanwhile. The first tour of a
  new install writes into slot 1, where Twinkle is the child's.
- **An open view of Tunes has its own help** (since 2026-12-23, spec `docs/superpowers/specs/2026-12-23-robot-help-per-view-design.md`;
  the user: "that view should have own robot help lines"): `FluteUiState.helpKind()` says which, `helpWithout()` leaves out a stop
  with nothing to point at. It is on the child's own tune with nothing put aside (`FluteViewModel.beginHelp`/`endHelp`, not
  `beginTour`), has no end bubble, and is over when the app is put away (`TourKind.ofView`). In Play the tune goes on under it and
  starts again at its end, both parts woken first, so there is a piano to put to sleep; it ends with the flute asleep. In writing it ends a held key and nothing else (what is chosen
  or waits stays). Listen to me stops, its screen standing (`runWaits`), and starts again from its count-in when the help is over,
  but not after a file or the app put away. All but Play's three switches are shown only: a tap in the light presses nothing. The
  two 🗑️ drawers have none, so the robot over them plays the tour of Tunes. A new view is a line in `helpKind()`.
- **No place is held in numbers:** a lit part marks itself (`Modifier.tourTarget`, `ui/common/TourTargets.kt`).
- **No stop may outlive its part:** what can go by itself (a round over, the microphone allowed in the phone's settings, a beat the
  phone cuts) says `onTourDone`, or the light stands over nothing.
- **A lit part a screen reader presses:** `tourTarget(target, press)`, when the layer cannot do it itself (Yes, Settings).
- **The ✕ steps beside a lit part that has its corner** (`TourGeometry.closeKey`), and the hand never covers a word: `TAP_LOW`
  touches a part from below. A new stop is looked at upright, on its side, on 360 x 640 dp and in French at twice the text.
- **Back:** the frame's own handlers are off under a tour (`TourStage`), as writing opens under a standing one and would take it.
- **The end bubble takes no tap for 600 ms:** a quick second tap on ✕ sent it away unread. For the same habit a tour that is over
  takes every touch 400 ms longer (`OVER_MS`): the second tap opened another tune, the browser or the ring's animal.
- The robot beside the lit part, words in dp, no dots, no arrow, no tab opened, the end as dark as the rest: the user's picks.
- Log (`FA.Tour`): `tour.start` (tab, how: first or robot), `tour.stop` (name), `tour.end` (how: done, x, back, file, away).
- A reinstall over the app is an update, so no tour starts: uninstall first to see the first one.
- **The part is cleared by `AppTour.done`, only when its stop is really done** (2026-12-23): the tune also stops when the app is put
  away or the tour is left, and then the part is the next Play's, or the child's own come back.
- **No tour of Tunes before the books are read** (`FluteViewModel.beginTour` says false): it would be played on the child's own tune.
- **A line's words are never broken** (`shrinkToWholeWords`): in the narrow column beside a part, sideways, the words shrink instead.
- **The lines name what is on the screen or the moment the child needs it** (the user, 2026-12-23: the first ones were "very
  generic"): not every one opens with "Dodirneš i" or ends in "!". Made playful the same day at the user's
  ask: the robot has a voice of its own (its ears, the notes that nap), and each language its own sounds and counting rhyme, never
  a translated joke. A line that waits still names the gesture. `tour_pick_one` stands in one short row or a narrow column: near
  20 letters, short words, no hyphen (a line breaks at it).
