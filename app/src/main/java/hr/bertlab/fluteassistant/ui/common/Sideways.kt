// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.compose.runtime.staticCompositionLocalOf
import kotlin.math.floor
import kotlin.math.round

/**
 * Whether the screen is drawn for a phone on its side (spec `2026-11-05-landscape-design.md`).
 * `MainScreen` provides it from the window, not the device, so a split screen keeps the upright
 * layouts. Static, as it changes only when the window does and then the whole screen is laid out
 * again anyway.
 */
val LocalSideways = staticCompositionLocalOf { false }

/**
 * The sideways layout's numbers, in dp as plain floats like the flute's `StaffGeometry`, so a unit test can
 * check the sizes the three phones it was drawn for (915 x 411, 800 x 360, 640 x 360) get. The
 * frame, the card, the keys, the staff, the ring and the tuner's window are read from here; a few
 * sizes stay with the screen that draws them (the metronome's panel and well, the picker's keys),
 * and `bigBeatUnit` is what the tests hold `BeatBubbles` to. "Content" is the window less the
 * rail; the card is the stage's white rounded box, whose inside is [CARD_CHROME] smaller than it.
 */
internal object SidewaysGeometry {
    /** The air around the card and the right column, and between them. */
    const val MARGIN = 8f

    /** What the card's padding (16 each side) and border (3 each side) take from its inside. */
    const val CARD_CHROME = 38f

    /** The window height under which the rail and the column are narrower to leave the card its room. */
    private const val SHORT = 400f

    /** The window must be this wide to be sideways: under it the upright layouts already scroll. */
    private const val MIN_WIDTH = 600f

    /** The width of content under which the keys narrow, as upright does on a phone that narrow. */
    private const val NARROW_CONTENT = 630f

    private const val RAIL = 92f
    private const val RAIL_SHORT = 84f
    private const val COLUMN = 116f
    private const val COLUMN_SHORT = 100f

    /** Seven keys a row: 48 wide with 6 gaps (7 * 48 + 6 * 6), or 40 wide with 4 gaps below [NARROW_CONTENT]. */
    internal const val KEYS = 372f
    private const val KEYS_NARROW = 304f
    private const val KEY_GAP_NARROW = 4f

    /** The two rows have one gap between them, which the writing keys take from here, upright and on its side (`FluteKeys`' `KeyRowGap`). */
    internal const val KEY_ROW_GAPS = 12f

    private const val RING_MAX = 304f

    /** The first bubble is a little bigger than the rest, as upright (`BeatBubbles`' `unit * 1.16`). */
    private const val FIRST_BEAT_EXTRA = 0.16f

    /** The most a bubble is while the metronome plays; the takeover's cap (`MetronomeSideways`) is this. */
    const val BIG_BEAT_MAX = 150f

    /** The room between the bubbles while the metronome plays, up to [FEW_BEATS] beats and with more. */
    const val BIG_BEAT_GAP_FEW = 16f
    const val BIG_BEAT_GAP_MANY = 10f

    /** The common bars (2/4, 3/4, 4/4) have up to this many beats, and `BeatBubbles` spaces them more widely. */
    private const val FEW_BEATS = 4

    /** The pitch window is 300 dp tall at scale 1 (`PitchWindow` draws it from this); sideways its scale is the card's inside height over it. */
    internal const val PITCH_WINDOW_HEIGHT = 300f

    /** The ‹ and › buttons either side of the pitch window (upright's `TargetNote` takes them from here). */
    const val ARROW_SIZE = 52f

    /** The room between the window and each arrow button, upright too (`TargetNote`), so the sound bubble's arrow clears the › button. */
    const val ARROW_GAP = 20f

    /** The room between the window block and the words beside it, with the fingering under them. */
    const val FINGERING_GAP = 20f

    /** What the tuner's row spends across besides the window: an arrow and its gap, either side. */
    private const val PITCH_WINDOW_SIDES = 2 * (ARROW_SIZE + ARROW_GAP)

    /** The window is 132 dp wide at scale 1 (`PitchWindow` draws it from this). */
    internal const val PITCH_WINDOW_WIDTH = 132f

    /**
     * The least the fingering is given beside the window, 205 dp wide and about 34 tall (the chart of 2026-11-24; the
     * flute before it was about 40). It is not
     * higher because a camera hole takes width from the tab: an 800 wide phone with a hole of 45 dp
     * (the emulator's) or a 780 wide one with 30 leave 210 or 205, and both must keep the full-size
     * ring. The edge is a window 750 wide at 360 tall.
     */
    const val FINGERING_MIN = 205f

    /**
     * The room from which a line of words beside a fingering is the wide one ([SidewaysWords.Wide]), under it the narrow
     * one: the notes tab's Hold and scales game choose by it (the tuner's layout decides its own).
     */
    const val WORDS_WIDE_FROM = 300f

    /** Wider than tall, and at least [MIN_WIDTH] wide, in either sideways direction. */
    fun isSideways(windowWidth: Float, windowHeight: Float): Boolean =
        windowWidth > windowHeight && windowWidth >= MIN_WIDTH

    /** Whether the frame draws its narrower rail, column and smaller rail contents. */
    fun isShort(height: Float): Boolean = height < SHORT

    fun railWidth(height: Float): Float = if (isShort(height)) RAIL_SHORT else RAIL

    fun columnWidth(height: Float): Float = if (isShort(height)) COLUMN_SHORT else COLUMN

    /**
     * The sideways Pick button's beads are 12 dp where they fit (upright's are 12 too, and not sized by any column); 11
     * until 2026-12-01, when the dots took their letters and grew to hold them.
     */
    private const val PICK_DOT_MAX = 12f

