The digital flute's tone. What must not be broken is in `../../ui/flute/CLAUDE.md`; how the sound works, with the reasons behind it, is in `../../ui/flute/DESIGN.md` (the second paragraph, from "Sound:"). Read it before changing anything here.

The voice is a real flute since 2026-11-28 (`FluteSamples`, `assets/flute`, built by `tools/FluteSamples.java`
from the University of Iowa recordings, credited in `NOTICE`). Rebuild the files only with that tool, never by hand:
`notes.txt` holds the pitch each note was played at, and every note is played at the rate that puts it on its exact
pitch, so a file and its line must come from the same run. `assertEveryNoteInTune` (the tests) holds that the tuner
reads every note in tune; run it after any change here.
