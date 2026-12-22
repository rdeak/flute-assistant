// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.engrave.LineMark
import hr.bertlab.fluteassistant.domain.engrave.StaffLine
import hr.bertlab.fluteassistant.domain.engrave.StepPart
import hr.bertlab.fluteassistant.domain.notes.StaffNotes
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.NoteValue
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.tuner.Accidental
import hr.bertlab.fluteassistant.ui.common.KeySignaturePlaces
import hr.bertlab.fluteassistant.ui.common.MusicSymbols
import hr.bertlab.fluteassistant.ui.common.NamePill
import hr.bertlab.fluteassistant.ui.common.TabletGeometry
import kotlin.math.roundToInt

/**
 * Where [TuneStaff] draws everything, in dp. The canvas of 2026-11-02 drew the staff with lines
 * 24 apart and the note's letter inside each head; at the user's request (the same evening) the
 * heads lost their letters and every stem points up, the names and lengths going to the line of
 * pills under each note ([NAMES_TOP]), so the staff is drawn at three quarters
 * of the canvas's size ([LINE_GAP] 18, a step 9; chosen while a name bubble briefly sat there) to
 * leave room for that line and for c³'s stem, 87 dp above the top line. Spacing along the
 * staff stays the canvas's 29 dp a beat. c³'s stem may reach [OVERFLOW_TOP] above the box, into
 * the stage's padding, and c¹'s tie and, with no names row, its yellow [OVERFLOW_BOTTOM] below it, into the gap
 * above the line of pills, rather than make the staff that much taller; both stay inside what the
 * scrolling row lets a child draw beyond it (30 dp). Kept apart from the drawing so a unit test can
 * check that no note, at any height and length, lit or tied, goes further.
 *
 * Since 2026-11-18 (spec `2026-11-18-flute-every-octave-design.md`, Revision 3) the flute writes up to c⁴, five ledger
 * lines over the staff. Every number here stands: a tune that goes above c³ needs room over the staff ([roomOver], up
 * to [HIGH_ROOM]), and the staff is drawn that much lower in a box that much taller. Upright, while the child writes,
 * the box is this height and never changes (since 2026-12-10; until then it took what the tab had to spare too, up to
 * [HIGH_ROOM]); the staff stands at its
 * bottom, at full size while the box has the room the tune needs ([restingScale]). While the tune runs it has only the
 * room it needs and is no taller than before ([runningScale]): a tune with no note above c³ runs exactly as before.
 */
internal object StaffGeometry {
    /** One note step: a line to the next space. */
    const val STEP = 9f
    const val LINE_GAP = STEP * 2

    /** The top line (f²), with room above it for the high notes' stems (c³'s reaches 87 dp up). */
    const val TOP_LINE_Y = 75f

    /** The bottom line (e¹); the others lie [LINE_GAP] apart between them. */
    const val BOTTOM_LINE_Y = TOP_LINE_Y + LINE_GAP * 4
    const val MIDDLE_LINE_Y = TOP_LINE_Y + LINE_GAP * 2
    const val LINE_WIDTH = 2f

    /**
     * The staff's height: down to c¹, two steps under the bottom line. Its yellow with no names row ([LIT_AIR] under its head)
     * reaches 6 dp past it, within [OVERFLOW_BOTTOM]; with the names row the yellow runs on down past the names.
     */
    const val HEIGHT = 175f

    /** How far c³'s stem (and b²'s, a little) may reach above the box: within the stage's 16 dp padding, clear of its 3 dp border. */
    const val OVERFLOW_TOP = 12f

    /**
     * How far c¹'s yellow (the rectangle's foot with no names row, [litBottom]; its ring until 2026-12-12) and the tie
     * under it may reach below the box: within the gap above the names.
     */
    const val OVERFLOW_BOTTOM = 8f

    /**
     * The names under the staff (the user, 2026-11-02: "align note names with the notes, left to
     * right"): a pill per step in the same room as its notes on the staff (a pill per piece until 2026-11-25), [NAMES_GAP]
     * under it, so notes and names scroll as one; [TOTAL_HEIGHT] is the staff and its names together.
     */
    const val NAMES_GAP = 14f
    const val NAMES_TOP = HEIGHT + NAMES_GAP
    const val PILL_HEIGHT = 36f
    const val PILL_GAP = 3f

    /**
     * A name pill's corners: nearly square, about a fifth of its height, 7 (since 2026-12-12, with the lit rectangle; the user
     * liked the square pills a throwaway build showed on 2026-12-11, measured from those pictures); 13, round, before. The share
     * is every name pill's ([NamePill], in `ui/common`): the piano writing stage's pills, Fingers' and the scales game's take it
     * by their height.
     */
    const val PILL_RADIUS = NamePill.CORNER * PILL_HEIGHT / NamePill.HEIGHT

    /**
     * The marks row under the names (since 2026-11-04, "Your turn"): under each name, in the
     * first beat's room so it stands under the head, the star a note earned, or the note heard
     * for a wrong one as a bubble until the next note is judged. [TOTAL_HEIGHT] is the staff, its
     * names and its marks: 16 more than before the row, the air under the pills used.
     */
    const val MARKS_GAP = 6f
    const val MARKS_TOP = NAMES_TOP + PILL_HEIGHT + MARKS_GAP
    const val MARKS_HEIGHT = 26f
    const val MARK_SIZE = 20f
    /** The arrow beside the live bubble of a note sounding off its pitch (2026-11-14), smaller than a mark. */
    const val PITCH_ARROW_SIZE = 12f
    /** The arrow's middle, right of the bubble's middle: just past its edge, overlapping it by a dp as in the mockup. */
    const val PITCH_ARROW_X = (MARKS_HEIGHT + PITCH_ARROW_SIZE) / 2 - 1
    const val TOTAL_HEIGHT = MARKS_TOP + MARKS_HEIGHT

    /**
     * The names row and the gap under it: what a staff with no names row leaves out (since 2026-12-11, the user's pick A: on
     * its side with a piano, where a phone's page drew the flute too small for whole names). A marks row then stands where
     * the names stood, so the slurs' floor and the loud and soft letters keep the room they keep from the names; since the
     * same evening a page with the piano has no marks row either ([totalHeight]).
     */
    const val NAMES_ROW = MARKS_TOP - NAMES_TOP

    /**
     * The room under the name pills on a staff with no marks row (since 2026-12-11): the muted arcs under joined steps,
     * [PILL_TIE_GAP] under the pills and dipping [PILL_TIE_DIP], with half the waiting arc's 2.2 stroke (`StaffSlurs.kt`),
     * rounded up for the edge's anti-aliasing; the lit rectangle's foot ([BAND_BOTTOM], 6 under the pills) is inside it.
     */
    const val PILL_ARC_ROOM = 11f

    /**
     * The staff's height with its names row ([namesRow]) and its marks row ([marksRow]): [TOTAL_HEIGHT]; with no names row
     * [NAMES_ROW] less. With no marks row (a page with the piano, since 2026-12-11, the user: "give it to music": the marks
     * stand on Listen to me's page alone, which shows no piano) it ends under what the names row draws, [PILL_ARC_ROOM]
     * under the pills, or with no names row either at the names' top, [NAMES_TOP]: the slurs' floor and the lit rectangle's
     * foot are over it.
     */
    fun totalHeight(namesRow: Boolean, marksRow: Boolean = true): Float = when {
        marksRow -> if (namesRow) TOTAL_HEIGHT else TOTAL_HEIGHT - NAMES_ROW
        namesRow -> NAMES_TOP + PILL_HEIGHT + PILL_ARC_ROOM
        else -> NAMES_TOP
    }

    /** Where the marks row stands: under the names row, or with none ([namesRow] false) where the names stood. */
    fun marksTop(namesRow: Boolean): Float = if (namesRow) MARKS_TOP else MARKS_TOP - NAMES_ROW

    /** The room c⁴ needs over the box, which holds notes up to c³ (since 2026-11-18): seven steps, from c³'s place (14) to c⁴'s (21). */
    const val HIGH_ROOM = 63f

    /** c³'s place (c¹ = 0): the highest note the box holds with no room over it. */
    private const val C3_PLACE = 14

