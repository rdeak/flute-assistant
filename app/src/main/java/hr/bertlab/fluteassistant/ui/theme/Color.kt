// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.theme

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import hr.bertlab.fluteassistant.R

/*
 * A fixed, playful palette for a children's app, taken from the Claude Design canvas: white
 * cards on sky blue (light) or deep navy (dark), thick ink outlines, and bright fills that
 * mean the same thing everywhere (yellow = now, green = go, coral = stop, one color per
 * note letter; what is chosen is `FluteColors.chosen` since 2026-12-01). Wallpaper-based dynamic color is deliberately not used so the app looks the
 * same on every child's phone. Text on a bright fill is always [InkOnFill], in both themes.
 * A note on the flute's staff is the staff's ink, as paper prints it (since 2026-11-30), but the
 * current one, on the yellow rectangle ([FluteColors.litBand]), which is its letter's color ([NoteLetterColors], Rainbow,
 * the name's own; since 2026-12-01, a stronger shade before): a letter's color is its name's.
 */

// Bright fills, the same in both themes.
val Sun = Color(0xFFFFD93D)
val Go = Color(0xFF5BE07E)
val Stop = Color(0xFFFF8A80)
val InkOnFill = Color(0xFF1F2440)

// The big action buttons (BigActionButton), the same in both themes: deep enough that white
// text and icons on them pass contrast, unlike [InkOnFill] on the light [Go] and [Stop].
val ActionGo = Color(0xFF0F7A3E)
val ActionStop = Color(0xFFC62F2F)
/** The flute's "Your turn", the button that makes the phone listen: a third deep action color, blue. */
val ActionListen = Color(0xFF1F5FBF)
val OnAction = Color.White

/**
 * The tuner's tick when the note is in tune (and the tuning guide's tick and push-in arrow): Play's and OK's deep green
 * ([ActionGo]) since 2026-12-01, the user's "tick B" (spec `2026-12-01-tick-tints-chosen-design.md`), still green for
 * right; `#22A35A` before, which was F's green (1.01 to 1), so on an in-tune F only the tick's white edge showed.
 */
val InTuneGreen = ActionGo

/** The app icon's golden square, also @drawable/ic_launcher_background. */
val AppIconGold = Color(0xFFFFC857)

/**
 * One color per note letter (C red to B pink, the order of a rainbow), used for a note's
 * name wherever it appears: name bubbles, fingering keys, the notes game's staff, the flute
 * keys and the tune's name pills. The flute's staff draws its notes in ink, the current one in
 * this color (above). The same in day and night.
 *
 * Rainbow since 2026-12-01 (the user's pick A of two, from the app's own pictures, after asking
 * for colors "plaful and enaging with good contrast on black and white"; spec
 * `2026-12-01-note-colors-rainbow-design.md`): the most saturated color of each of the seven
 * hues at a luminance of 0.27, so each reads at least 3.27 to 1 on the day's white card, 4.32 to
 * 1 on the night's, 3.03 to 1 beside the night's near-white staff lines, and its black name on it
 * 4.60 to 1 (`ThemeContrastTest`). No yellow that light-looking reads on white, so E is gold, and
 * no longer [Sun]. The pastels before (`#FF6B6B` to `#F7A1C4`, E being [Sun]): git `72de4ef5`.
 */
val NoteLetterColors = listOf(
    Color(0xFFFF4C4C), // C, red
    Color(0xFFE06E00), // D, orange
    Color(0xFFB08800), // E, gold
    Color(0xFF00A52C), // F, green
    Color(0xFF009E9B), // G, teal
    Color(0xFFAB6EFF), // A, violet
    Color(0xFFFF39A8), // B (H in Croatian), pink
)

