# The tuner: how parts of it work, and why

Moved word for word from `CLAUDE.md` beside it on 2026-12-08, so that they are read only when needed. What must not be
broken is in `CLAUDE.md`, and so is "Asking for the microphone", which "Sideways" below speaks of.

## The microphone's source

A phone with no UNPROCESSED source is heard through MIC (`AudioRecordTunerEngine.FALLBACK_SOURCE`), which its maker
shapes with gain control and noise suppression. The phone the app is tested on is such a phone: every one of its logged
openings says `source=MIC unprocessedSupported=false`, and every level rule was set on its MIC (`MIN_LEVEL`, the gap's
and the fade's ratios, the room's floor, `SOUND_LEVEL` and `CLOSE_LEVEL`, Hold's push).

VOICE_RECOGNITION, which Android's compatibility rules require to have both off by default (CDD 5.4.2), was tried on
that phone on 2026-12-02 (the review of that day, the user's "ok" to try it and then "can you perform requested check
by yourself"; no flute, so the app's own players through the phone's speaker and flute notes from the laptop's, each
recorded through both sources turn about, twice; rig, recordings and tables in
`.superpowers/dsp-phone-check-2026-12-02/`). It stays MIC, and the word is not to be changed alone:

- **Quieter.** The tuner's own notes come in at -14 to -16 dBFS through MIC (level 0.73 to 0.76) and at -18 to -23
  through VOICE_RECOGNITION (0.61 to 0.69); the laptop's notes, at a distance, 10 to 12 dB quieter (its loudest 0.49
  through MIC, 0.29 to 0.32 through the other). MIC's gain is the phone's own and follows the room, so the two are
  not one step apart.
- **What that costs with the rules as they stand.** The frames the child's 162 recorded runs count as her note lie at
  0.73 (the middle), a quarter under 0.63, one in twenty under 0.49. Six dB quieter, 13 in a hundred of them would fall
  under Listen to me's floor (`MIN_LEVEL`, 0.45) and not be judged; 11 dB quieter, 25.
- **The room is left in.** MIC's silence is -75 to -85 dBFS, the other's -62 to -72: the room itself. A quiet note is
  lost in it some 10 dB sooner: of the laptop's notes 18 dB under its loudest, MIC read every frame and the other 10 to
  16 of 17; at 24 dB under, MIC nearly all and the other 7 of 17. At a note's usual loudness both read every frame.
- **For it: the tick.** The phone's own tick reaches MIC 69 to 71 ms after the clocks' time (the figure of
  `ui/flute/DESIGN.md`, "The clocks outrank the sound") and VOICE_RECOGNITION 47 to 48 ms after: 23 ms of that
  lateness are MIC's own processing. And its levels are the sound's own, the same from one minute to the next.

So a change is that word together with every level rule set again on a flute's levels through it (a child's playing
recorded through it: `session.audio` names a recording's source), and the tuner's reach in a quiet room weighed
against the 23 ms. `AudioRecordTunerEngineFramesTest` holds the choice on the JVM.

## Sideways

Since 2026-11-05 (spec `docs/superpowers/specs/2026-11-05-landscape-design.md`, "Tuner"; what every tab
shares sideways is in `../DESIGN.md`). `TunerContent` branches on `LocalSideways` before its padded column:
the microphone card first (it branches itself, below), then `TunerSideways` (`TunerSideways.kt`). One layout,
as the height leaves little choice. The numbers come from `SidewaysGeometry`, which the unit tests pin.

- **The pitch window** stays vertical, because up means higher, and grows to fill the card's height:
  `pitchWindowScale` is the inside height over 300, so 1.19 at 411 tall (the home ring 157 dp across against
  132) and about 1.02 at 360. `PitchWindow` takes `maxScale` for this, where upright keeps its cap of 1. In Tune
  mode it stands between the ‹ › (52 dp); in Which? mode their room stays empty, so the ring does not move
  when the mode changes.