    /**
     * The room [tune] needs over the box, in dp at rest: a step ([STEP]) for each place its highest note stands over
     * c³ (a black note counts by its letter's place), [HIGH_ROOM] at c⁴; none with no note above c³. With its room the
     * highest note stands where c³ stands with none. Since 2026-12-09 a fermata over a high stem needs room as a note
     * would ([MarkGeometry.fermataTop]: it may reach [OVERFLOW_TOP] over the box, as c³'s stem does), so a c⁴ with one
     * needs [HIGH_ROOM] and the fermata's reach. Since 2026-12-22 a fermata over a beamed note stands over its beam: with
     * [line], the tune's, it is counted over its group's highest stem ([MarkGeometry.highestFermata]).
     */
    fun roomOver(tune: List<LineItem>, line: StaffLine? = null): Float {
        val notes = highestPlace(tune)?.let { ((it - C3_PLACE) * STEP).coerceIn(0f, HIGH_ROOM) } ?: 0f
        val fermata = MarkGeometry.highestFermata(tune, line)?.let { -OVERFLOW_TOP - it } ?: 0f
        return maxOf(notes, fermata)
    }

    /** [roomOver] of [score]'s line, its beams read only where a note carries a fermata: nothing else over the staff goes by them. */
    fun roomOver(score: Score): Float {
        val tune = score.line.items
        return roomOver(tune, if (tune.any { it is Sounding && it.marks.fermata }) StaffLine.of(score) else null)
    }

    /** The place of [tune]'s highest note (c¹ = 0; a black note by its letter's place), none with no note. */
    fun highestPlace(tune: List<LineItem>): Int? = tune.filterIsInstance<Sounding>().maxOfOrNull { it.pitch.place }

    /**
     * The scale of the staff while the child writes, upright, when the tune needs [room] over it and its box is [box]
     * tall (the released [TOTAL_HEIGHT] at every height since 2026-12-10, the redesign's call 6; until then what the tab's
     * height had to spare as well, up to [HIGH_ROOM]): 1 while the box has the room, else what fits the tune in it, so the
     * box and the keys under it never move.
     */
    fun restingScale(room: Float, box: Float = TOTAL_HEIGHT): Float = minOf(1f, box / (TOTAL_HEIGHT + room))

    /** The scale of the running staff upright with [room] over it: [RunningStaffScale], or less, so it is never taller than a tune up to c³ runs. */
    fun runningScale(room: Float): Float = minOf(RunningStaffScale, TOTAL_HEIGHT * RunningStaffScale / (TOTAL_HEIGHT + room))

    /** A name's letters in its pill: [NAME_SIZE] at the staff's scale, never under [NAME_FLOOR] (since 2026-12-09, [nameSize]). */
    const val NAME_SIZE = 17f
    const val NAME_FLOOR = 11f

    /**
     * The most a name's letters are at [scale]: [NAME_SIZE] times it, and never under [NAME_FLOOR], the least they shrink to,
     * which a c¹-to-c⁴ tune with marks under it on the smallest phone (0.62) would pass (the spec's "the names keep the
     * floor there").
     */
    fun nameSize(scale: Float): Float = maxOf(NAME_SIZE * scale, NAME_FLOOR)

    /** The most the flute's staff is drawn beside a piano (since 2026-12-08, Play's own card's size until stage 3). */
    const val DUET_SCALE = 1.2f

    /**
     * The most the flute's staff is drawn beside a piano when the tune needs [room] over it: [DUET_SCALE], or less, so a tune
     * above c³ is no taller than one up to c³ (c⁴ at 0.96). The first screen's page caps a duet here ([PageGeometry.scale],
     * since 2026-12-10), at rest and, since stage 3, in Play, which had a scale of its own until then (`duetScale`).
     */
    fun duetCap(room: Float): Float = minOf(DUET_SCALE, TOTAL_HEIGHT * DUET_SCALE / (TOTAL_HEIGHT + room))

    /**
     * How the writing staff is drawn: its [scale], the [room] over it that it is drawn with and, since 2026-12-09, the room
     * [under] it for its marks ([MarkGeometry.under]): the names and marks rows that much lower.
     */
    data class Fit(val scale: Float, val room: Float, val under: Float = 0f)

    /**
     * How the writing staff of a tune that needs [needed] of room over it and [under] it (its marks, since 2026-12-09) is drawn
     * in a box [box] tall. Upright the box is the writing screen's 257 at every height (since 2026-12-10), so the keys never
     * move: the tune at full size while the box has its room, smaller where not, and with all the room the box has, the names
     * and the marks where they are for that scale. On its side (since stage 5 of the redesign, 2026-12-11) the box is the
     * writing card's inside, and the staff is as large as it lets, at most 1, or a zoomed tab's ([zoom] over 1) cap
     * ([TabletGeometry.sidewaysStaffScale]), with the room it needs, the screen standing it in the card's middle. The
     * instrument tabs stand over the box in both, so nothing in it keeps clear of them (the 🪈 | 🎹 toggle stood in the card
     * on its side until stage 5, and the staff stood lower, or smaller, under it). A run is the first screen's page, upright
     * and on its side (`PageGeometry`).
     */
    fun fit(sideways: Boolean, zoom: Float, box: Float, needed: Float, under: Float = 0f): Fit {
        if (!sideways) {
            val scale = restingScale(needed + under, box)
            return Fit(scale, box / scale - TOTAL_HEIGHT - under, under = under)
        }
        val most = if (zoom > 1f) TabletGeometry.sidewaysStaffScale(zoom) else 1f
        return Fit(minOf(most, box / (TOTAL_HEIGHT + needed + under)), needed, under = under)
    }

    /**
     * Where the writing staff's row of notes is clipped under [key] at [scale] (since stage 2 of the piano): as [notesClip]
     * says, but never further left than [NOTES_CLIP], as a staff drawn smaller slid under the book and the knob, which kept
     * their size, while they stood in the staff's corner (upright until 2026-12-10, on its side until stage 5 of the
     * redesign): kept, so that no note moved when they went.
     */
    fun writingClip(key: KeySignature, scale: Float): Float = maxOf(notesClip(key) * scale, NOTES_CLIP)

    /** The muted arc under the pills of two joined steps (a slur, a tie by ⌒): [PILL_TIE_GAP] under them, dipping [PILL_TIE_DIP]. */
    const val PILL_TIE_GAP = 4f
    const val PILL_TIE_DIP = 5f

    /** Where the staff's [position] (0 = c¹, [StaffNotes.positionOf]) sits. */
    fun yOf(position: Int): Float = BOTTOM_LINE_Y + (StaffNotes.LINE_POSITIONS.first() - position) * STEP

    /** Whether [position] is on a line (a ledger line too) rather than in a space: a dot moves up off it. */
    fun onLine(position: Int): Boolean = position % 2 == 0

    /**
     * The staff's symbols come from the music font (since 2026-11-24; spec `2026-11-24-flute-staff-music-symbols-design.md`,
     * part 3): a SMuFL em is four line gaps, and each symbol is drawn at a share of it that keeps today's room, so the
     * animal, the slurs, the knob and the book keep their numbers (the lit ring's too, until 2026-12-12). The sizes these give are `MusicSymbols`'
     * (Bravura 1.482's, in staff spaces) times [LINE_GAP] times the share.
     */
    const val EM = 4 * LINE_GAP
    const val HEAD_SHARE = 0.9f
    const val WHOLE_SHARE = 0.7f
    const val FLAG_SHARE = 0.45f
    const val REST_SHARE = 0.65f
    const val SIGN_SHARE = 0.6f
    const val DOT_SHARE = 1f
    const val CLEF_SHARE = 0.8f
    const val BREATH_SHARE = 0.4f

    /**
     * The half and the whole rest, short blocks: at this share 15.3 dp wide, the width drawn before the font (15); at
     * [REST_SHARE] they would be 13 dp, at the em's full size 20 (the final review: then a dotted half rest's dot touched it).
     */
    const val REST_BLOCK_SHARE = 0.75f

    /** A dotted half rest's dot, right of the rest's center, a space up. */
    const val REST_DOT_X = 13.5f

    /** The G line, the second from the bottom: the clef's baseline. */
    const val G_LINE_Y = TOP_LINE_Y + 3 * LINE_GAP

    /** The clef, from the staff's left edge (4 dp in until 2026-11-24: the font's clef is wider). */
    const val CLEF_X = 0f

