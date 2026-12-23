# The tour's order

`Tour` is the order of the stops and nothing more: no word, no size, no Android. What each stop lights and says is
`../../ui/tour`; what it waits for is each tab's own file (`ui/flute/FluteTour.kt` first). Spec:
`docs/superpowers/specs/2026-12-22-onboarding-tour-design.md`. A first tour always ends at `HELP`, by ✕ and Back too; one played
again never has it. The help of an open view of Tunes (`TourKind.ofView`, since
2026-12-23) has no `HELP`, leaves out the stops of `Tour.without` and is over when the app is put away. A new stop is a constant of `TourStop` and a place in its `TourKind`.
