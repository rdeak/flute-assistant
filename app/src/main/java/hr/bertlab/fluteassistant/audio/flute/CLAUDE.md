The digital flute's tone. What must not be broken is in `../../ui/flute/CLAUDE.md`; how the sound works, with the reasons behind it, is in `../../ui/flute/DESIGN.md` (the second paragraph, from "Sound:"). Read it before changing anything here.

The voice is a real flute (`FluteSamples`, `assets/flute`), since 2026-11-30 Ixox Flute by Xavier Hosxe, CC BY 4.0:
its credit in `NOTICE` and in the app's credits (`credits_flute_sound`) is the licence's condition, keep both. It was
recorded every third semitone; a note between two recordings plays from the nearest. Rebuild the files only with
`tools/FluteSamples.java`, never by hand: `notes.txt` holds the pitch each recording was played at, and every note is
played at the rate that puts it on its exact pitch, so a file and its line must come from the same run; the tool also
removes a recording it did not write. `assertEveryNoteInTune` (the tests) holds that the tuner reads every note in
tune; run it after any change here. Why this flute and not the Iowa one, and what the tool looks for: `DESIGN.md`.