    /** The room between the beads on the Pick button; the sideways button gives it to `LetterDots`, as upright's default (3 until 2026-12-01). */
    const val PICK_DOT_GAP = 2f

    /**
     * What the Pick button keeps free of dots on each side: its outline, the curve of its corner beside
     * the dots, and some air. The row of dots is then at most the column's width less twice this. The scales game's corner button keeps the same
     * for its rows (`ScalePickTrayGeometry.cornerRowsRoom`).
     */
    const val PICK_DOT_INSET = 9f

    /**
     * The Pick button's frame in the column, which the notes games' button (`SidewaysPickShell`) and the scales game's (`SidewaysScaleCorner`)
     * both read, so the two cannot drift apart (one home since 2026-12-08): 84 dp tall at the least, its corners [PICK_ROUND] dp round
     * whatever its height, its shadow [PICK_DEPTH] dp, the word [PICK_WORD_SIDE] dp from its sides and [PICK_WORD_GAP] dp over what is under it.
     * A word that fills the row near its full size (Spanish "Elegir") brings its text box over the 30 dp curve; its ink stays clear of it, by
     * 1.1 dp at the least on the emulator, which is what the scales corner's test reads (the final review, 2026-12-18; a side room of 9.5 dp
     * for the corner alone, from 2026-12-17, drew Croatian "Odaberi" a tenth smaller than it shipped).
     */
    const val PICK_FACE = 84f
    const val PICK_ROUND = 30f
    const val PICK_DEPTH = 5f
    const val PICK_WORD_SIDE = 6f
    const val PICK_WORD_GAP = 4f

    /**
     * The size of a dot on the Pick button, for [letters] dots in a column [columnWidth] wide: the
     * usual 12 where the row of them keeps [PICK_DOT_INSET] clear either side, otherwise the largest
     * whole number that does. Only seven letters (all fifteen notes) on the 100 dp column shrink,
     * to 10; the usual five stay 12 on every phone.
     */
    fun pickDotSize(columnWidth: Float, letters: Int): Float {
        val count = letters.coerceAtLeast(1)
        val room = columnWidth - 2 * PICK_DOT_INSET - PICK_DOT_GAP * (count - 1)
        return minOf(PICK_DOT_MAX, floor(room / count))
    }

    /**
     * The least a Pick bead's label shrinks to in a column [columnWidth] wide: 5 dp in the 100 dp column, where seven beads of 10 dp in
     * fixed do ("Sol") would widen into pills past [PICK_DOT_INSET] at 6 (2026-12-17, four more languages); 6 dp, the beads' own, elsewhere.
     */
    fun pickLabelFloor(columnWidth: Float): Float = if (round(columnWidth) <= COLUMN_SHORT) 5f else 6f

    /** The card: the content less the right column and the margins left of it, between and right of it. */
    fun cardWidth(contentWidth: Float, height: Float): Float = contentWidth - columnWidth(height) - 3 * MARGIN

    /** The width the card's content has. */
    private fun innerWidth(cardWidth: Float): Float = cardWidth - CARD_CHROME

    /** The height the card's content has: the window less the card's margins above and below and its chrome. */
    internal fun innerHeight(height: Float): Float = height - 2 * MARGIN - CARD_CHROME

    fun keysWidth(contentWidth: Float): Float = if (contentWidth < NARROW_CONTENT) KEYS_NARROW else KEYS

    fun keyGap(contentWidth: Float): Float = if (contentWidth < NARROW_CONTENT) KEY_GAP_NARROW else KEY_GAP

    /** The tempo ring, sideways: full size, or the card's height, or half its width where those are less. */
    fun ringSize(cardWidth: Float, height: Float): Float =
        minOf(RING_MAX, innerHeight(height), innerWidth(cardWidth) / 2)

    /** The room between the bubbles while the metronome plays: more for the four beats of the common bars. */
    fun bigBeatGap(beats: Int): Float = if (beats <= FEW_BEATS) BIG_BEAT_GAP_FEW else BIG_BEAT_GAP_MANY

    /**
     * A plain bubble's diameter while the metronome plays: `BeatBubbles`' formula (the first bubble
     * counts [FIRST_BEAT_EXTRA] more) across [innerWidth], but never past [BIG_BEAT_MAX]. No screen
     * calls it: `BeatBubbles` works its size out itself, from the same gaps ([bigBeatGap]) and the
     * same cap, and this is what the tests hold it to.
     */
    fun bigBeatUnit(innerWidth: Float, beats: Int): Float =
        ((innerWidth - bigBeatGap(beats) * (beats - 1)) / (beats + FIRST_BEAT_EXTRA)).coerceAtMost(BIG_BEAT_MAX)

    /** The tuner's pitch window grows with the card's height; unlike upright it is not capped at scale 1. */
    fun pitchWindowScale(height: Float): Float = innerHeight(height) / PITCH_WINDOW_HEIGHT

    /**
     * What the card's width leaves the fingering beside the pitch window: the card's inside less the
     * window with its arrows and the gap after it. [fingeringBeside] asks whether that is enough, and
     * `TunerSideways` gives the fingering its column from the same numbers.
     */
    fun fingeringRoom(cardWidth: Float, height: Float): Float {
        val window = PITCH_WINDOW_SIDES + PITCH_WINDOW_WIDTH * pitchWindowScale(height)
        return innerWidth(cardWidth) - window - FINGERING_GAP
    }

    /**
     * Whether the fingering stands beside the pitch window: when [fingeringRoom] is [FINGERING_MIN] or
     * more. At 360 tall a window under 750 wide says no, which is the 640 wide phone and any narrower.
     */
    fun fingeringBeside(cardWidth: Float, height: Float): Boolean = fingeringRoom(cardWidth, height) >= FINGERING_MIN
}
