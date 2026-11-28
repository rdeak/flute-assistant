The rules of the note reading game. What must not be broken is in `../../ui/notes/CLAUDE.md`; how it works, with the reasons behind it, is in `../../ui/notes/DESIGN.md`. Read the part that covers what you change before changing it.

Since 2026-11-28 the tab's third game, Hold, has its rules here too: `HoldGame` (one frame in, `HoldState` out, its time the
frames' own, owning nothing but the tracker it is given and a `HearingTracker`), `HoldRules` (every number, a `RuleTable`
like the tracker's), `HoldRecorder` and `BalloonEnd`; `DESIGN.md`, "Hold". It shares `domain/listen`'s `NoteOnsetTracker`
and `Fade` with Listen to me, and `TuneCheck.HIGH_CENTS`; it never imports a `ui` package.
