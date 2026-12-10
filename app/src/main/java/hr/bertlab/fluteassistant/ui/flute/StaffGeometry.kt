// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.engrave.LineMark
import hr.bertlab.fluteassistant.domain.engrave.StepPart
import hr.bertlab.fluteassistant.domain.notes.StaffNotes
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.NoteValue
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.tuner.Accidental
import hr.bertlab.fluteassistant.ui.common.KeySignaturePlaces
import hr.bertlab.fluteassistant.ui.common.MusicSymbols
import hr.bertlab.fluteassistant.ui.common.SidewaysGeometry
import hr.bertlab.fluteassistant.ui.common.TabletGeometry
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Where [TuneStaff] draws everything, in dp. The canvas of 2026-11-02 drew the staff with lines
 * 24 apart and the note's letter inside each head; at the user's request (the same evening) the
 * heads lost their letters and every stem points up, the names and lengths going to the line of
 * pills under each note ([NAMES_TOP]), so the staff is drawn at three quarters
 * of the canvas's size ([LINE_GAP] 18, a step 9; chosen while a name bubble briefly sat there) to
 * leave room for that line and for c³'s stem, 87 dp above the top line. Spacing along the
 * staff stays the canvas's 29 dp a beat. c³'s stem may reach [OVERFLOW_TOP] above the box, into
 * the stage's padding, and c¹'s ring and the tie under it [OVERFLOW_BOTTOM] below it, into the gap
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

    /** The staff's height: down to c¹, two steps under the bottom line, and its ring. */
    const val HEIGHT = 175f

    /** How far c³'s stem (and b²'s, a little) may reach above the box: within the stage's 16 dp padding, clear of its 3 dp border. */
    const val OVERFLOW_TOP = 12f

    /** How far c¹'s ring and the tie under it may reach below the box: within the gap above the names. */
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
    const val PILL_RADIUS = 13f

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

    /** The room c⁴ needs over the box, which holds notes up to c³ (since 2026-11-18): seven steps, from c³'s place (14) to c⁴'s (21). */
    const val HIGH_ROOM = 63f

    /** c³'s place (c¹ = 0): the highest note the box holds with no room over it. */
    private const val C3_PLACE = 14

    /**
     * The room [tune] needs over the box, in dp at rest: a step ([STEP]) for each place its highest note stands over
     * c³ (a black note counts by its letter's place), [HIGH_ROOM] at c⁴; none with no note above c³. With its room the
     * highest note stands where c³ stands with none. Since 2026-12-09 a fermata over a high stem needs room as a note
     * would ([MarkGeometry.fermataTop]: it may reach [OVERFLOW_TOP] over the box, as c³'s stem does), so a c⁴ with one
     * needs [HIGH_ROOM] and the fermata's reach.
     */
    fun roomOver(tune: List<LineItem>): Float {
        val notes = highestPlace(tune)?.let { ((it - C3_PLACE) * STEP).coerceIn(0f, HIGH_ROOM) } ?: 0f
        val fermata = MarkGeometry.highestFermata(tune)?.let { -OVERFLOW_TOP - it } ?: 0f
        return maxOf(notes, fermata)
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

    /** The running staff's scale upright in Play of a tune with a piano, where the box has the room (since 2026-12-08). */
    const val DUET_SCALE = 1.2f

    /**
     * The scale of the flute's staff upright in Play of a tune with a piano (since 2026-12-08, spec
     * `2026-12-08-flute-piano-design.md`, "Seeing it in Play"), when the tune needs [room] over it and the tab leaves its
     * box [height]: [DUET_SCALE], or less, so a tune above c³ is no taller than one up to c³ (c⁴ at 0.96); less again where
     * [height] is short, but never under the writing size (1, or that, where it is smaller); below it the tab scrolls. The
     * room under the staff ([under], since 2026-12-09) makes the card taller, as while the tune runs.
     */
    fun duetScale(room: Float, height: Float, under: Float = 0f): Float {
        val most = duetCap(room)
        return (height / (TOTAL_HEIGHT + room + under)).coerceIn(minOf(1f, most), most)
    }

    /**
     * The most the flute's staff is drawn beside a piano when the tune needs [room] over it: [DUET_SCALE], or less, so a tune
     * above c³ is no taller than one up to c³ (c⁴ at 0.96). Since 2026-12-10 the first screen's page caps a duet here too
     * ([PageGeometry.scale]).
     */
    fun duetCap(room: Float): Float = minOf(DUET_SCALE, TOTAL_HEIGHT * DUET_SCALE / (TOTAL_HEIGHT + room))

    /**
     * How the staff is drawn in a tab: its [scale], the [room] over it that it is drawn with and, on a phone on its side while
     * the child writes, how far under the card's middle it stands ([drop]) to keep its highest note clear of the toggle;
     * since 2026-12-09 the room [under] it for its marks ([MarkGeometry.under]): the names and marks rows that much lower.
     */
    data class Fit(val scale: Float, val room: Float, val drop: Float = 0f, val under: Float = 0f)

    /**
     * The 🪈 | 🎹 toggle over the writing staff (since stage 2 of the piano, spec `2026-12-08-flute-piano-design.md`, "Writing
     * it (stage 2)"): its top [TOGGLE_TOP] over the staff's box, in the stage's padding, its right edge [TOGGLE_RIGHT] in from
     * the box's, and its shadow's end [TOGGLE_SHADOW_END] under the box's top. Nothing the flute's notes draw comes within
     * [TOGGLE_AIR] of it. Since 2026-12-10 that holds on a phone on its side only, where the box is the card's content and
     * the staff stands lower, or is drawn smaller, to keep clear of it ([fit]); upright the toggle stands on the writing
     * screen's top row, over the box.
     */
    const val TOGGLE_TOP = -10f
    const val TOGGLE_SHADOW_END = 35f
    const val TOGGLE_AIR = 2f
    const val TOGGLE_RIGHT = 6f

    /** How far under the box's top the highest note may reach: the toggle's shadow's end and its air. */
    private const val UNDER_TOGGLE = TOGGLE_SHADOW_END + TOGGLE_AIR

    /**
     * The highest the staff reaches at scale 1: the highest note's stem, ring and ledger lines ([noteExtent]) at the place
     * [top], or its tune's highest fermata's top ([fermataTop], since 2026-12-09), whichever is higher; none with neither.
     */
    private fun reach(top: Int?, fermataTop: Float?): Float? {
        val note = top?.let { noteExtent(it).start }
        return listOfNotNull(note, fermataTop).minOrNull()
    }

    /**
     * How much of the staff below the highest [reach], with [under] of room under it, at scale 1: what has to fit between
     * [UNDER_TOGGLE] and the box's bottom. 143 + 9 a place over c¹ with no room under.
     */
    private fun underReach(reach: Float, under: Float): Float = TOTAL_HEIGHT + under - reach

    /**
     * The largest scale at which a writing staff in a box [box] tall, drawn at its bottom with all the box's room, keeps a
     * highest note at the place [top] (c¹ = 0; a black note by its letter) and a fermata whose top is [fermataTop] clear of
     * the toggle, with [under] of room under the staff (since 2026-12-09): (B - 37) / (143 + rise + 9p), at most 1, and 1
     * with neither. Since 2026-12-10 the limit of the staff on its side alone, with its card's content for [box].
     */
    fun belowToggle(box: Float, top: Int?, under: Float = 0f, fermataTop: Float? = null): Float {
        val reach = reach(top, fermataTop) ?: return 1f
        return minOf(1f, (box - UNDER_TOGGLE) / underReach(reach, under))
    }

    /**
     * How a tune that needs [needed] of room over the staff, whose highest note stands at the place [top] (none: no note),
     * is drawn in a tab [tabHeight] tall. Upright, while the child writes, the staff's box ([uprightBox], the writing
     * screen's 257 at every height since 2026-12-10) never changes, so the keys never move: the tune is drawn at full size while the box has
     * its room, smaller where not, and with all the room the box has (the toggle stood in the box until 2026-12-10, and
     * a tune whose highest note came under it was drawn smaller still). On its side the card's height says how
     * large the staff can be, and a zoomed tab ([zoom] over 1) draws it larger; while the child writes the staff stands lower
     * than the card's middle where the toggle needs that ([drop]), and is drawn smaller only where the card has no room to
     * lower it. While the tune runs there is no toggle, and the staff is drawn with the room it needs.
     *
     * The room [under] the staff for its marks (since 2026-12-09, [MarkGeometry.under]): while the child writes upright the
     * box keeps its height and the staff stands that much higher in it, the names and the book where they were for that
     * scale; while it runs the card grows by it at its bottom; on its side the staff's height counts it. A fermata over the
     * highest note ([fermataTop]) counts toward the toggle.
     */
    fun fit(
        running: Boolean,
        sideways: Boolean,
        zoom: Float,
        tabHeight: Float,
        needed: Float,
        uprightBox: Float,
        top: Int?,
        under: Float = 0f,
        fermataTop: Float? = null,
    ): Fit =
        when {
            !running && sideways -> sidewaysWriting(zoom, tabHeight, needed, top, under, fermataTop)
            !running -> {
                val scale = restingScale(needed + under, uprightBox)
                Fit(scale, uprightBox / scale - TOTAL_HEIGHT - under, under = under)
            }
            sideways -> Fit(SidewaysGeometry.runningStaffScale(tabHeight, TOTAL_HEIGHT + needed + under), needed, under = under)
            else -> Fit(runningScale(needed), needed, under = under)
        }

    /**
     * [fit] on a phone on its side while the child writes: the staff in the middle of the card's content, as before, unless
     * its highest note would come under the toggle; then lower, as far as the card's bottom; then, bottom on the card's,
     * smaller, (inner - 37) / (143 + 9p).
     */
    private fun sidewaysWriting(zoom: Float, tabHeight: Float, needed: Float, top: Int?, under: Float, fermataTop: Float?): Fit {
        val most = minOf(
            if (zoom > 1f) TabletGeometry.sidewaysStaffScale(zoom) else 1f,
            SidewaysGeometry.restingStaffScale(tabHeight, TOTAL_HEIGHT + needed + under),
        )
        val highest = reach(top, fermataTop) ?: return Fit(most, needed, under = under)
        val inner = SidewaysGeometry.innerHeight(tabHeight)
        val scale = minOf(most, belowToggle(inner, top, under, fermataTop))
        val spare = (inner - (TOTAL_HEIGHT + needed + under) * scale) / 2
        val reach = spare + (needed + highest) * scale
        return Fit(scale, needed, drop = (UNDER_TOGGLE - reach).coerceIn(0f, maxOf(0f, spare)), under = under)
    }

    /**
     * Where the writing staff's row of notes is clipped under [key] at [scale] (since stage 2 of the piano): as [notesClip]
     * says, but never further left than [NOTES_CLIP], as a staff drawn smaller would slide under the book and the knob,
     * which keep their size.
     */
    fun writingClip(key: KeySignature, scale: Float): Float = maxOf(notesClip(key) * scale, NOTES_CLIP)

    /**
     * Where the book button's top is on the writing staff (since stage 2 of the piano): as [bookButtonTop], by the names
     * ([under] the staff lower, since 2026-12-09), never over the clef's foot.
     */
    fun writingBookTop(scale: Float, room: Float, under: Float = 0f): Float = maxOf(bookButtonTop(scale, room + under), (CLEF_BOTTOM + room) * scale)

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
     * animal, the slurs, the rings, the knob and the book keep their numbers. The sizes these give are `MusicSymbols`'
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

    /** A dotted half rest's dot, right of the rest's centre, a space up. */
    const val REST_DOT_X = 13.5f

    /** The G line, the second from the bottom: the clef's baseline. */
    const val G_LINE_Y = TOP_LINE_Y + 3 * LINE_GAP

    /** The clef, from the staff's left edge (4 dp in until 2026-11-24: the font's clef is wider). */
    const val CLEF_X = 0f

    /** The clef's foot, its lowest point: the book button stands under it. */
    const val CLEF_BOTTOM = G_LINE_Y + MusicSymbols.CLEF_DROP * LINE_GAP * CLEF_SHARE

    /** The clef's tip, its highest point and the nearest it comes to the speed knob. */
    const val CLEF_TIP_X = CLEF_X + MusicSymbols.CLEF_TOP_X * LINE_GAP * CLEF_SHARE
    const val CLEF_TIP_Y = G_LINE_Y - MusicSymbols.CLEF_RISE * LINE_GAP * CLEF_SHARE

    /** The clef's right edge: the time signature keeps clear of it. */
    const val CLEF_RIGHT = CLEF_X + MusicSymbols.CLEF_WIDTH * LINE_GAP * CLEF_SHARE

    /**
     * The buttons in the staff's left corner (since 2026-11-04): the round speed knob at the top
     * and, under the clef, beside the names row, the open book as a little book with its sweet,
     * [BOOK_BUTTON_HEIGHT] tall. Both are [CORNER_BUTTON] across, the book's page edges included
     * ([NOTES_CLIP] is no less, so no note runs under either), with a [CORNER_SHADOW] shadow.
     */
    const val CORNER_BUTTON = 54f
    const val CORNER_SHADOW = 5f

    /**
     * What stands on the speed knob (since the evening of 2026-11-04, the user's pick "E" from
     * true-size mockups): the tab bar's drum, [KNOB_DRUM] tall, [KNOB_DRUM_SHIFT] up and left of the
     * disc's middle to leave the badge its corner, and the speed's animal, [KNOB_BADGE_ANIMAL] tall,
     * in a round badge [KNOB_BADGE] across with a [KNOB_BADGE_EDGE] edge at the disc's lower right. The
     * badge reaches [KNOB_BADGE_OVERHANG] past the knob's box to the right and below: to
     * [NOTES_CLIP], so no note runs under it, and no further. The knob, its shadow and the badge keep
     * clear of the clef ([KNOB_LIFT], [knobClefAir]).
     */
    const val KNOB_DRUM = 26f
    const val KNOB_DRUM_SHIFT = 4f
    const val KNOB_BADGE = 29f
    const val KNOB_BADGE_EDGE = 2.25f
    const val KNOB_BADGE_ANIMAL = 19f
    const val KNOB_BADGE_OVERHANG = 3f

    /**
     * How far the knob stands above the staff's box, in the stage's padding (since 2026-11-10, the
     * user on their phone: "G clef overlaps with metronome button"). Until then its top was the
     * box's, the rule let the badge touch the clef's tip and nobody counted the knob's shadow, which
     * lay 2.8 dp over the tip. Lifted, the shadow ends 5 dp short of the clef's line and 5 dp of
     * white are left between the knob and the stage's border; nothing on the staff moved.
     */
    const val KNOB_LIFT = 8f

    /**
     * Where the knob's top is, from the top of the staff's box, with the staff drawn at [scale]. A
     * staff drawn smaller than at rest (a tablet on its side) brings the clef's tip up, and the knob,
     * which keeps its size, goes up as far: the staff is centred in a taller card there, so there is
     * room. A staff drawn bigger (a tune running) takes the clef away from it, and the knob stays.
     */
    fun knobTop(scale: Float, room: Float = 0f): Float = -KNOB_LIFT - maxOf(0f, CLEF_TIP_Y - (CLEF_TIP_Y + room) * minOf(scale, 1f))

    /**
     * The air, with the staff drawn at [scale], between the clef's line at its tip and the nearest of
     * the knob's shadow and its badge (the knob's own disc is above its shadow); under zero they overlap.
     */
    fun knobClefAir(scale: Float, room: Float = 0f): Float {
        val top = knobTop(scale, room)
        val tipX = CLEF_TIP_X * scale
        val tipY = (CLEF_TIP_Y + room) * scale
        val knob = CORNER_BUTTON / 2
        val badge = KNOB_BADGE / 2
        val badgeMiddle = CORNER_BUTTON + KNOB_BADGE_OVERHANG - badge
        val toShadow = hypot(tipX - knob, tipY - (top + CORNER_SHADOW + knob)) - knob
        val toBadge = hypot(tipX - badgeMiddle, tipY - (top + badgeMiddle)) - badge
        return minOf(toShadow, toBadge)
    }

    /**
     * The knob's animal while the tune runs (since the evening of 2026-11-04, the user's pick "A"
     * from a moving true-size mockup; it walked the marks row before): it leaves the knob and walks
     * the staff near the knob's height (the knob's middle until the knob went up by [KNOB_LIFT]; the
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

    /** The book button's height: a book stands taller than it is wide, and the cell under the clef has 90 dp of room. */
    const val BOOK_BUTTON_HEIGHT = 64f

    /** Where the book button's top is at [scale] (1 at rest, [RunningStaffScale] while the tune runs): centred on the names' pills. */
    fun bookButtonTop(scale: Float, room: Float = 0f): Float = (NAMES_TOP + room + PILL_HEIGHT / 2) * scale - BOOK_BUTTON_HEIGHT / 2

    /** Where the first step starts; the notes scroll in from [NOTES_CLIP] so a ring is never cut. */
    const val NOTES_START = 62f
    const val NOTES_CLIP = 57f
    const val NOTES_END_PADDING = 4f

    /**
     * The time signature's figures: centred at this x, each across two spaces of the staff. Halfway between the clef's
     * right edge and the notes' row (47.8; 50 for a day, where a note scrolled to the row's left edge sat 0.2 dp from the
     * 4; 48 before 2026-11-24), so the widest figure has 2.3 dp of air each side.
     */
    const val SIGNATURE_X = (CLEF_RIGHT + NOTES_CLIP) / 2
    const val SIGNATURE_TOP_Y = TOP_LINE_Y + LINE_GAP
    const val SIGNATURE_BOTTOM_Y = TOP_LINE_Y + LINE_GAP * 3
    const val SIGNATURE_SIZE = 24f

    /**
     * Half the widest single figure's ink at [SIGNATURE_SIZE] (Nunito Bold, measured: centred at 50 its ink ended at
     * 56.8): the figures keep left of [NOTES_CLIP]. A two-figure signature (12/8) reaches about 4 dp under the notes'
     * row and cannot move left without meeting the clef: a known case.
     */
    const val SIGNATURE_FIGURE_HALF = 0.285f * SIGNATURE_SIZE

    /**
     * The room a sign takes before a note's head (since 2026-11-16, sharps and flats): a step with a sign
     * ([LineMark.Step.sign], ♯ ♭ or ♮) is this much wider, everything in it after the sign moved right by it, so the sign
     * never touches the note before. The sign's centre stands [SIGN_X] left of its head's centre, [SIGN_HALF_WIDTH] either side.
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

    /** One sign of a key signature: centred at [x], on the staff's [place] (0 = c¹, as a pitch's), a [sign]. */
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
    fun endPadding(running: Boolean): Float =
        NOTES_END_PADDING + if (running) maxOf(0f, BEAT_WIDTH / 2 + PITCH_ARROW_X + PITCH_ARROW_SIZE / 2 - BEAT_WIDTH) else 0f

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
     * How far under its head's centre a sign's ink reaches: the font's sharp at [SIGN_SHARE] hangs 15.03 under its line,
     * the natural 14.5 (12 when the signs were drawn by hand, until 2026-11-24), and a little air.
     */
    const val SIGN_BELOW = 15.5f

    /** The air a slur keeps under a sign's foot (a head's is [SLUR_CLEAR]): less, so a slur onto a sign does not sag. */
    const val SIGN_SLUR_AIR = 1.5f

    /** The room before [mark]'s first head: [ACCIDENTAL_ROOM] when it carries a sign, else none. */
    fun signRoom(mark: LineMark.Step): Float = if (mark.sign != null) ACCIDENTAL_ROOM else 0f

    /** The room one mark of the line takes: a step its pieces' and its sign's, a bar line [BAR_SLOT], a breath [BREATH_SLOT]. */
    fun markWidth(mark: LineMark): Float = when (mark) {
        is LineMark.Step -> signRoom(mark) + mark.parts.fold(0f) { sum, part -> sum + partWidth(part) }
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
     * Where the pieces of one step stand, in dp from the step's left: the room its sign takes before the first head
     * ([signRoom], none without a sign), the step's whole [width], each piece's head centre ([heads]), the middle of each
     * piece's share of the step's one name pill ([pills], which only the muted arcs under the pills read) and the middle
     * of each bar line inside the step ([bars]).
     */
    class StepLayout(val signRoom: Float, val width: Float, val heads: List<Float>, val pills: List<Float>, val bars: List<Float>)

    /**
     * The layout of [mark]: the one place that knows a sign's room stands before the first head, makes the first
     * piece's share of the pill as much wider and moves everything after it right. The staff's drawing, the slurs and
     * beams over it and the arcs under its pill all read it, so they cannot part.
     */
    fun layout(mark: LineMark.Step): StepLayout {
        val heads = mutableListOf<Float>()
        val pills = mutableListOf<Float>()
        val bars = mutableListOf<Float>()
        var x = 0f
        var extra = signRoom(mark) // waits for the first piece: its head stands after it, its pill is as much wider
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
        return StepLayout(signRoom(mark), markWidth(mark), heads, pills, bars)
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
     */
    fun runKept(animalX: Float, leadIn: Int, between: Float = 0f): Float =
        maxOf(-leadRoom(leadIn), animalX - RUN_PLACE - maxOf(0f, between - (NOTES_START - NOTES_CLIP)))

    /**
     * How much of its yellow a lit head keeps on a running staff, 0 to 1, with its middle at [headX] in a step whose
     * start has [slid] out past the start of the row's first place (both in dp at rest): all of it while the middle is
     * in the first place or after, less as it slides on, none half a beat's room out, where the head itself has just
     * gone under the row's edge. The yellow, the ring (a disc until later on 2026-11-28), is wider than the head
     * ([LIT_RADIUS]): left whole, 5 dp of the disc stood at the row's edge beside the time figures for a beat, on the third
     * beat of every long note (the emulator's pictures of 2026-11-28). At none the lit head is not drawn either
     * (`drawStep`): a whole note's head is a dp wider than the row's cut allows.
     */
    fun litShare(headX: Float, slid: Float): Float = ((headX - slid) / HEAD_X + 1f).coerceIn(0f, 1f)

    /**
     * Which mark's room [x] lies in, in dp at rest from the row's first mark ([starts]: where each mark starts, one
     * more than the marks): the first mark's for a place in the lead-in before it, the last's past the row's end.
     */
    fun markAt(starts: List<Float>, x: Float): Int = starts.indexOfLast { it <= x }.coerceIn(0, maxOf(0, starts.size - 2))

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
        val room = BEAT_WIDTH + layout.signRoom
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

    /** The lead-in's room before the row's first mark: a beat's ([BEAT_WIDTH]) a stone, in every time signature. */
    fun leadRoom(leadIn: Int): Float = leadIn * BEAT_WIDTH

    /**
     * The middle of stone [stone] of [leadIn] (the first is 0) along the row, in dp at rest from the row's first mark:
     * negative, where a quarter note's head would stand in the stone's room, so the last stone is a beat's room before
     * the first step and every hop of the lead-in is as long as one between two quarter notes.
     */
    fun stoneX(stone: Int, leadIn: Int): Float = (stone - leadIn) * BEAT_WIDTH + HEAD_X

    /** A stone's top from the box's top, in dp on screen, with the staff drawn at [scale]: at the animal's feet ([animalY]). */
    fun stoneTop(scale: Float): Float = animalY(scale) + (ANIMAL_SIZE / 2 + STONE_GAP) * scale

    /**
     * A running row's end room, in dp on screen: [endPadding]'s, and with a lead-in of [leadIn] stones as much as lets
     * the row scroll the lead-in out whole (a `LazyRow` stops at its end): what a tune [tuneWidth] wide at rest leaves
     * of a row [rowWidth] wide on screen, so a tune that fitted the row ends with its first step at its usual place and
     * no further, and a longer tune scrolls as before. Before the row is measured ([rowWidth] 0), [endPadding]'s.
     */
    fun runEndRoom(leadIn: Int, rowWidth: Float, tuneWidth: Float, scale: Float): Float {
        val today = endPadding(running = true) * scale
        if (leadIn == 0 || rowWidth <= 0f) return today
        return maxOf(today, rowWidth - (NOTES_START - NOTES_CLIP + tuneWidth) * scale)
    }

    /** A note head's centre from the start of its slot. */
    const val HEAD_X = 14.5f

    /**
     * Where the animal stands while the tune runs ([runKept]), from the start of the row's first place, in dp at rest:
     * over the head a quarter note at the second place has, a beat's room ([BEAT_WIDTH]) after the first.
     */
    const val RUN_PLACE = BEAT_WIDTH + HEAD_X

    /**
     * A head's half sizes, the music font's at its share (since 2026-11-24): a black or half head 19.1 x 16.2 dp at
     * [HEAD_SHARE], the size of the tilted oval drawn before, so the animal, the slurs, the ties, the rings and the ledger
     * lines keep their numbers; a whole head at [WHOLE_SHARE], today's width. Every head, filled or open, is the font's
     * symbol in the staff's ink with nothing round it and nothing in an open one's hollow (since 2026-11-30; in its
     * note's colour for two days before; `StaffDrawing`).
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

    /** The stem, always up on the right of the head, in the staff's ink as the head is: from inside the head to [STEM_REACH] above its centre. */
    const val STEM_WIDTH = 2f
    const val STEM_X = HEAD_RX - STEM_WIDTH / 2
    const val STEM_START = 1f
    const val STEM_REACH = 50f

    /** How far right of its head's centre an eighth's flag reaches: from its stem's left edge, the font's flag at its share. */
    const val FLAG_RIGHT = STEM_X - STEM_WIDTH / 2 + MusicSymbols.FLAG_WIDTH * LINE_GAP * FLAG_SHARE

    /** How far right of its head's centre a sixteenth's flags reach (since 2026-11-25), as [FLAG_RIGHT]. */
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
     * book lays it: through the higher end's top, slanting towards the other end as its notes do but by at most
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
     * How far left of its head's centre a ledger line reaches: [LEDGER_HALF], or beside a sign a dp short of the sign's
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
     * Where a lit or chosen rest's ring ([REST_LIT_RADIUS]) is centred: on the middle line, but a sixteenth rest's on the
     * rest itself, which hangs lower (the final review of 2026-11-25, when the yellow was a disc: at night the rest's foot
     * fell off it into the dark), and a whole rest's on its block, which hangs from the line above (the final review of
     * 2026-11-28: the ring ran across the block, and at night white on yellow was lost). A half rest's block, sitting on
     * the middle line, stands inside a ring there.
     */
    fun restLitY(length: NoteValue): Float = when (length) {
        NoteValue.SIXTEENTH ->
            MIDDLE_LINE_Y + (MusicSymbols.REST_SIXTEENTH_DROP - MusicSymbols.REST_SIXTEENTH_RISE) / 2 * LINE_GAP * REST_SHARE
        NoteValue.WHOLE ->
            MIDDLE_LINE_Y - LINE_GAP + (MusicSymbols.REST_WHOLE_DROP - MusicSymbols.REST_WHOLE_RISE) / 2 * LINE_GAP * REST_BLOCK_SHARE
        else -> MIDDLE_LINE_Y
    }

    /**
     * The yellow ring round the playing or chosen step, [LIT_RING_WIDTH] wide (since 2026-11-28; a yellow disc before):
     * its outer edge this far from a head's centre, a chosen breath's face too, and [REST_LIT_RADIUS] from a rest's. The
     * ring holds a black or half head with 2 dp of card between them and a whole one with 1, and ends short of the next
     * step.
     */
    const val LIT_RADIUS = 16f
    const val LIT_RING_WIDTH = 4f
    const val REST_LIT_RADIUS = 16.5f

    /**
     * The soft band behind the step still growing under a finger: its notes on the staff and its names under it. Its
     * colour is the theme's (`FluteColors.heldBand`, weaker at night since the evening of 2026-11-30).
     */
    const val BAND_TOP = TOP_LINE_Y - 6f
    const val BAND_BOTTOM = NAMES_TOP + PILL_HEIGHT + 6f
    const val BAND_RADIUS = 9f

    /** A tie, always under the heads: from [TIE_INSET] inside each head, [TIE_START] below its centre, curving to [TIE_CONTROL]. */
    const val TIE_INSET = 4.5f
    const val TIE_START = 11f
    const val TIE_CONTROL = 22f
    const val TIE_WIDTH = 2f

    /** How far under its heads' centre a tie's ink reaches: a quadratic dips halfway between its ends and its control point. */
    const val TIE_LOW = (TIE_START + TIE_CONTROL) / 2 + TIE_WIDTH / 2

    /**
     * A slur (since 2026-11-16), always under the heads as the ties are, since every stem points up: its ends
     * [SLUR_END_INSET] inside the end heads' centres and [SLUR_END_DROP] under them, its belly [SLUR_BELLY] and a dp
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
     * The slur from the head at [x0] (its centre at [headY0]) to the head at [x1] ([headY1]), passing under every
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

    /** The 😮‍💨 over a breath: where its centre sits, and how big. */
    const val BREATH_FACE_Y = TOP_LINE_Y - 14f
    const val BREATH_FACE_SIZE = 14f

    /** The dashed hint on the empty staff, across its middle line. */
    const val HINT_START = NOTES_START + 8f
    const val HINT_END_PADDING = 10f
    const val HINT_HEIGHT = 44f
    const val HINT_TOP = MIDDLE_LINE_Y - HINT_HEIGHT / 2
    const val HINT_RADIUS = 22f

    /**
     * The highest and the lowest y anything drawn for a note at [position] reaches, lit and tied:
     * its stem, yellow ring, head, ledger lines and the tie under it.
     */
    fun noteExtent(position: Int): ClosedFloatingPointRange<Float> {
        val y = yOf(position)
        val ring = LIT_RADIUS
        val stem = STEM_REACH + STEM_WIDTH / 2
        val ledgers = StaffNotes.ledgerLinesFor(position).map(::yOf)
        return minOf(y - maxOf(ring, stem), ledgers.minOrNull() ?: y)..maxOf(y + maxOf(ring, TIE_LOW), ledgers.maxOrNull() ?: y)
    }
}