    /** The clef's foot, its lowest point, what stands over the first screen's flute 🗑️ (since 2026-12-17, `PageGeometry.binDown`). */
    const val CLEF_FOOT_Y = G_LINE_Y + MusicSymbols.CLEF_DROP * LINE_GAP * CLEF_SHARE

    /** The clef's right edge: the time signature keeps clear of it. */
    const val CLEF_RIGHT = CLEF_X + MusicSymbols.CLEF_WIDTH * LINE_GAP * CLEF_SHARE

    /**
     * The round speed knob, [CORNER_BUTTON] across with a [CORNER_SHADOW] shadow (since 2026-11-04): the first screen's speed
     * row is as tall as the two (`PageGeometry.SPEED_ROW`). The name is of the staff's left corner, where the knob stood at
     * the top and the open book, as wide, under the clef ([NOTES_CLIP] is no less, so no note ran under either) until they
     * left the staff (upright 2026-12-10, on its side at stage 5 of the redesign).
     */
    const val CORNER_BUTTON = 54f
    const val CORNER_SHADOW = 5f

    /**
     * What stands on the speed knob (since the evening of 2026-11-04, the user's pick "E" from
     * true-size mockups): the tab bar's drum, [KNOB_DRUM] tall, [KNOB_DRUM_SHIFT] up and left of the
     * disc's middle to leave the badge its corner, and the speed's animal, [KNOB_BADGE_ANIMAL] tall,
     * in a round badge [KNOB_BADGE] across with a [KNOB_BADGE_EDGE] edge at the disc's lower right. The
     * badge reaches [KNOB_BADGE_OVERHANG] past the knob's box to the right and below: to
     * [NOTES_CLIP], so no note ran under it on the staff, and no further. The knob, its shadow and the badge kept
     * clear of the clef while it stood on the staff (`KNOB_LIFT`, `knobClefAir`, gone at stage 5 of the redesign).
     */
    const val KNOB_DRUM = 26f
    const val KNOB_DRUM_SHIFT = 4f
    const val KNOB_BADGE = 29f
    const val KNOB_BADGE_EDGE = 2.25f
    const val KNOB_BADGE_ANIMAL = 19f
    const val KNOB_BADGE_OVERHANG = 3f

    /**
     * The knob's animal while the tune runs (since the evening of 2026-11-04, the user's pick "A"
     * from a moving true-size mockup; it walked the marks row before): it leaves the knob and walks
     * the staff near the knob's height (the knob's middle until the knob went up by `KNOB_LIFT`; the
     * animal's line stayed, as its hop must keep inside the box), its middle [ANIMAL_Y] from the top
     * of the staff's box, as the knob does not grow with the running staff, or higher where the staff is drawn smaller
     * ([animalY], since 2026-11-18); [ANIMAL_SIZE] tall at rest
     * scale (the running staff draws it a third bigger). Its hop (8 dp) keeps it inside the box,
     * and it stands over the stems of the notes from f² up, never over a head but c³'s top edge.
     */
    const val ANIMAL_Y = CORNER_BUTTON / 2
    const val ANIMAL_SIZE = 24f

    /** How much of the top note's head the animal may stand over: c³'s 3.1 dp at [RunningStaffScale], and a little more. */
    private const val ANIMAL_COVER = 4f

    /** The animal's hop, `HopDistance` (8 dp): at its top the animal is still inside the box. */
    private const val HOP = 8f

    /**
     * Where the animal's middle walks, from the box's top, with the staff drawn at [scale] (since 2026-11-18, the user's
     * pick "b, higher"): [ANIMAL_Y], unless there it would stand over more than [ANIMAL_COVER] of the top note's head,
     * which happens on a staff drawn smaller (a tune above c³, a phone on its side): then as high as its hop keeps it
     * inside the box. The highest note a box holds, with its room, stands where c³ does.
     */
    fun animalY(scale: Float): Float {
        val half = ANIMAL_SIZE * scale / 2
        val headTop = (yOf(C3_PLACE) - HEAD_RY - 0.25f - HEAD_AIR) * scale // the head's tilt adds 0.25 to its half height
        return if (ANIMAL_Y + half - headTop <= ANIMAL_COVER) ANIMAL_Y else half + HOP
    }

    /** Where the first step starts; the notes scroll in from [NOTES_CLIP] (so the ring of before was never cut). */
    const val NOTES_START = 62f
    const val NOTES_CLIP = 57f
    const val NOTES_END_PADDING = 4f

    /**
     * The time signature's figures: centered at this x, each across two spaces of the staff. Halfway between the clef's
     * right edge and the notes' row (47.8; 50 for a day, where a note scrolled to the row's left edge sat 0.2 dp from the
     * 4; 48 before 2026-11-24), so the widest figure has 2.3 dp of air each side.
     */
    const val SIGNATURE_X = (CLEF_RIGHT + NOTES_CLIP) / 2
    const val SIGNATURE_TOP_Y = TOP_LINE_Y + LINE_GAP
    const val SIGNATURE_BOTTOM_Y = TOP_LINE_Y + LINE_GAP * 3
    const val SIGNATURE_SIZE = 24f

    /** A figure's middle stands on the space between its two lines: its baseline this share of its size below the middle. */
    const val SIGNATURE_DROP_SHARE = 0.35f

    /**
     * Half the widest single figure's ink at [SIGNATURE_SIZE] (Nunito Bold, measured: centered at 50 its ink ended at
     * 56.8): the figures keep left of [NOTES_CLIP]. A two-figure signature (12/8) reaches about 4 dp under the notes'
     * row and cannot move left without meeting the clef: a known case.
     */
    const val SIGNATURE_FIGURE_HALF = 0.285f * SIGNATURE_SIZE

    /**
     * The room a sign takes before a note's head (since 2026-11-16, sharps and flats): a step with a sign
     * ([LineMark.Step.sign], ♯ ♭ or ♮) is this much wider, everything in it after the sign moved right by it, so the sign
     * never touches the note before. The sign's center stands [SIGN_X] left of its head's center, [SIGN_HALF_WIDTH] either side.
     */
    const val ACCIDENTAL_ROOM = 10f
    const val SIGN_X = 17f
    const val SIGN_HALF_WIDTH = 5.5f

    /**
     * The key signature (since stage 2, spec `2026-11-26-musicxml-tunes-in-design.md`, "The staff"): between the clef and
     * the time figures, as a book prints it, each sign [KEY_SIGN_ROOM] wide, a note's sign's room ([ACCIDENTAL_ROOM]).
     * The time figures and the notes' row stand right of it by its room ([keyRoom]); nothing else moves, and with no key
     * signature every number here stands.
     */
    const val KEY_SIGN_ROOM = ACCIDENTAL_ROOM

    /** How much wider the staff's left part is for [key]'s signs: a sign's room each, 30 dp for three. */
    fun keyRoom(key: KeySignature): Float = key.letters.size * KEY_SIGN_ROOM

    /** Where the first step starts under [key]: [NOTES_START] and the signature's room. */
    fun notesStart(key: KeySignature): Float = NOTES_START + keyRoom(key)

    /** Where the notes' row is clipped under [key]: [NOTES_CLIP] and the signature's room. */
    fun notesClip(key: KeySignature): Float = NOTES_CLIP + keyRoom(key)

    /** Where the time figures stand under [key]: [SIGNATURE_X] and the signature's room. */
    fun signatureX(key: KeySignature): Float = SIGNATURE_X + keyRoom(key)

    /** One sign of a key signature: centered at [x], on the staff's [place] (0 = c¹, as a pitch's), a [sign]. */
    data class KeySign(val x: Float, val place: Int, val sign: Accidental)

    /**
     * [key]'s signs in the order they are written, each in its room after the clef: where they stand, on which lines
     * and spaces, is `KeySignaturePlaces` (`ui/common`, shared with the notes tab's scales game since 2026-12-03).
     */
    fun keySigns(key: KeySignature): List<KeySign> =
        KeySignaturePlaces.of(key).mapIndexed { index, placed -> KeySign(CLEF_RIGHT + KEY_SIGN_ROOM * (index + 0.5f), placed.place, placed.sign) }

