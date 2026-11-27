The rules of the digital flute. What must not be broken is in `../../ui/flute/CLAUDE.md`; how it works, with the reasons behind it, is in `../../ui/flute/DESIGN.md`, and the songbook (`Songbook.kt`, the books and their storage) in `../../ui/flute/SONGBOOK.md`. Read the part that covers what you change before changing it. The tune itself, its bars, Play's timing and the keys' rule
are in `../score`, `../engrave`, `../perform` and `../edit` since 2026-11-26, each with a CLAUDE.md of its own; the
books' files in `../../data/books`.

"Your turn" is `BeatRun` since 2026-11-27, the run on the beat, fed the microphone's frames and the tick's clicks, its
time the frames' and its numbers one `BeatRun.Rules` (`../../ui/flute/CLAUDE.md`; `DESIGN.md`, "Your turn on the beat";
the tune on the beat is `../perform/Timetable`). `ListenRun`, the run that waited for each note, was never started after
that day and was removed in Task 12 (2026-11-27); `TuneCheck` keeps of it only `isNote`, the pitch band.
