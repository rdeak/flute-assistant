# Pinned sessions

A "Your turn" session recorded by a debug build (`tools/pull-sessions.sh` brings them from the
phone; the design is `docs/superpowers/specs/2026-11-05-flute-listen-session-recorder-design.md`)
can be pinned here as a regression test: copy its folder in, keeping `audio.wav` and
`session.log` (`frames.csv` may stay), and add one line to `session.log` saying what the run
should earn, for example

    pin marks=0:FIRST_TRY,1:FIRST_TRY,2:LATE

Nothing replays this folder today. The pins of the run that waited for each note, and
`RecordedSessionsTest`, which replayed them, were removed with that run in Task 12 (2026-11-27).
Pins of runs on the beat (`run=beat` on the `session.start` line) come with the child's runs on the
phone (the plan's Task 11, Step 4), with the test that replays them through `BeatReplay`; until
then `BeatSession` reads a pin line and `SessionReplayTest` prints it (the `sessions` skill).

Privacy: the audio is a child's playing and this repository is public, so the folder's
`.gitignore` keeps every session out of git. A pinned session lives on the laptop that pulled
it. Only a synthetic session (one the tests themselves generate) may be force-added.