    /**
     * The room after the last step: [NOTES_END_PADDING], and while the tune runs also what the arrow beside a live bubble
     * ([PITCH_ARROW_X]) reaches past a one-beat step, so on the last note of a long tune it is not cut at the row's end.
     */
    fun endPadding(running: Boolean, writing: Boolean = false): Float =
        NOTES_END_PADDING + (if (running) maxOf(0f, BEAT_WIDTH / 2 + PITCH_ARROW_X + PITCH_ARROW_SIZE / 2 - BEAT_WIDTH) else 0f) +
            if (writing) CARET_END_ROOM else 0f

    // ---- The writing staff's caret (since 2026-12-12, the user's pick C; spec `2026-12-12-flute-writing-caret-and-length-round-design.md`) ----

    /** The caret's width: a bar with round ends, in Listen to me's blue (`FluteColors.caret`). */
    const val CARET_WIDTH = 3f

    /**
     * The writing staff's room after its last mark, beside [NOTES_END_PADDING], whatever the caret ([endPadding]): the caret at
     * the end stands in it, so nothing moves for it. The drawing's 9 dp of air after a bar line came and went with each tap and
     * slid the steps after it under the child's finger (the plan's review, 2026-12-12): the caret is drawn over the row instead.
     */
    const val CARET_END_ROOM = 14f

    /** How far past the last mark the caret at the end stands: [CARET_END_X] after a step, [CARET_END_X_AFTER_BAR] after a bar line. */
    const val CARET_END_X = 4f
    const val CARET_END_X_AFTER_BAR = 6f

    /**
     * Where in [marks] the caret at [caret] (a place between the line's steps, 0 to their count) stands: before the mark at the
     * returned position, after the mark of step or breath `caret - 1` and a bar line right after it; [marks]' size at the end.
     */
    fun caretCut(marks: List<LineMark>, caret: Int): Int {
        if (caret <= 0) return 0
        val after = markOf(marks, caret - 1)
        if (after < 0) return marks.size
        val cut = after + 1
        return if (cut < marks.size && marks[cut] == LineMark.BarLine) cut + 1 else cut
    }

    /**
     * The mark the count-in's stones lead to (since 2026-12-16): with a lead-in of [leadIn] stones and Play or Listen to me of
     * a chosen part from line step [leadStep], that step's mark in [marks], before which the stones stand over the steps before it; else 0,
     * the row's first mark, where the whole tune's stand. Above 0 the steps before it are veiled while the animal is on a stone
     * (`PartVeil`, the flute's row and the piano's lines alike).
     */
    fun leadMark(marks: List<LineMark>, leadIn: Int, leadStep: Int): Int =
        if (leadIn > 0 && leadStep > 0) markOf(marks, leadStep).coerceAtLeast(0) else 0

    /** Where in [marks] step or breath [index] of the line stands; -1 for none. */
    fun markOf(marks: List<LineMark>, index: Int): Int =
        marks.indexOfFirst { it is LineMark.Step && it.index == index || it is LineMark.Breath && it.index == index }

    /**
     * The caret's x along the row, in dp at rest from its first mark ([starts]: where each mark starts, one more than the
     * marks), for the place [cut] ([caretCut]): on a bar line just before it inside the tune, that bar line's own x, the caret
     * drawn over it (wider and longer, so it covers the ink one and shows it as it blinks off); else the boundary before the
     * mark at [cut]; at the end [CARET_END_X] past the last mark, [CARET_END_X_AFTER_BAR] when that is a bar line.
     */
    fun caretX(marks: List<LineMark>, starts: List<Float>, cut: Int): Float = when {
        cut >= marks.size -> starts[marks.size] + if (marks.lastOrNull() == LineMark.BarLine) CARET_END_X_AFTER_BAR else CARET_END_X
        cut > 0 && marks[cut - 1] == LineMark.BarLine -> starts[cut - 1] + BAR_SLOT / 2
        else -> starts[cut]
    }

    /**
     * Which of [marks] (the line [items]') the writing staff stands at its left edge when it moves: while step [litIndex] is
     * held, the last note before it (`StaffLine.anchor`, as before); with the [caret] inside the line, the last note before the
     * step or breath before it, so that one and the caret after it stand second (that one itself when no note comes before
     * it); at the line's start its first mark; with the caret at the end, or a step chosen ([caret] null), the line's end, as
     * before (since 2026-12-12). A breath is found by its own mark: `StaffLine.anchor` knows steps only, and gave the line's
     * end for one (the stage gate's review of 2026-12-13).
     */
    fun writingAnchor(marks: List<LineMark>, items: List<LineItem>, litIndex: Int?, caret: Int?): Int = when {
        litIndex != null -> StaffLine.anchor(marks, items, litIndex)
        caret == null || caret >= items.size -> marks.lastIndex
        caret <= 0 -> 0
        else -> {
            val before = markOf(marks, caret - 1)
            if (before < 0) marks.lastIndex
            else (before - 1 downTo 0).firstOrNull { (marks[it] as? LineMark.Step)?.let { step -> items[step.index] is Sounding } == true } ?: before
        }
    }

    /** A held step on the writing staff, in dp on screen from the row's left edge: its [start], its last [head], and whether it is the line's [last]. */
    data class HeldPlace(val start: Float, val head: Float, val last: Boolean)

    /** What the writing staff does once a key or 🧽 has written ([writingMove]). */
    sealed interface WritingMove {
        /** It stays where it is. */
        data object Stay : WritingMove

        /** It goes to its anchor ([writingAnchor]), as the writing staff followed its end before. */
        data object ToAnchor : WritingMove

        /** It scrolls on [by] dp on screen, for a held step's head, or a tapped caret ([tapMove]), to stand in the row. */
        data class On(val by: Float) : WritingMove
    }

    /**
     * Where the writing staff goes once the tune changed, all in dp on screen from the left edge of a row [row] wide drawn at
     * [scale] (since 2026-12-12, spec "The staff's place"): with a step [held] in the line's middle and on the row, on only as
     * far as its head needs to stay in the row with half the knob's box after it ([followScroll]'s room), never back as its
     * length goes round, and never to the anchor, which would move the steps before it on every key; held at the line's end,
     * to the anchor as before (the row's end stops it there); else to the anchor only when the [caret] or the start of the
     * step before it ([before], null at the line's start) has left the row, so a held 🧽 walking back keeps the step it takes
     * next in view. A tap changes no tune: where it moves the staff is [tapMove]'s.
     */
    fun writingMove(row: Float, caret: Float, before: Float?, held: HeldPlace? = null, scale: Float): WritingMove {
        if (held != null) {
            if (held.last) return WritingMove.ToAnchor
            if (held.start in 0f..row) {
                val past = held.head + CORNER_BUTTON / 2 - row
                return if (past > 0f) WritingMove.On(past) else WritingMove.Stay
            }
        }
        val half = CARET_WIDTH / 2 * scale
        val inRow = caret <= row - half && (before ?: (caret - half)) >= 0f
        return if (inRow) WritingMove.Stay else WritingMove.ToAnchor
    }

    /**
     * Where the writing staff goes once a tap has put the caret at [caret] (dp on screen from the left edge of a row [row] wide
     * drawn at [scale]; since 2026-12-15, the user: "it should behave exactly same as text editors, user can scroll and leave
     * caret outside of viewport, but if user tap caret should be there"): nowhere while the whole bar is on the row; past the
     * right edge by less than a row (a step cut at the edge), on only until the bar is on the row, [TAP_EDGE_AIR] in, as a
     * text editor scrolls, so the step moves by little more than its hidden part and a second tap at the same spot lands on it
     * again, but for a tap within half the caret and that air of the edge (2.5 dp × [scale]), or, on a step that ends a bar,
     * whose caret stands on the bar line half a [BAR_SLOT] past its end, within 7.5 dp × [scale], where it lands on the bar
     * line's slot, whose tap is the step's too (`FluteViewModel.onBarTapped`); further, or cut at or past the left
     * edge (the clef's tap, the card's with the end far on), to the anchor ([writingAnchor]: the start, the end). A drag still
     * leaves the caret where it is. The move is made at once (`TuneStaff.kt`'s `WritingRowPlace`): a row still scrolling
     * takes a quick second tap for itself. (Until 2026-12-19 a caret under half its width inside the left edge went "on" by
     * less than nothing, back by almost the row's width, and landed at the right edge.)
     */
    fun tapMove(row: Float, caret: Float, scale: Float): WritingMove {
        val half = CARET_WIDTH / 2 * scale
        if (caret - half >= 0f && caret + half <= row) return WritingMove.Stay
        if (caret - half < 0f) return WritingMove.ToAnchor
        val past = caret + half + TAP_EDGE_AIR * scale - row
        return if (past < row) WritingMove.On(past) else WritingMove.ToAnchor
    }

