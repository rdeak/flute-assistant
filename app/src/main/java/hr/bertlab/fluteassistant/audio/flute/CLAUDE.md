The digital flute's tone. What must not be broken is in `../../ui/flute/CLAUDE.md`; how the sound works, with the reasons behind it, is in `../../ui/flute/DESIGN.md` (the second paragraph, from "Sound:"). Read it before changing anything here.

The voice is the flute a child picked by ear (2026-11-30): FluidSynth's playing of the flute of the soundfont
MuseScore General (MIT), with FluidSynth's room, in files (`FluteSamples`, `assets/flute`). The app has no FluidSynth.
What must hold:

- The licence: `assets/flute/LICENSE.txt` (the MIT notice and the soundfont's acknowledgements, shipped in the app
  beside the files), the same text in `NOTICE`, and the makers' names in the app's credits (`credits_flute_sound`,
  which since 2026-12-08 names the piano's sound too). Keep all three; the tool writes the first.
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
- **A loudness mark's level** (since 2026-12-09, `domain/perform/Levels`) is a share of the part's volume: `ToneCommand.of`
  multiplies the amplitude by the ask's level, 1 in a tune with no mark, so an unmarked tune's amplitudes are as before. A
  glide at another level moves the held note's level over `GLIDE_MS` (`Line.levelTo`), a crescendo under a slur; a glide at
  the level it has changes nothing, bit for bit. A swell (Play's one-note hairpin, since 2026-12-10: `ToneCommand.On`'s and
  `Glide`'s `swellTo`, `swellMs`) moves the level evenly over the note's time, after a glide's own move; any other level
  ends it, a glide at the level it heads to (a waiting glide's re-issue) does not; a swell is counted back from its target,
  so a long one never drifts and snaps, and one shorter than a glide's move still takes a move's time (`MarkedVoiceToFileTest`,
  which plays the long-note exercise through Play's commands and writes `marked-swell-*.wav`; `ToneRenderLoopTest`, that the
  loop passes it on). With none, every sample is as before (`SustainedToneSynthTest`, `ToneRenderLoopTest`'s bit-for-bit tests). ff is today's level, so the loudest marked note is no louder than an
  unmarked one: `MarkedVoiceToFileTest` holds ff glides from c¹ and a crescendo into ff, solo and in a duet, 40 dB clean
  under the limiter (`CLEAN_DB`, as `PianoToFileTest`), and writes `marked-*.wav` for the ear.

## The piano (since 2026-12-08)

The piano heard with the flute in Play (spec `docs/superpowers/specs/2026-12-08-flute-piano-design.md`, "Hearing it";
`../../ui/flute/DESIGN.md`, "The piano in Play"): the Grand Piano of the same soundfont as FluidSynth plays it, in files
(`PianoSamples`, `assets/piano`), played by `PianoSynth` in the flute's own stream. What must hold:

- The licence is in the flute's three places: `assets/piano/LICENSE.txt`, `NOTICE`, and `credits_flute_sound`, which
  names both sounds. Rebuild the files only with `tools/PianoSamples.java` (the soundfont `tools/FluteSamples.java` names):
  `java tools/PianoSamples.java <MuseScore_General.sf3> app/src/main/assets/piano`. A key plays from the file whose line in
  `notes.txt` names it. All the files stay at most 5 MB (`the files are at most 5 MB` in `PianoSynthTest`; 4.75 MB now).
- Its loudness is two constants, and each changes only by ear on the phone's own speaker. `DUET_VOLUME`
  (`audio/ToneVolume.kt`, half of `TONE_VOLUME`) is the flute's volume in a tune with a piano, and the piano is
  `PIANO_LEVEL` of it: 0.5 since 2026-12-09 (the user, between 0.5 and 0.7 on the phone, asked for a recommendation, and
  this was it). Keep the flute with both hands clean: `PianoToFileTest` holds what the limiter changes 40 dB under the
  sound (`CLEAN_DB`); at the flute's own volume it was 15 to 25 dB, a crackle on the strikes.
- In a block where the piano is silent the stream's output is the flute's, bit for bit (`ToneRenderLoop`): a tune
  without a piano sounds as before. Where the piano sounds, the sum goes through `SoftLimiter`.
- A moment of Play is one command (`ToneCommand.Together`, from `FluteTonePlayer.play`), so its notes start in one
  block. `hush()` silences the piano with the flute (Listen to me's start: the microphone must not hear it), and
  `pianoOff()` lets every key go (Stop, the piano's nap).
- The files are read once, by `preparePiano()`, on a thread of their own, never on the render thread; until they are
  read the piano is silent and the flute plays on. A read that fails is logged once
  (`tone.error reason=piano_load_failed`) and not tried again (a missing asset stays missing).
- Nothing cuts a piano key where it stands: a key let go dies away in `RELEASE_MS` (250 ms, no pedal), and a key past
  `VOICES` (24) fades another out over the hush's time in a spare slot (a key let go first, then the oldest).
  `PianoSynth.addTo` allocates nothing.