/** Everything that changes between light and dark; read it through [FluteTheme.colors]. */
@Immutable
data class FluteColors(
    /** Behind everything. */
    val page: Color,
    /** The big rounded stage each tab draws on, and the bars. */
    val card: Color,
    /** A plain (white in light mode) button. */
    val raised: Color,
    /** Quiet fills inside a card, such as the dial's center and idle beat bubbles. */
    val track: Color,
    /** Thin borders of cards and of things that cannot be pressed. */
    val border: Color,
    /** The thick outline and the solid shadow of everything that can be pressed. */
    val outline: Color,
    val text: Color,
    val mutedText: Color,
    /** The tint of the staff's spaces in the note game. */
    val staffSpace: Color,
    /**
     * The metronome ring's five speed bands, slowest first (the flute's speed panel shows the same ring): one sky blue that
     * grows with the speed, lighter to deeper by day and darker to brighter at night, so "faster" reads without color
     * vision and the rainbow is the notes' alone (since 2026-12-01, the user's "ring A"; spec
     * `2026-12-01-speed-ring-and-off-keys-design.md`; a pastel rainbow before, blue to red, git `72de4ef5`).
     */
    val tempoBands: List<Color>,
    /**
     * The current note on the flute's staff, one color a letter, C to B: [NoteLetterColors] in both themes, the name's
     * color (the user, 2026-12-01: first 2.0.2's pastels, then Rainbow the same day; the stronger shades of 2026-11-30
     * before, git 6a2e839f).
     */
    val litNote: List<Color>,
    /**
     * The rectangle behind the current step of the flute's staff and its name (playing, the animal's, chosen or held; since
     * 2026-12-12, the user's pick A, where a yellow ring and a yellow pill outline were, and a band behind a held step
     * alone): solid, as the staff's lines are drawn again over it. By day the soft yellow the held band was, [Sun] at 0.35
     * on the white card, made solid. At night a dark gold, [Sun]'s hue darkened (the user's "looks good, go" to the
     * analysis of 2026-12-12): the held band's [Sun] at 0.15 there was gray, the navy card taking its color, and this gold
     * keeps its numbers, Rainbow's letters 3.0 to 1 on it and 1.44 to 1 on the night card. A lighter gold reads less: every
     * letter is as light as the others, so a yellow light enough to look bright drops the playing note to 2.5 and under.
     * By day the letters read 2.90 (`ThemeContrastTest`).
     */
    val litBand: Color,
    /**
     * The pale tint of each letter, C to B, for a note not yet learned (the picker's and the summary's keys, Pick's pale
     * beads): a light, clean pastel of the letter's hue by day and a deep one at night, so each keeps its own hue (since
     * 2026-12-01, the user's "tints B"; spec `2026-12-01-tick-tints-chosen-design.md`). The 0.3 mix of the Rainbow
     * colors into the card before went dusty by day, E beige, and purple-gray at night. A name on one is ink by day, the
     * theme's text at night (`labelOn`).
     */
    val noteTints: List<Color>,
    /**
     * What is chosen and stays: the open tab's pill, the tuner's mode pills, the chosen octave, the open book. Sky by
     * day and a light pill at night, ink on both (since 2026-12-01, the user's "b light, a dark"; spec
     * `2026-12-01-tick-tints-chosen-design.md`), so [Sun] means what is happening now; until then the chosen things were
     * [Sun] too, six yellow things at once on the flute tab.
     */
    val chosen: Color,
    /**
     * The writing staff's caret, where the next note goes (since 2026-12-12, the user's pick C; spec
     * `2026-12-12-flute-writing-caret-and-length-round-design.md`): Listen to me's blue, [ActionListen], by day (6.1 to 1 on
     * the white card) and a light blue at night (7.0 on the navy), as the drawing had them; at least 3 to 1 on the card, as a
     * thin line must be, and never the staff's ink, so it is not read as a bar line (`ThemeContrastTest`).
     */
    val caret: Color,
    /**
     * The chosen part's band on the flute's first screen (since 2026-12-15, spec `2026-12-15-flute-play-a-part-design.md`, "The
     * part and its band"), under the staff's ink: the [chosen] sky by day (10.5 to 1 for the ink) and at night a deep blue the
     * white ink reads over (7.5 to 1), the page's #3A5A9A at 0.75 over the navy card made solid, as the lit rectangle is
     * (`ThemeContrastTest`). Its end edges and its ✕ are the [caret].
     */
    val partBand: Color,
    /**
     * A green drawn straight on the card, the tuning guide's push-in arrow: [InTuneGreen] by day (5.42 to 1) and the
     * Sound switch's light green, [Go], at night (8.6), where the deep green read 2.63 (the final review of 2026-12-01).
     */
    val goArrow: Color,
    /**
     * What an emoji the phone draws black is drawn in where it stands on the page or the bar, the notes tab's 🎼 when
     * its tab is not open: [Color.Unspecified] by day, as the phone draws it, and the night's text, white, at night,
     * where the black stood unseen on the navy (since 2026-12-04, the user: "on dark notes tab unselected is not
     * visible, instead of black make it white when it's not selected, but when it's selected keep today styles"). On
     * the open tab's pill, [chosen] and light at night too, it stays black.
     */
    val blackEmoji: Color,
    /**
     * The concert flute's drawing where it stands on the page, the card or the bar (since 2026-12-24, `FlutePicture`): with an ink
     * outline by day, in light lines at night, where the ink cannot be seen (the user's pick of two). On a fill that is
     * light at night too, the open tab's pill, it is the day's.
     */
    @param:DrawableRes val flute: Int,
)