    /**
     * The air a tapped caret brought on from past the right edge keeps from it ([tapMove]): 1 dp. Standing it the end room's
     * 14 dp in moved a quarter cut at the edge so far that a second tap at the same spot found the next step and not the
     * quarter (seen on 2026-12-15, tapping a cut quarter twice at the edge).
     */
    const val TAP_EDGE_AIR = 1f

    /** Space per beat, as the canvas drew it; an eighth gets a quarter's, as half of it would crowd the heads. */
    const val BEAT_WIDTH = 29f

    /**
     * A drawn value's room: a beat's ([BEAT_WIDTH]) per quarter, never less than a beat, and a dotted value never less than
     * [DOTTED_ROOM], so its dot keeps clear of what follows (the final review of 2026-11-25: a dotted eighth's dot ran
     * into a bar line after it and into the next note's sharp).
     */
    fun slotWidth(length: NoteValue): Float =
        maxOf(BEAT_WIDTH * (length.duration / Duration.SIXTEENTH) / 4f, BEAT_WIDTH, if (length.dotted) DOTTED_ROOM else 0f)


    /** A bar line's room, the line in its middle. */
    const val BAR_SLOT = 10f
    const val BAR_LINE_WIDTH = 2f

    /** A breath's room: no time, but enough that its face clears the stems and heads either side. */
    const val BREATH_SLOT = 18f

    /** The room one piece of a step takes: its length's, or a bar line's inside a tied note. */
    fun partWidth(part: StepPart): Float = when (part) {
        is StepPart.Length -> slotWidth(part.length)
        LineMark.BarLine -> BAR_SLOT
    }

    /**
     * How far under its head's center a sign's ink reaches: the font's sharp at [SIGN_SHARE] hangs 15.03 under its line,
     * the natural 14.5 (12 when the signs were drawn by hand, until 2026-11-24), and a little air.
     */
    const val SIGN_BELOW = 15.5f

    /** The air a slur keeps under a sign's foot (a head's is [SLUR_CLEAR]): less, so a slur onto a sign does not sag. */
    const val SIGN_SLUR_AIR = 1.5f

    /** The room before [mark]'s first head: [ACCIDENTAL_ROOM] when it carries a sign, else none. */
    fun signRoom(mark: LineMark.Step): Float = if (mark.sign != null) ACCIDENTAL_ROOM else 0f

    /**
     * The room before [mark]'s first head: its sign's ([signRoom]) and the room its name asks for where it is wider than the
     * step's own ([LineMark.Step.nameRoom], since 2026-12-17, four more languages, the user's pick B: "Sol⁴" and "cis³" keep
     * their figure). The sign stays beside its head, the name's room stands before both.
     */
    fun headRoom(mark: LineMark.Step): Float = signRoom(mark) + mark.nameRoom

    /**
     * The room one mark of the line takes: a step its pieces' and the room before its first head ([headRoom]), a bar line
     * [BAR_SLOT], a breath [BREATH_SLOT].
     */
    fun markWidth(mark: LineMark): Float = when (mark) {
        is LineMark.Step -> headRoom(mark) + mark.parts.fold(0f) { sum, part -> sum + partWidth(part) }
        is LineMark.Breath -> BREATH_SLOT
        LineMark.BarLine -> BAR_SLOT
    }

    /**
     * Where each of [lineMarks] starts along the row, in dp at rest, as the row lays its items out at [scale] on a screen
     * of [density]: each item is its [markWidth] at [scale] in whole pixels (`Dp.roundToPx`), so these are the running
     * sums of those pixels, back in dp at rest, one more than the marks (the last is the row's end). The layers over the
     * row (the slurs, the beams) stand on them, so a beam meets its stems at any scale (the final review of 2026-11-25:
     * from the sums in dp a beam drifted 4 px off its stems after 8 steps on the running staff, on the user's phone).
     */
    fun itemStarts(lineMarks: List<LineMark>, scale: Float, density: Float): List<Float> {
        val px = scale * density
        return lineMarks.runningFold(0) { sum, mark -> sum + (markWidth(mark) * scale * density).roundToInt() }.map { it / px }
    }

    /**
     * Where the pieces of one step stand, in dp from the step's left: the room before the first head ([headRoom]: its
     * sign's and its name's, none without either), the step's whole [width], each piece's head center ([heads]), the middle of each
     * piece's share of the step's one name pill ([pills], which only the muted arcs under the pills read) and the middle
     * of each bar line inside the step ([bars]).
     */
    class StepLayout(val headRoom: Float, val width: Float, val heads: List<Float>, val pills: List<Float>, val bars: List<Float>)

    /**
     * The layout of [mark]: the one place that knows a sign's and a name's room stand before the first head, makes the first
     * piece's share of the pill as much wider and moves everything after it right. The staff's drawing, the slurs and
     * beams over it and the arcs under its pill all read it, so they cannot part.
     */
    fun layout(mark: LineMark.Step): StepLayout {
        val heads = mutableListOf<Float>()
        val pills = mutableListOf<Float>()
        val bars = mutableListOf<Float>()
        var x = 0f
        var extra = headRoom(mark) // waits for the first piece: its head stands after it, its pill is as much wider
        for (part in mark.parts) {
            when (part) {
                is StepPart.Length -> {
                    heads += x + extra + HEAD_X
                    pills += x + (slotWidth(part.length) + extra) / 2
                    x += extra
                    extra = 0f
                }
                LineMark.BarLine -> bars += x + extra + BAR_SLOT / 2
            }
            x += partWidth(part)
        }
        return StepLayout(headRoom(mark), markWidth(mark), heads, pills, bars)
    }

    /**
     * Where the running animal stands, from the left of a step written as [parts], [at]
     * into it: over the head at its start, then a quarter of a beat's room ([BEAT_WIDTH] / 4) further for each
     * sixteenth, as each beat of a piece has its own room, so on every click it lands on a new place
     * (a half note's second beat 29 dp on, a quarter's second click in 6/8 at the edge of its room),
     * passing over a bar line inside a tied note. An eighth's room is a quarter's but it lasts half a beat: a click
     * lands only on its head, and a sixteenth into it (2026-11-25) is a quarter of the room on. Past the step's end it
     * stays on its last piece's head.
     */
    fun beatX(parts: List<StepPart>, at: Duration): Float {
        var x = 0f
        var left = at
        var lastHead = HEAD_X
        for (part in parts) {
            when (part) {
                LineMark.BarLine -> x += BAR_SLOT
                is StepPart.Length -> {
                    if (left < part.length.duration) return x + HEAD_X + (left / Duration.SIXTEENTH) * BEAT_WIDTH / 4
                    lastHead = x + HEAD_X
                    left -= part.length.duration
                    x += slotWidth(part.length)
                }
            }
        }
        return lastHead
    }

    /**
     * How far past the mark the staff keeps at its left ([anchorStart], dp at rest from the row's first mark) the
     * row must scroll, in dp on screen, for the head a held key grows at [heldX] (the same measure) to stand inside a
     * row [rowWidth] dp wide drawn at [scale], with half the knob's box ([CORNER_BUTTON]) of room after it; 0 when it
     * is in view already. The writing staff's alone since 2026-11-28: while the tune runs the animal has its own place
     * in the row ([runKept]). (From 2026-11-13 it kept the walking animal in the row: a whole note's last beat after a
     * whole note lay past a phone's edge.)
     */
    fun followScroll(anchorStart: Float, heldX: Float, rowWidth: Float, scale: Float): Float {
        val middle = (NOTES_START - NOTES_CLIP) * scale + (heldX - anchorStart) * scale
        return maxOf(0f, middle + CORNER_BUTTON / 2 - rowWidth)
    }

    // ---- While the tune runs (since 2026-11-28): the animal keeps the row's second place and the staff comes to it ----