- **The 20 dp gap.** The arrows stand 20 dp from the window, upright's `ButtonGap`, and the window block is 20
  dp from the words (`SidewaysGeometry.ARROW_GAP`, `FINGERING_GAP`; `PITCH_WINDOW_SIDES` is derived from
  them, so the decision below and the layout use the same numbers). The first build had 14, from the mockup,
  and the sound bubble's arrow, which reaches 24 x scale dp past the window's edge (about 29 dp at 1.19), ran
  into the › button in the 2 to 4 cent band just outside "Perfect!", which is when the child is closest. Under
  the 750 dp edge the arrows are 44 dp with a 12 dp gap, as `fit-v2.html` draws.
- **The fingering's rule.** It stands beside the window, under the line of words, in what the card
  leaves: `fingeringRoom` is the card's inside less the window with its arrows and the 20 dp gap, so 324 dp
  wide at 915 x 411 and 255 at 800 x 360. When that is under 205 (`fingeringBeside`) it moves under the window
  across the card, and the window shrinks by its height plus 12 dp to make room (237 dp tall; `fit-v2.html`).
  At 360 tall that is a window under 750 dp wide: the 640 wide phone, and a wider phone whose camera hole
  leaves it less, as a hole takes width from the tab (the emulator's takes 45 dp at 800 x 360). An 800 wide phone
  keeps the full-size ring with a hole up to 50 dp, a 780 wide one with a hole up to 30. The number was 240 first,
  which put the edge at 785 and sent a 780 wide phone, or an 800 wide one with a hole over 15 dp, to the
  small layout (the final review, 2026-11-06). 205 keeps it down to 750 with the fingering 205 wide and about 34 tall
  (since the chart of 2026-11-24; the flute of 2026-11-17 was about 40, the strip before it 30); under the window it
  is at most 300 dp wide (`UnderFingeringWidth`, set for the taller flute so it took no more of the window than the
  strip did across the whole card; the chart is 49 dp tall there); `TunerSidewaysTest` covers 780 and 750. The one
  line (since 2026-11-18, the calmer Tune view; until then a status line, 40 sp in a 48 dp box, over an advice line in
  a fixed 58 dp box) takes the room both had, 108 dp, up to two lines at 40 sp (124 dp and three lines at 28 sp under
  the 750 dp edge), so the fingering stands where it stood and never moves whatever the line says. A failed microphone
  says one translated line (`micFailed`, `mic_failed`) in it, as nothing is heard then. The cause goes to the log
  (`tuner.error`) and never to the screen: a child can do nothing with it. It shrinks before it cuts a word
  (`StatusLine`'s floor and `autoSize`).
- **The right column** holds the buttons, 116 wide with the emoji over the word: Which? over Tune as one child low
  (92 tall, 80 when the window is short), the chosen one in the chosen colour (`FluteColors.chosen`), in both modes. They are a `selectableGroup` with the
  `tuner_mode` description. Hear over How? stood at the top in Tune mode until 2026-11-18 (the calmer Tune view: the
  window is Hear and the line opens the guide, as upright).

## The microphone in split screen

Since 2026-11-06 (spec `2026-11-06-tablet-design.md`, "Google's basics"), accepted as it is. On Android 10 and
later, when two apps record, the one on top gets the audio and the other silence, with no error: the tuner goes
quiet and hears again when its pane is back on top. `AudioRecordTunerEngine` does not look at `isClientSilenced`, so
`micFailed` stays false and the flute's Your turn hears nothing (since 2026-11-27 it runs on the beat: its notes are
marked "not heard" and it ends by itself after two silent bars). Showing the failure line would need plumbing through
both ViewModels and new words on the flute; giving the microphone up on losing focus would stop Your turn when the
child touches the other pane. Android 7 to 9 stays first come, first served. None of this has been run on a device:
the emulator needs `-no-audio`, and there is no tablet.
