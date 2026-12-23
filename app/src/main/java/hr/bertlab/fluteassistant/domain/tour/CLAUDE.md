# The tour's order

`Tour` is the order of the stops and nothing more: no word, no size, no Android. What each stop lights and says is
`../../ui/tour`; what it waits for is each tab's own file (`ui/flute/FluteTour.kt` first). Spec:
`docs/superpowers/specs/2026-12-22-onboarding-tour-design.md`. A first tour always ends at `HELP`, by ✕ and Back too; one played
again never has it. A new stop is a constant of `TourStop` and a place in its `TourKind`.