    /**
     * What the staff keeps at the start of its first place while the tune runs, in a run and in Play, in dp at rest
     * from the row's first mark: a beat's room before the animal's own place ([animalX], the same measure; negative on
     * a stone of a lead-in of [leadIn]), so the animal stands at the second place ([RUN_PLACE]) on every click and the
     * staff slides to it: a quarter note just played is whole at the first place with what it earned, and of a longer
     * one its last beat's room (its name and its mark go along to it, [stuck]). Never before the row's start: on the
     * first stone, or the first note with no lead-in, the animal is at the first place and steps to the second. The
     * row stops at its end, and there the animal walks on over the last notes.
     *
     * [between]: the room of what stands between the animal's place and the beat's room before it (a bar line, a
     * breath, the note's own sign). The row shows [NOTES_START] - [NOTES_CLIP] before its first place, which takes the
     * first 5 dp of it; by what is over the staff keeps that much more, so the beat before is still whole in the row
     * (the user's rule of 2026-11-04, "last played tone (success or fail) should be visible") and the animal stands
     * that little further on for the click: 5 dp past a bar line.
     *
     * Since 2026-11-28, the child's report ("hard to follow animal, it moves erratic notes in mid tune") and the user's
     * rule ("smooth scroll keeping on screen previous tone and current tone on 2nd place, if previous tone is very
     * long, it should show end"). Until then the staff kept the note before the lit one (`StaffLine.anchor`, still the
     * writing staff's): it stood still along a long note while the animal walked on, then slid a whole note at once
     * while the animal leapt back. The count-in's stones had this rule from the start (`leadKept`, now this).
     *
     * [origin] (since 2026-12-16, a chosen part's count-in, [stoneX]): where the stones lead, in the same measure; the staff
     * never keeps less than the first stone's room before it, [leadIn] beats', so on the first stone the animal is at the
     * first place, as at the tune's start. 0 with no part: today's floor, the row's start.
     */
    fun runKept(animalX: Float, leadIn: Int, between: Float = 0f, origin: Float = 0f): Float =
        maxOf(origin - leadIn * BEAT_WIDTH, animalX - RUN_PLACE - maxOf(0f, between - (NOTES_START - NOTES_CLIP)))

    /**
     * How much of a lit head is left on a running staff, 0 to 1, with its middle at [headX] in a step whose start has
     * [slid] out past the start of the row's first place (both in dp at rest): all of it while the middle is in the first
     * place or after, less as it slides on, none half a beat's room out, where the head itself has just gone under the
     * row's edge. At none the lit head is not drawn (`drawStep`): a whole note's head is a dp wider than the row's cut
     * allows, and stood there as a sliver in its letter's color. Until 2026-12-12 its yellow ring faded by this too (5 dp
     * of the ring, a disc before, stood at the row's edge on the third beat of every long note); the rectangle behind the
     * step is cut at the row's edge with the step, as its name is.
     */
    fun litShare(headX: Float, slid: Float): Float = ((headX - slid) / HEAD_X + 1f).coerceIn(0f, 1f)

    /**
     * Which mark's room [x] lies in, in dp at rest from the row's first mark ([starts]: where each mark starts, one
     * more than the marks): the first mark's for a place in the lead-in before it, the last's past the row's end.
     */
    fun markAt(starts: List<Float>, x: Float): Int = starts.indexOfLast { it <= x }.coerceIn(0, maxOf(0, starts.size - 2))

    /**
     * The step or breath a finger holds, for choosing a part (since 2026-12-15, spec `2026-12-15-flute-play-a-part-design.md`,
     * "Choosing it"): the line index of the step or breath of [lineMarks] whose room holds [x], in dp at rest from the row's
     * first mark ([starts]: the row's own, one more than the marks, as [itemStarts] gives them); on a bar line the step before
     * it; past the row's end its last step; before the first mark (the clef, the row's start padding) none.
     */
    fun stepAt(lineMarks: List<LineMark>, starts: List<Float>, x: Float): Int? {
        if (lineMarks.isEmpty() || x < starts[0]) return null
        return (markAt(starts, x) downTo 0).firstNotNullOfOrNull {
            when (val mark = lineMarks[it]) {
                is LineMark.Step -> mark.index
                is LineMark.Breath -> mark.index
                LineMark.BarLine -> null
            }
        }
    }

    /**
     * How far right of their own place a step's name and its mark stand, in dp at rest, when the step's start has
     * [slid] that far out past the start of the row's first place (0 or less: it has not): they go along, so a long
     * note that is sliding out shows its name, and what it earned, in the part of it still in view, up to its last
     * beat's room (the user, 2026-11-28: "if previous tone is very long, it should show end with notes number"), and
     * then go out with it. A step a beat long has nowhere to go, and slides out as it is. The name keeps half a beat's
     * room ([HEAD_X]) clear of a bar line through its pill: where it would stand on one it stands in the beat's room
     * after it.
     */
    fun stuck(layout: StepLayout, slid: Float): Float {
        val room = BEAT_WIDTH + layout.headRoom
        val most = layout.width - room
        if (slid <= 0f || most <= 0f) return 0f
        var x = minOf(slid, most)
        for (bar in layout.bars) {
            val after = bar + BAR_SLOT / 2 + HEAD_X - room / 2 // the name in the beat's room after the bar line
            if (x + room / 2 > bar - HEAD_X && x < after) x = after
        }
        return minOf(x, most)
    }

    // ---- The lead-in of a run on the beat (since 2026-11-28): a stone a click before the tune ----

    /** A stone of the lead-in: a flat oval the animal lands on, [STONE_GAP] under the animal's box. */
    const val STONE_WIDTH = 17f
    const val STONE_HEIGHT = 6f
    const val STONE_GAP = 1.5f

    /**
     * The breath's face beside the animal on the lead-in's last stone: its size, and its middle from the animal's
     * ([BREATH_DX] right, [BREATH_DY] up), so its top stays within 3 dp of the box's top at every scale the staff runs at.
     */
    const val BREATH_SIZE = 16f
    const val BREATH_DX = 20.5f
    const val BREATH_DY = -12f

    /**
     * The lead-in's room before the row's first mark, the row's start padding: a beat's ([BEAT_WIDTH]) a stone, in every time
     * signature. With a chosen part (since 2026-12-16) the stones stand before its first step, [origin] dp at rest from the
     * row's first mark, over the steps before it ([stoneX]), so the room is only what those steps lack: none for a part well
     * into the tune. At [origin] 0, the tune's start, the whole lead-in's.
     */
    fun leadRoom(leadIn: Int, origin: Float = 0f): Float = maxOf(0f, leadIn * BEAT_WIDTH - origin)

    /**
     * The middle of stone [stone] of [leadIn] (the first is 0) along the row, in dp at rest from the row's first mark:
     * before the step the stones lead to, which starts at [origin] (0, the tune's first step; a chosen part's first step
     * since 2026-12-16, spec `2026-12-15-flute-play-a-part-design.md`, call 5), where a quarter note's head would stand in
     * the stone's room, so the last stone is a beat's room before that step and every hop of the lead-in is as long as one
     * between two quarter notes. Negative where the stones stand in the row's start padding ([leadRoom]); a part's stand
     * over the steps before it as far as those reach.
     */
    fun stoneX(stone: Int, leadIn: Int, origin: Float = 0f): Float = origin + (stone - leadIn) * BEAT_WIDTH + HEAD_X

    /** A stone's top from the box's top, in dp on screen, with the staff drawn at [scale]: at the animal's feet ([animalY]). */
    fun stoneTop(scale: Float): Float = animalY(scale) + (ANIMAL_SIZE / 2 + STONE_GAP) * scale

    /**
     * A running row's end room, in dp on screen: [endPadding]'s, and with a lead-in of [leadIn] stones as much as lets
     * the row scroll the lead-in out whole (a `LazyRow` stops at its end): what a tune [tuneWidth] wide at rest leaves
     * of a row [rowWidth] wide on screen, so a tune that fitted the row ends with its first step at its usual place and
     * no further, and a longer tune scrolls as before. Before the row is measured ([rowWidth] 0), [endPadding]'s. A chosen
     * part's Play (since 2026-12-16) has the same: the tune counted from its start, wherever the stones lead, so the row scrolls
     * past the part's end only as far as at a tune's end (the spec), and where it cannot bring a part near the end to the first
     * place the animal walks, as over a tune's last notes; then a Play that ends, or a Stop, leaves the steps where they stood.
     */
    fun runEndRoom(leadIn: Int, rowWidth: Float, tuneWidth: Float, scale: Float): Float {
        val today = endPadding(running = true) * scale
        if (leadIn == 0 || rowWidth <= 0f) return today
        return maxOf(today, rowWidth - (NOTES_START - NOTES_CLIP + tuneWidth) * scale)
    }

