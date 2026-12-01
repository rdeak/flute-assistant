The digital flute's tone. What must not be broken is in `../../ui/flute/CLAUDE.md`; how the sound works, with the reasons behind it, is in `../../ui/flute/DESIGN.md` (the second paragraph, from "Sound:"). Read it before changing anything here.

The voice is the flute a child picked by ear (2026-11-30): FluidSynth's playing of the flute of the soundfont
MuseScore General (MIT), with FluidSynth's room, in files (`FluteSamples`, `assets/flute`). The app has no FluidSynth.
What must hold:

- The licence: `assets/flute/LICENSE.txt` (the MIT notice and the soundfont's acknowledgements, shipped in the app
  beside the files), the same text in `NOTICE`, and the makers' names in the app's credits (`credits_flute_sound`).
  Keep all three; the tool writes the first.
- Rebuild the files only with `tools/FluteSamples.java` (FluidSynth 2.6.3 from Homebrew and the pinned soundfont, which
  is not in the repository: 40 MB, its SHA-256 is in the tool), never by hand: a file, its line of `notes.txt` and the
  figures in `src/test/resources/flute-golden` must come from the same run, and the tool removes a file it did not
  write. `java tools/FluteSamples.java <MuseScore_General.sf3> app/src/main/assets/flute app/src/test/resources/flute-golden`.
- A note plays from the file that names it in `notes.txt`, never from the nearest: the soundfont has nine recordings,
  and the nearest file may be of another.
- After any change here run `SustainedToneSynthTest` (`assertEveryNoteInTune`: the tuner reads every note in tune)
  and `FluidSynthGoldenTest` (the app's playing of every note against figures from FluidSynth's own): the voice was
  chosen by ear, and these hold a change to what she chose. A change they cannot judge (how it sounds) goes to the
  child's ear on one pair of files (`VoiceToFileTest` writes the app's side), not to a measure.
- A note's own end rings its room (`noteOff`, a note of a set length); only `hush()` and `close()` silence at once.
  Nothing cuts a sound where it stands.
- `SustainedToneSynth.render` allocates nothing and runs on one thread; `ToneStream` owns that thread.
