# MusicXML

A score as MusicXML 4.0 text and back (spec `2026-11-26-musicxml-score-model-design.md`, "The file"): `MusicXmlWriter`,
`MusicXmlReader` (Android's own pull parser; on the JVM tests kxml2, the same parser), `MusicXmlNames` for the words of
both. A book on the phone is one of these files (`../books/CLAUDE.md`). Since stage 2 (spec
`2026-11-26-musicxml-tunes-in-design.md`) a file from elsewhere comes in too: `MusicXmlFile` reads it, `FileOpener`
takes it from Android, and both readers walk the file with one `MusicXmlParser`. Since 2026-12-08 a score's piano too
(spec `2026-12-08-flute-piano-design.md`, "From a file" and "In a book"): `MusicXmlParts` says which part is which,
`PianoParser` reads a piano, and a book writes its piano as a second part.

What must not be broken:

- **The writer's bytes are the same everywhere**: written by hand, two-space indents, `\n`, a last newline, no date, no
  DOCTYPE (a reader may try to fetch it). The same score gives the same file on the JVM and on a phone
  (`MusicXmlOnDeviceTest`; `MusicXmlTest` pins a golden file), so a book's file changes only when the tune does. A key
  signature is `<key><fifths>`, a pickup the first measure, numbered 0 and `implicit="yes"`; a score with neither is
  written byte for byte as before.
- Every file the writer makes is valid against the MusicXML 4.0 schema: `MusicXmlTest` checks it with the schema
  files in `app/src/test/resources/musicxml/schema/` (test resources only, never in the app; their license: the
  `README.md` there).
- Every score the writer makes reads back as it was (`MusicXmlTest`, random scores, keys and pickups). The books'
  reader is lenient: it skips what the app has no use for (a chord's lower notes, grace notes, values it has no
  `NoteValue` for), never fetches anything, and sends what it read through `Engraver.regular`, so a book is always a
  score the app could have written; text that is not XML or holds no part, and whatever else the parser trips on, is a
  `MusicXmlException`. A number that is not finite (`NaN`) is read as none, and a speed is brought onto the knob's ring
  (40 to 200).
- **A score's piano is a second part, `P2`** (since 2026-12-08), written only when the piano is not empty: "Piano", the
  tune's key and time, two staves with a G and an F clef, bars numbered as the flute's, a note over a bar line as tied
  pieces, voice 1 and staff 1 for the upper hand, voice 5 and staff 2 for the lower, no `<type>`. A score with no piano
  is written byte for byte as before (`a book with no piano is the bytes of before`); every piano reads back as it was
  (`PianoBookTest`, 500 random pianos), and the file is valid against the schema. The books' reader reads a book's second
  part as its piano (`MusicXmlReader`), and a piano it cannot read costs the book only its piano.
- **Marks and loud and soft** (since 2026-12-09, spec `2026-12-09-flute-marks-and-dynamics-design.md`, "The file"): the
  writer puts a note's `<articulations>` (`staccato`, `accent`, `tenuto`, then the breath mark) and an upright `<fermata>`
  in its `<notations>`; a loudness and a hairpin's start are one `<direction placement="below">` before the note
  (`<dynamics><mf/></dynamics>`, `<wedge type="crescendo|diminuendo"/>`), and a hairpin's `<wedge type="stop"/>` is a
  direction of its own before the note it ends at, or after the last note of the last measure. A score with none is
  written byte for byte as before (the golden file), and every marked score reads back as written through both readers
  (`MusicXmlMarksTest`). Both readers keep them leniently: staccatissimo is staccato, strong-accent accent,
  detached-legato staccato and tenuto; every fermata shape a fermata (a rest keeps only its fermata); ppp and softer pp,
  fff and louder ff; sf, sfz, sffz, fz, rf, rfz (and sfp, sfpp, sfzp, by their first part as fp is f) an accent on their
  note, nothing on a rest; a `dynamics` in a note's own `notations` (Finale writes sf and fp there) is read as a
  direction's, on that note (the final review of 2026-12-09); n, pf and `other-dynamics` nothing; the words "cresc.", "crescendo", "decresc.",
  "decrescendo" and "dim." in any case a hairpin (no other word is kept, and no word is shown or logged); a wedge's stop is
  not kept (a hairpin runs to the next mark). A direction stands at the line note that begins at its time (the cursor at
  its start plus its own `offset`; a `sound`'s `offset` inside it is when it plays and is read past, the same review), else at the next that begins after it, else on the measure's last line note; one for
  another staff (`<staff>` not 1) is read past, and so is any in another part (the piano's). The silences the parser
  writes again (`placed`) keep their marks. **A mark never refuses a file** (`marks never refuse a file`: random files with
  and without marks are taken or refused alike).
- `<duration>` is the only place a `Duration`'s divisions are written; `<divisions>` is always 4 in the flute's part
  (the piano's `P2` counts in its own ticks, `PianoTime.PER_QUARTER`, 48).

## A file from elsewhere (since stage 2)

- **`MusicXmlFile.read` never throws** and never fetches: it gives a `FileReading` (`Unreadable`, or `Read` with the
  score and its `Gap`s), and `OpenedFile.check` (`domain/flute`) decides: a tune (`Engraver.adopt`, the speed on the
  knob's ring) or a refusal, in this order: not a tune (no note, and no gap to say why), not written yet (a value, a beat, a key or a jump the app
  cannot write, a double sharp or flat, a note written under c¹ such as B♯3, a key past seven signs, a bar that is not
  full but the first and the last; since 2026-12-02 a note keeps its own single-sign spelling, D♯ or A♭), off the flute,
  too long (over 200 steps once its repeats are written out). The spec's table is `MusicXmlFileTest`'s, fixture by
  fixture (`app/src/test/resources/musicxml/files`).
- **Its limits hold before anything is built**: 4 MB of file, 2,000 notes, 1,001 measures (reading stops past them,
  `Gap.LONG`), the same 2,000 notes for the tune once its repeats are written out (the bars past them are not kept,
  `Gap.LONG`; the review of 2026-11-28: a bar of 1,999 notes played a thousand times was two million notes for the
  check to build), 64 levels of nesting, a length of at most sixteen whole notes (a longer or negative duration, or one a
  sum would wrap, is a gap: a 400-byte file once asked for 112 million rests), ending numbers 1 to 99; an `.mxl` (a zip) at
  most 64 entries, 64 KB for its container file, 4 MB for its score and 16 MB inflated from all entries, counted as
  it inflates. A DOCTYPE is read past and
  its DTD never fetched; a file that declares an entity, or uses one but XML's own five and character references, is
  unreadable (Android's parser would read it as nothing). `score-timewise` is not a tune.
- **What is read**: the flute's part (the first part; beside a piano, the first other part: "A piano in the file"
  below), its first staff and the first voice met there (a note with no `voice` is voice 1), a
  chord's highest note, a cue's time but not its note, a whole-bar rest (as long as its bar, or as its own duration in
  a shorter one; a rest that takes its bar is one with no `measure="yes"` too when it has no type or is typed a whole
  rest, since 2026-12-22: read as four quarters in a bar of three it made the file one the app cannot write) and a
  `forward` as the app writes rests, split from where the measure stands in its bar: the parser
  writes them as if the measure began its bar and notes them down (`MadeSilence`), and `MusicXmlFile`, which alone
  knows the laid-out tune, writes them again in a pickup (it stands at its bar's end) and in a measure joined to the one
  before it (`MusicXmlParser.placed`, the review of 2026-11-27: a pickup's three eighths of rest were one dotted
  quarter). Such a silence stands where the notes kept before it end, never where the file's own time put it (the
  review of 2026-11-28): after a note left out (a triplet) or one written shorter than the time it takes, the file's
  time was at or past the bar's end, and `Engraver.rests`, which now refuses a silence that would end past its bar,
  never came back from it (`MusicXmlFileTest` reads 5,000 random files for it: none may come out unreadable). A rest
  the file itself wrote keeps its value. Empty bars at the start and the end are not kept, however often a repeat or a
  D.C. comes back to one (the review of 2026-11-30: a first measure of only its attributes, played again in the middle
  of the tune, made it one the app cannot write; the walk still reads their signs). Repeats, endings and D.C. al Fine are written out
  (`domain/score/Repeats`); D.S., segno and coda are not written yet. A file numbers its slurs and the line holds one
  at a time: the parser counts the open ones, so one inside another or over another is the one slur from the first
  start to the last stop, and a rest or a breath ends them all, as the app writes slurs (the same review: the inner
  slur's stop ended the outer one). An opened file's slurs are counted in the order its bars are played (since
  2026-12-22, `Slurs.asPlayed`; the parser's count is the file's order, a book's): where a repeat, an ending or a D.C.
  sends the player to a bar that does not follow in the file, an open slur goes on only when the bars played from there
  stop it, and else ends with the bar (the review of that day: a slur into a first ending was open again the second
  time and ran on to the next rest, breath or slur's end, drawn, played and saved; `MusicXmlFileTest`, "Slurs over a
  repeat"). The speed is the `metronome` mark in whatever note it counts, told in clicks (a
  dotted quarter at 60 in 6/8 is 180); a mark in a note the app does not write, or with no number, leaves it to
  `sound tempo` (the same review: such a mark was left out and the tune opened at 120). Nothing from a file is ever shown as words or
  logged: no title, no name, no lyric.
- **A piano in the file** (since 2026-12-08; `MusicXmlParts.roles`, `PianoParser`). The piano is the first part with two
  staves or more; with none, the first part that calls itself a keyboard, with the next such part (side by side or not)
  as its lower hand. A part calls itself a keyboard by an `instrument-sound` of `keyboard.` or "piano" or "klavir" in its
  part or instrument name; only when no part does, by a MIDI program 1 to 8, and never a part named or sounding as a flute
  ("flute", "flauta", "flauto", "flöte", "flûte", "piccolo"; `wind.flutes`): programs are what a careless export gets
  wrong (the final review of 2026-12-09: a flute left at program 1 beside a one-staff piano was read as its left hand;
  `a flute given a piano's program beside a one-staff piano stays the flute`). Two staves win over a keyboard's name or
  program wherever the part stands, so a flute stays the flute in a file whose program gave every part MIDI program 1
  (`a flute marked as a piano is still the flute`). The flute is the first other part, judged exactly as
  before; in a file that is only a piano, the right hand's tune (the line's rules above) is the flute's and every other
  note is the piano's. Of the piano everything that sounds is read: both staves, every voice, chords, ties as one note,
  triplets and any other division, in ticks rounded from each bar's start; grace and cue notes are left out. Its bars are
  played where the flute's are, through the same repeats, each within the flute's bar (a note that begins past its end is
  left out, one that sounds past it is cut there). A bar where the flute has nothing and the piano plays is a rest in the
  flute's line, and a bar at either end is left out only when both parts are empty there. Limits: 4,000 piano notes and
  1,200 quarters of the tune (`PianoParser.MAX_NOTES`, `PianoPart.MAX_QUARTERS`; 1,200 so Play's rest after the flute stays
  one item Compose can lay out, `PianoTailWidthTest`); past them no note that begins is read, while one begun before keeps
  its ties, and nothing, a silence neither, ends past `PianoPart.LATEST_END`, 64 quarters on (since 2026-12-10: a tie was
  cut at the first bar line past the limit, and bars running on with the flute made the piano end far past it). The
  piano's keys begin nothing past the limit, so a book's piano reads back as written (`PianoBookTest`). Key, time and
  pickup are the flute's part's; the speed is the flute's part's, else the first part's (MuseScore writes the tempo mark
  over the top staff only, and a piano is often there; a file with no piano is unchanged, its flute being the first
  part). **The piano never makes a file refused**: whatever its reading trips on, the flute's tune is read as with no
  piano (`a piano that cannot be read leaves the flute's tune`), and a piano that plays nothing is none. Part names are
  only searched, never kept or logged.
- **The way in** (`FileOpener`, `MainActivity`, `ViewIntent`, the manifest): a file picked with the flute's Load drawer's 📂 A
  file on the phone (Android's own picker, every type; the credits' 📂 Open a tune file until 2026-12-11), or a "view" of a MusicXML file (both of its types, the `content` and
  `file` schemes), or of `application/octet-stream`, `application/xml`, `text/xml`, `application/zip` or
  `application/x-zip-compressed` only when the address ends in `.musicxml` or `.mxl` (`pathPattern` for one to four
  dots in a name, `pathSuffix` from Android 12; `OpenWithTest`). The file is read at once, off the main thread, while
  the app may still read the address, and nothing is copied to storage; what it is goes to the `TuneInbox`, and the flute
  takes it from there as it comes, once the books are read, into the open slot (since 2026-12-10; it waited there for the
  shelf before). A picked file's label is its provider's to give: it is asked with the read (`FileOpener.openPicked`), never
  by the picker's callback, where a slow provider held the screen (the review of 2026-11-30). `MainActivity` is `singleTask`: a second file goes to the running app (`onNewIntent`), and only the file
  opened last is offered, whichever read ends last. A file is read once: never again for an activity brought back
  with its state, nor for a task picked from Recents (`FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY`: after a reboot, an
  update, or Back on Android 7 to 11), `ViewIntentTest`. Put away (`onStop`), the app forgets: a read in flight offers
  nothing and a tune not yet taken (the books still being read) goes (`FileOpener.forget`). Logged: `flute.file_open type=… bytes=…` (the type one of
  the seven the app is offered for, `none` or `other`: a sender's text is never logged) and `flute.file_refused
  reason=… gaps=… key=… doubles=… below=… uneven=… steps=…` (since 2026-12-02, `RefusalCause`: why, never what; `none`
  for none), never the name or the address.
- **Which senders work** (checked on the emulator, Android 17 image, 2026-11-26, and on the user's Galaxy A55, 2026-11-28).
  Android itself has no type for `.musicxml` or `.mxl`: MediaStore stores both as `application/octet-stream`.
  - Samsung My Files (the user's phone): not offered. Before, it offered a Play Store search for "musicxml". A probe build
    with a catch-all filter, deleted after, showed why: My Files hands over `content://media/…` (no name) with an
    empty type (`typ=`, logged `type=other`). Only a `*/*` filter catches that, and it would put the app in every Open
    with list for every file (photos too), so it is not in the manifest. The flute's Load drawer's 📂 is the way in there (the credits' until 2026-12-11).
  - the flute's Load drawer's 📂 (since 2026-12-11; the credits' 📂 Open a tune file until then, the same picker): Android's picker → Downloads → the file: read (the provider labels a
    `.musicxml` `application/octet-stream`, which is why the picker offers every type);
  - Chrome, a tune downloaded from the site served as `application/vnd.recordare.musicxml+xml` (GitHub Pages types by
    extension from mime-db, as `.musicxml` is there): "Open" on the download goes straight to the app, no chooser;
    served with no type (Astro's local preview), Chrome renames it `….xml` and shows it in its own viewer: so after
    the site's publish, `curl -I` a tune and write its type here; if it is not MusicXML's, serve `.mxl` (spec,
    section 7);
  - the Files app (Downloads): not offered: it hands over `application/octet-stream` and an address with no name
    (`content://…downloads.documents/document/…`), which the filters cannot tell from any other file; the flute's
    Load drawer's 📂 is the way there (the credits' button until 2026-12-11);
  - a `file://` view with the MusicXML type (adb): read; mail, Drive and messengers: not checked (no account on the
    emulator).
- **The website's library must open here**: `LibraryTunesTest` (with `LibraryGate`, test code) reads
  `site/src/data/tunes.ts` and checks that every tune with a source line opens as a tune; the site's workflow runs it
  beside its build (job `tunes`) and deploys only when both pass, and `release.yml` with the app's unit tests. A change here that refuses a library
  tune fails it, and the app's release with it.