    /** A note head's center from the start of its slot. */
    const val HEAD_X = 14.5f

    /**
     * Where the animal stands while the tune runs ([runKept]), from the start of the row's first place, in dp at rest:
     * over the head a quarter note at the second place has, a beat's room ([BEAT_WIDTH]) after the first.
     */
    const val RUN_PLACE = BEAT_WIDTH + HEAD_X

    /**
     * A head's half sizes, the music font's at its share (since 2026-11-24): a black or half head 19.1 x 16.2 dp at
     * [HEAD_SHARE], the size of the tilted oval drawn before, so the animal, the slurs, the ties and the ledger lines
     * keep their numbers; a whole head at [WHOLE_SHARE], today's width. Every head, filled or open, is the font's
     * symbol in the staff's ink with nothing round it and nothing in an open one's hollow (since 2026-11-30; in its
     * note's color for two days before; `StaffDrawing`).
     */
    const val HEAD_RX = MusicSymbols.NOTE_WIDTH * LINE_GAP * HEAD_SHARE / 2
    const val HEAD_RY = MusicSymbols.NOTE_HALF_HEIGHT * LINE_GAP * HEAD_SHARE
    const val WHOLE_RX = MusicSymbols.WHOLE_WIDTH * LINE_GAP * WHOLE_SHARE / 2
    const val WHOLE_RY = MusicSymbols.NOTE_HALF_HEIGHT * LINE_GAP * WHOLE_SHARE

    /**
     * The air the rules keep round a head, over its half sizes: the width of the ink edge a filled head had until
     * 2026-11-28, kept when the edge went, so the animal's line and the other numbers tuned with it stand.
     */
    const val HEAD_AIR = 1.25f

    /** The stem, always up on the right of the head, in the staff's ink as the head is: from inside the head to [STEM_REACH] above its center. */
    const val STEM_WIDTH = 2f
    const val STEM_X = HEAD_RX - STEM_WIDTH / 2
    const val STEM_START = 1f
    const val STEM_REACH = 50f

    /** How far right of its head's center an eighth's flag reaches: from its stem's left edge, the font's flag at its share. */
    const val FLAG_RIGHT = STEM_X - STEM_WIDTH / 2 + MusicSymbols.FLAG_WIDTH * LINE_GAP * FLAG_SHARE

    /** How far right of its head's center a sixteenth's flags reach (since 2026-11-25), as [FLAG_RIGHT]. */
    const val FLAG_SIXTEENTH_RIGHT = STEM_X - STEM_WIDTH / 2 + MusicSymbols.FLAG_SIXTEENTH_WIDTH * LINE_GAP * FLAG_SHARE

    /**
     * The beam joining eighths, and since the sixteenths of the same day every note piece shorter than a quarter
     * (the user's pick "3"; spec `2026-11-25-held-note-over-bar-design.md`):
     * hanging [BEAM_THICKNESS] down from its line through the stems' tops, about half a staff space as in the render the
     * user picked, and slanting at most [BEAM_MAX_SLANT] from end to end ([beamLine]).
     */
    const val BEAM_THICKNESS = 8f
    const val BEAM_MAX_SLANT = LINE_GAP

    /**
     * The second beam over sixteenths (since 2026-11-25, spec `2026-11-25-flute-sixteenths-design.md`): it hangs under the
     * first, [BEAM_GAP] below it (Bravura's own spacing between beams, `engravingDefaults.beamSpacing`, a quarter of a staff
     * space), along the same line ([secondBeamTop]); a lone sixteenth's hook is [BEAM_HOOK] long, one head wide.
     */
    const val BEAM_GAP = 0.25f * LINE_GAP
    const val BEAM_HOOK = 2 * HEAD_RX

    /** The second beam's top edge at [x], under the first beam's [line]. */
    fun secondBeamTop(line: BeamLine, x: Float): Float = line.yAt(x) + BEAM_THICKNESS + BEAM_GAP

    /** A beam's top edge, from ([x0], [y0]) at its first stem to ([x1], [y1]) at its last, in dp. */
    data class BeamLine(val x0: Float, val y0: Float, val x1: Float, val y1: Float) {
        fun yAt(x: Float): Float = if (x1 == x0) y0 else y0 + (y1 - y0) * (x - x0) / (x1 - x0)
    }

    /**
     * The beam over [stems] (each stem's x and today's top, [STEM_REACH] over its head, left to right, two or more), as a
     * book lays it: through the higher end's top, slanting toward the other end as its notes do but by at most
     * [BEAM_MAX_SLANT]; flat at the group's highest top where a stem between would otherwise stand above it. So the
     * group's highest note keeps today's stem, every other stem grows up to the beam, and nothing reaches higher than
     * today's stems do (the room over the staff, [OVERFLOW_TOP], holds).
     */
    fun beamLine(stems: List<Pair<Float, Float>>): BeamLine {
        val (x0, top0) = stems.first()
        val (x1, top1) = stems.last()
        val slant = (top1 - top0).coerceIn(-BEAM_MAX_SLANT, BEAM_MAX_SLANT)
        val sloped = if (top0 <= top1) BeamLine(x0, top0, x1, top0 + slant) else BeamLine(x0, top1 - slant, x1, top1)
        if (stems.all { (x, top) -> top >= sloped.yAt(x) - 0.001f }) return sloped
        val highest = stems.minOf { it.second }
        return BeamLine(x0, highest, x1, highest)
    }

    /** Half the length of a ledger line. */
    const val LEDGER_HALF = 14.5f

    /**
     * How far left of its head's center a ledger line reaches: [LEDGER_HALF], or beside a sign a dp short of the sign's
     * right edge, just past the head (the final review of 2026-11-16: it ran 3 dp into C♯4's sharp).
     */
    fun ledgerLeft(signed: Boolean): Float = if (signed) SIGN_X - SIGN_HALF_WIDTH - LEDGER_SIGN_AIR else LEDGER_HALF
    private const val LEDGER_SIGN_AIR = 1f

    /** A dotted half's dot, right of the head. */
    const val DOT_X = 16.5f
    const val DOT_RADIUS = MusicSymbols.DOT_WIDTH * LINE_GAP * DOT_SHARE / 2

    /**
     * A dotted value's least room ([slotWidth]): to its dot's right edge, and 2.5 dp on (4.6 dp then stay to a sharp on
     * the next note; the final review of 2026-11-25).
     */
    const val DOTTED_ROOM = HEAD_X + DOT_X + DOT_RADIUS + 2.5f

    /**
     * The yellow rectangle behind the current step, the playing, the animal's, the chosen or the held one, and its name
     * (since 2026-12-12, the user's pick A from the app's pictures: "I would like rather to create yellow rectangle that will
     * at same time higlight note in notes lines and note name ... in background so it does not overlap adjundant note
     * names"). It took the place of the yellow ring round the step's heads (2026-11-28 to 2026-12-12; a disc before) and of
     * the band behind a held step alone. It fills the step's own room, so it stops where the next name's room starts, and
     * the lit step stands under its neighbors; it reaches [LIT_AIR] over a head higher than [BAND_TOP] and, with no names
     * row, under one lower than the staff, as far as the ring did, so every room kept for the ring holds it.
     */
    const val LIT_AIR = 16f

    /** How far the rectangle reaches past the staff's top line, and with no names row past its bottom line. */
    const val BAND_AIR = 6f
    const val BAND_TOP = TOP_LINE_Y - BAND_AIR
    const val BAND_BOTTOM = NAMES_TOP + PILL_HEIGHT + 6f

    /** Its corners, as square as a name pill's. */
    const val BAND_RADIUS = PILL_RADIUS

    /**
     * The rectangle's top: just over the top line ([BAND_TOP]), or [LIT_AIR] over the head at [headY] where that is higher
     * (a note over the staff; a chosen breath's face). A rest, with no head, [headY] null.
     */
    fun litTop(headY: Float?): Float = if (headY == null) BAND_TOP else minOf(BAND_TOP, headY - LIT_AIR)

