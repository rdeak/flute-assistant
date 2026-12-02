The digital flute's tone. What must not be broken is in `../../ui/flute/CLAUDE.md`; how the sound works, with the reasons behind it, is in `../../ui/flute/DESIGN.md` (the second paragraph, from "Sound:"). Read it before changing anything here.

The voice is the flute a child picked by ear (2026-11-30): FluidSynth's playing of the flute of the soundfont
MuseScore General (MIT), with FluidSynth's room, in files (`FluteSamples`, `assets/flute`). The app has no FluidSynth.
What must hold:

- The licence: `assets/flute/LICENSE.txt` (the MIT notice and the soundfont's acknowledgements, shipped in the app
  beside the files), the same text in `NOTICE`, and the makers' names in the app's credits (`credits_flute_sound`).
  Keep all three; the tool writes the first.
- Rebuild the files only with `tools/FluteSamples.java` (FluidSynth 2.6.3 from Homebrew and the pinned soundfont, which
  is not in the repository: 40 MB, its SHA-256 is in the tool), never by hand: a file, its steady note, its line of
  `notes.txt` and the figures in `src/test/resources/flute-golden` must come from the same run, and the tool removes a
  file it did not write. `java tools/FluteSamples.java <MuseScore_General.sf3> app/src/main/assets/flute app/src/test/resources/flute-golden`.
- A note plays from the file that names it in `notes.txt`, never from the nearest: the soundfont has nine recordings,
  and the nearest file may be of another.
- After any change here run `SustainedToneSynthTest` (`assertEveryNoteInTune`: the tuner reads every note in tune)
  and `FluidSynthGoldenTest` (the app's playing of every note against figures from FluidSynth's own): the voice was
  chosen by ear, and these hold a change to what she chose. A change they cannot judge (how it sounds) goes to the
  child's ear on one pair of files (`VoiceToFileTest` writes the app's side), not to a measure.
- The flute's own held note wavers, as its flutist played it (3 to 11 dB and some 20 cents, four times a second, each
  overtone in its own time), and that stays on the keys and in Play: the child chose it so. A note that is listened to
  for its pitch (the tuner's and the notes game's, `ReferenceTonePlayer`) is the file's steady note instead
  (`<midi>-steady.wav`, `ToneCommand.On(steady = true)`: the flute's start, then every overtone at its exact pitch,
  which never moves, its level coming and going as in the flute's own note but gently, the whole note by 1 dB, with
  the breath levelled). The user heard the waver at the tuner on 2026-12-01 ("it does not produce steady c1"). Both
  ends were tried by ear and are closed: the flute's own note wavers, and a note with every overtone held at its
  average is "a boat siren" on the phone (a low note's overtones, all at once, are as rich as a horn's). Do not
  freeze it and do not let it waver: `a steady note holds its pitch and moves gently` holds both. Never play the
  flute's own held note there, and never level the keys' note: `AudioTrackReferenceTonePlayerTest` holds the first (it
  listens to what the tuner's player plays), `FluidSynthGoldenTest` the second. Levelling a note's loudness and pitch
  alone is not enough (the overtones still move by 7 to 13 dB: measured). A change to how it sounds goes to the ear
  on the phone's own speaker, not the laptop's: the phone carries little of c1's lowest tone, so there a low note's
  colour is its overtones (the frozen note passed on the laptop).
  The keys' stream never reads the steady notes (`ToneStream(steadyNotes)`, `FluteSamples.loadAll(steady)`): a steady
  note that cannot be read is the tuner's trouble and must not silence the keys.
- A note's own end rings its room (`noteOff`, a note of a set length); only `hush()` and `close()` silence at once.
  Nothing cuts a sound where it stands.
- `SustainedToneSynth.render` allocates nothing and runs on one thread; `ToneStream` owns that thread.