val LightFluteColors = FluteColors(
    page = Color(0xFFEAF4FF),
    card = Color(0xFFFFFFFF),
    raised = Color(0xFFFFFFFF),
    track = Color(0xFFE3ECF8),
    border = Color(0xFFC3D2E8),
    outline = Color(0xFF1F2440),
    text = Color(0xFF1F2440),
    mutedText = Color(0xFF4F5878),
    staffSpace = Color(0xFFF1F6FD),
    tempoBands = listOf(
        Color(0xFFD9E8FF),
        Color(0xFFC1D8FF),
        Color(0xFFA6C6FF),
        Color(0xFF88B1F7),
        Color(0xFF6A9AEC),
    ),
    litNote = NoteLetterColors,
    litBand = Color(0xFFFFF2BB),
    noteTints = listOf(
        Color(0xFFFFE0DC), // C
        Color(0xFFFEE1D1), // D
        Color(0xFFFDE6AF), // E, butter
        Color(0xFFC9F6CA), // F
        Color(0xFFACF8F5), // G
        Color(0xFFECE3FF), // A
        Color(0xFFFFDDEB), // B (H in Croatian)
    ),
    chosen = Color(0xFFC1D8FF),
    caret = ActionListen,
    partBand = Color(0xFFC1D8FF),
    goArrow = InTuneGreen,
    blackEmoji = Color.Unspecified,
    flute = R.drawable.ic_part_flute,
)

val DarkFluteColors = FluteColors(
    page = Color(0xFF171A2E),
    card = Color(0xFF23284A),
    raised = Color(0xFF2F365C),
    track = Color(0xFF2F365C),
    border = Color(0xFF3E4670),
    outline = Color(0xFF090B18),
    text = Color(0xFFF4F6FF),
    mutedText = Color(0xFFBAC2E0),
    staffSpace = Color(0xFF2A3055),
    tempoBands = listOf(
        Color(0xFF34406E),
        Color(0xFF3B4B82),
        Color(0xFF435796),
        Color(0xFF4B63AA),
        Color(0xFF5470BE),
    ),
    litNote = NoteLetterColors,
    litBand = Color(0xFF504200),
    noteTints = listOf(
        Color(0xFF733A36), // C
        Color(0xFF6F3F20), // D
        Color(0xFF5F4A0C), // E
        Color(0xFF2F5831), // F
        Color(0xFF005957), // G
        Color(0xFF544272), // A
        Color(0xFF6E3952), // B (H in Croatian)
    ),
    chosen = Color(0xFFF4F6FF),
    caret = Color(0xFF8DB6FF),
    partBand = Color(0xFF344E86),
    goArrow = Go,
    blackEmoji = Color(0xFFF4F6FF),
    flute = R.drawable.ic_part_flute_night,
)