    /**
     * The names row's middle, unscaled, from the top of a flute part [needed] high over the staff, its names [under] lower
     * (since 2026-12-17): [TuneStaff] puts its pills half a [PILL_HEIGHT] over it, and the first screen's 🗑️ stands on it
     * under the clef, where the names row is empty at rest, so the key and the pills never differ.
     */
    fun namesMiddle(needed: Float, under: Float): Float = needed + NAMES_TOP + under + PILL_HEIGHT / 2

    /**
     * The rectangle's foot. With the names row: under the name pills ([BAND_BOTTOM]), [under] lower as the names are, down to
     * the marks row's top, so the marks under the staff and the loudness line stand inside it. With none (a duet on its
     * side): just under the bottom line, or [LIT_AIR] under the head at [headY] where that is lower (c¹), or [BAND_AIR] under
     * the step's own marks under the staff ([marksFoot], `MarkGeometry.marksFoot`) where those are lower, and never past the
     * step's box ([NAMES_TOP] and [under]); not [under] lower, as nothing under the staff moves down with it there but the
     * loudness line, which, as the hairpins, is a line of its own and not the step's (the review of 2026-12-12: a loudness
     * mark anywhere in a tune hung every lit step's yellow 22 dp into the empty room under the staff).
     */
    fun litBottom(headY: Float?, under: Float, namesRow: Boolean, marksFoot: Float? = null): Float =
        if (namesRow) {
            BAND_BOTTOM + under
        } else {
            minOf(maxOf(BOTTOM_LINE_Y + BAND_AIR, (headY ?: 0f) + LIT_AIR, (marksFoot ?: 0f) + BAND_AIR), NAMES_TOP + under)
        }

    /**
     * The first screen's lines to a finger at rest (since 2026-12-17, the user: "edit should be trigger just when user taps
     * notes lines notihing else, now it trigger edit even when user tap around notes lines"), the staff's whole width: from
     * the lit rectangle's top over [tune]'s highest head to its foot under its lowest with no names row ([litTop],
     * [litBottom]: just over the top line and just under the bottom line, or past a head, a breath's face or a mark under the
     * staff there), in the staff's own place (the caller adds the room a high tune is drawn lower by). The air over it, the
     * names' room and the marks row are not the lines.
     */
    fun tapBand(tune: List<LineItem>, under: Float): ClosedFloatingPointRange<Float> {
        fun headY(item: LineItem): Float? = when (item) {
            is Sounding -> yOf(item.pitch.place)
            Breath -> BREATH_FACE_Y
            else -> null
        }
        val top = tune.minOfOrNull { litTop(headY(it)) } ?: litTop(null)
        val foot = tune.maxOfOrNull { litBottom(headY(it), under, namesRow = false, MarkGeometry.marksFoot(it)) }
            ?: litBottom(null, under, namesRow = false)
        return top..foot
    }

    /**
     * The top of the muted arcs under the name pills, [under] lower for the marks under the staff; with no pills drawn
     * ([pills] false: none at rest on the first screen, or no names row), none: the arcs go with the pills.
     */
    fun pillArcTop(under: Float, pills: Boolean): Float? = if (pills) NAMES_TOP + PILL_HEIGHT + PILL_TIE_GAP + under else null

    /** A tie, always under the heads: from [TIE_INSET] inside each head, [TIE_START] below its center, curving to [TIE_CONTROL]. */
    const val TIE_INSET = 4.5f
    const val TIE_START = 11f
    const val TIE_CONTROL = 22f
    const val TIE_WIDTH = 2f

    /** How far under its heads' center a tie's ink reaches: a quadratic dips halfway between its ends and its control point. */
    const val TIE_LOW = (TIE_START + TIE_CONTROL) / 2 + TIE_WIDTH / 2

    /**
     * A slur (since 2026-11-16), always under the heads as the ties are, since every stem points up: its ends
     * [SLUR_END_INSET] inside the end heads' centers and [SLUR_END_DROP] under them, its belly [SLUR_BELLY] and a dp
     * more per [SLUR_BELLY_SPAN] of its length under the line from end to end, deeper where a head or a tie between
     * must be cleared by [SLUR_CLEAR], but never so deep that its middle comes within [SLUR_PILL_AIR] of the name
     * pills (under the lowest notes the pills win over the clearance); drawn as a crescent whose inner curve's control
     * points lie [SLUR_THICKNESS] higher.
     */
    const val SLUR_END_INSET = 1f
    const val SLUR_END_DROP = 9f
    const val SLUR_BELLY = 7f
    const val SLUR_BELLY_SPAN = 40f
    const val SLUR_CLEAR = 4f
    const val SLUR_PILL_AIR = 2f
    const val SLUR_THICKNESS = 3.2f

    /**
     * How far the dashed arc of a join waiting for its next note runs on to the right of the note's head: within the rest
     * of its beat and the row's end padding, since the staff scrolls its newest note to the end (26 dp was cut there).
     */
    const val WAITING_ARC_LENGTH = 16f

    /** A slur's outer curve in dp: a cubic from ([x0], [y0]) through ([c1x], [c1y]) and ([c2x], [c2y]) to ([x1], [y1]). */
    data class SlurCurve(val x0: Float, val y0: Float, val c1x: Float, val c1y: Float, val c2x: Float, val c2y: Float, val x1: Float, val y1: Float)

    /**
     * The slur from the head at [x0] (its center at [headY0]) to the head at [x1] ([headY1]), passing under every
     * (x, lowest y) of [clear]: the heads between its ends and the lowest points of the ties under them. Its control
     * points lie a quarter of the way in from each end, on the line from end to end moved down by the belly, so the
     * curve tilts with notes at different heights. It never comes lower than [floor]: [SLUR_PILL_AIR] over the names, which
     * stand lower by the room under the staff when the tune has marks (since 2026-12-09).
     */
    fun slurCurve(
        x0: Float,
        headY0: Float,
        x1: Float,
        headY1: Float,
        clear: List<Pair<Float, Float>>,
        floor: Float = NAMES_TOP - SLUR_PILL_AIR,
    ): SlurCurve {
        val sx = x0 + SLUR_END_INSET
        val sy = headY0 + SLUR_END_DROP
        val ex = x1 - SLUR_END_INSET
        val ey = headY1 + SLUR_END_DROP
        val span = ex - sx
        var belly = SLUR_BELLY + span / SLUR_BELLY_SPAN
        for ((x, lowest) in clear) {
            val along = ((x - sx) / span).coerceIn(0f, 1f)
            val t = tAlong(along)
            val reach = 3 * t * (1 - t) // how much of the belly the curve has at that point
            if (reach <= 0f) continue
            belly = maxOf(belly, (lowest + SLUR_CLEAR - (sy + (ey - sy) * along)) / reach)
        }
        // Never within the air of the pills anywhere along the curve, a steep one's low end included.
        for (step in 1 until 50) {
            val t = step / 50f
            val chord = sy + (ey - sy) * xShare(t)
            belly = minOf(belly, (floor - chord) / (3 * t * (1 - t)))
        }
        val rise = (ey - sy) / 4
        return SlurCurve(sx, sy, sx + span / 4, sy + rise + belly, ex - span / 4, ey - rise + belly, ex, ey)
    }

    /** The slur's parameter where its x is [along] of the way from end to end (its points' x run 0, 1/4, 3/4, 1): by halving. */
    private fun tAlong(along: Float): Float {
        var lo = 0f
        var hi = 1f
        repeat(30) {
            val t = (lo + hi) / 2
            if (xShare(t) < along) lo = t else hi = t
        }
        return (lo + hi) / 2
    }

    /** How far along from end to end the slur's x is at its parameter [t]: its points' x run 0, 1/4, 3/4, 1. */
    private fun xShare(t: Float): Float {
        val u = 1 - t
        return 3 * u * u * t * 0.25f + 3 * u * t * t * 0.75f + t * t * t
    }

    /** The 😮‍💨 over a breath: where its center sits, and how big. */
    const val BREATH_FACE_Y = TOP_LINE_Y - 14f
    const val BREATH_FACE_SIZE = 14f

    /** The dashed hint on the empty staff, across its middle line. */
    const val HINT_START = NOTES_START + 8f
    const val HINT_END_PADDING = 10f
    const val HINT_HEIGHT = 44f
    const val HINT_TOP = MIDDLE_LINE_Y - HINT_HEIGHT / 2
    const val HINT_RADIUS = 22f

}
