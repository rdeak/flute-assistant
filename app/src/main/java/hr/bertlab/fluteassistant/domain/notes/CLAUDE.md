The rules of the note reading game. What must not be broken is in `../../ui/notes/CLAUDE.md`; how it works, with the reasons behind it, is in `../../ui/notes/DESIGN.md`. Read the part that covers what you change before changing it.

Since 2026-11-28 the tab's third game, Hold, has its rules here too: `HoldGame` (one frame in, `HoldState` out, its time the
frames' own, owning nothing but the tracker it is given and a `HearingTracker`), `HoldRules` (every number, a `RuleTable`
like the tracker's), `HoldRecorder` (a `RoundRecorder`, the one interface a listening round's recorder has since 2026-12-19,
as `ScaleRecorder` is; a new listening game names its four types) and `BalloonEnd`; `DESIGN.md`, "Hold". It shares `domain/listen`'s `NoteOnsetTracker`
and `Fade` with Listen to me, and `TuneCheck.HIGH_CENTS`; it never imports a `ui` package. The view model tells it when the
microphone closes (`HoldGame.stopped`, since 2026-12-22): a growing balloon waits again and is no retry, and a replay of a kept
round tells it the same at each opening (`HoldReplay`).

Since 2026-12-03 the scales game's rules live here too (spec `docs/superpowers/specs/2026-12-03-notes-scales-game-design.md`,
"How a round plays"): `ScaleGame` (one frame in, `ScaleState` out, its time the frames' own, waiting for each note of
`ScaleNotes.of`), `ScaleRules` (`highCents`, the stray window `strayMs` and `lowestSlip`, a `RuleTable` like Hold's), `ScaleState` with
`ScaleMark`, `ScaleLine` and `PlayedNote`, and `ScaleRecorder`. It shares `NoteOnsetTracker` and `TuneCheck.HIGH_CENTS`
with Hold and Listen to me, but its tracker runs under `ScaleGame.TRACKER_RULES` (a three-frame median: with the shared
five a slurred scale 40 cents flat stalled and one 40 sharp lost notes, `ScalePathTest`); do not change the shared default
for it. Its order of checks is pinned by `ScaleGameTest`, and it holds: the wanted note (blown high
too) before the note before; the note after the wanted one holding the window means the wanted one went unheard, which comes
before warming up (nothing before the tonic is a miss, but for the tonic's letter in another octave held past the window: a scale
an octave off is another scale); the start of a sound that is no note of hers ends a stray waiting on its window, so the window never
runs out on that sound's frames (the final review of 2026-12-03), but not the wrong note held on, so an octave flicker inside a held
wrong note is one miss (silence still ends it); onsets outside `FluteRange.midiRange` are no note, nor are onsets
more than `lowestSlip` (a whole tone) under the round's lowest note (breath, humming or a voice at C4 to D4 in the recorded
runs; a scale whose lowest note is C4 to E4 stays open to a voice at C4 or D4, as an onset up to a whole tone under the lowest note is
kept); the stray
window runs out only on a frame the tracker shows (`FrameDecision.SHOWN`), never while the next note locks or on a frame
that heard nothing (a window that ran out on any frame judged a stray of four or five hops slurred on to the right note a
miss; a stray of six hops or more, about 256 ms, is a wrong note that held, a real miss). Hold and the scales game share one
right-note rule, `isOwnNote` (`OwnNote.kt`).

`strayMs` stays 120 and the tracker's smoothing 3, by the ruling of 2026-12-03 after the sweep over the recorded runs (its numbers
are in `ScaleRules`' KDoc, and `StrayWindowSweepTest` runs it again: the `sessions` skill, "A scale round"). The sweep's own rule gives
60, which judges the stray of four or five hops the window exists to forgive a wrong note, and five of `ScaleGameTest`'s tests pin that
purpose: move either number only from a new sweep over rounds of a child who was waited for, which the recordings of the beat runs and
of Hold do not hold. A note the phone did not hear is `PlayedNote(wanted, heard = null, SECOND)` (`SHOWN` if it was shown): the screen
draws its dot faint, as a shown note's. After the last note frames change nothing: `sounding` and the tracker's result stay where the
last frame left them, so the wake lock (`ScaleUiState.isBusy`) and the recorder check `roundOver`.

What she picked and how well she knows it (the same spec, "Pick"; since 2026-12-04 spec
`docs/superpowers/specs/2026-12-04-scales-lighter-pick-design.md`, "What can be chosen" and "How far"): `ScaleKey` (the seventeen keys,
each tonic at its lowest on the flute, C major over one octave from C5); `ScaleItem.kt`, the forty-two things she can choose, each a
sticker of its own on its kind's page (`ScaleKind`: a key's scale `KeyScale` and its arpeggio `KeyArpeggio`, seventeen each, four
`ChromaticScale`s from G, D, C♯ and F, four `SeventhChord`s, dominant in G, A and B♭ and diminished from E♭; `ScaleItems` lists them in
Pick's order); `ScaleChoice` (the chosen things, the minor's forms, each thing's range; its turns, the next one drawn, `further` for the
name button and `again`, the same thing in the same form at its new range) and `ScaleProgress` (a round with every note heard and none
shown fills a fifth of its thing's sticker, one with a shown note takes one back, never below empty, one with a note the phone did not
hear but none shown leaves it as it was (the user's ruling of 2026-12-03), a full sticker stays full; never reset; a key's scale and
its arpeggio fill apart), kept by `SettingsStore` under `scale_keys`, `scale_arpeggios`, `scale_chromatic`, `scale_sevenths`,
`scale_forms`, `scale_ranges`, `scale_progress`, `scale_arpeggio_progress`, `scale_chromatic_progress` and `scale_seventh_progress`.
What must not be broken: a thing is stored by name within its kind (a key's scale and arpeggio by the `ScaleKey`'s name, the others by
their own) and `scale_ranges` stores `ScaleKind`'s names, so no entry of `ScaleKey`, `ChromaticScale`, `SeventhChord` or `ScaleKind` is
renamed or moved (append only; `ScaleChoiceTest` pins the keys' names, `ScaleItemTest` the others'); `turns()` goes by Pick's order
(`ScaleItems.ALL`, a minor scale's forms in `ScaleChoice.FORMS`' order), never by iterating a set (SharedPreferences returns sets
in no order, and a round drawn from a seed must replay); a minor key has one arpeggio, the natural minor's, whatever the forms; a
seventh goes one octave or two, never a twelfth; a choice keeps at least one thing over the four kinds together (a kind may have none)
and one form; and `decode` looks names up in the lists, never `valueOf`, so another build's names are dropped, a kind never stored is
its default (the G major scale for the scales, nothing for the others), one stored empty stays empty, and a range a thing cannot take
reads as its first (`rangeOf`). `scale_play` and `scale_span` (2026-12-03) are read and written by nothing since 2026-12-04 and never
used again. A chromatic scale and a seventh are written in `Mode.MAJOR`, which they do not read, as the website's files are.
