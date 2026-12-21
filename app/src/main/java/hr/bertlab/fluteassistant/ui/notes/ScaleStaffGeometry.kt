// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import hr.bertlab.fluteassistant.domain.notes.ScaleMark
import hr.bertlab.fluteassistant.domain.notes.ScaleState
import hr.bertlab.fluteassistant.domain.notes.StaffNotes
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.tuner.Accidental
import hr.bertlab.fluteassistant.ui.common.KeySignaturePlaces
import hr.bertlab.fluteassistant.ui.common.MusicSymbols
import kotlin.math.min
import kotlin.math.sign

/**
 * Where everything of the scales game's running staff and of its dots stands, in dp (spec
 * `2026-12-03-notes-scales-game-design.md`, "What she sees"; the approved mockup `gen_scales.py` drew the numbers at
 * true size): plain numbers, so the JVM tests pin them, and what the staff draws ([drawn]) as a function the screen
 * only reads.
 *
 * The staff is drawn at real proportions, as the approved mockup drew it (the gate ruling of 2026-12-03: the first build
 * put Hear's shares, 0.45 of the line gap, on a gap of 20, and the heads floated small): a line gap of at most
 * [MAX_LINE_GAP] is the staff space, and the clef, the signs and the heads are the music font's own at it (an em is four
 * spaces), so a head is one space tall and fills its space, as the drawing's did (heads 12.4 by 9.2 at a gap of 9). Since
 * 2026-12-08 that gap is 16 dp, 1.6 times the 10 it was (the user: "game itself has very small notes lines, I think it
 * should be bigger"; spec `2026-12-08-scales-bigger-staff-and-pick-tray-design.md`, "The staff"). The places are fixed
 * for the round ([places]), so nothing jumps while she plays. A note stands in a column [COLUMN_STEP] wide, its name in a
 * pill of [PILL_WIDTH] under it; the next place is the slot at the right of the played notes, as wide as a head and its
 * sign need ([slotHalfWidth]). How many columns there are depends on the card's width and the key signature alone
 * ([columns]), worked out for the largest line gap so a smaller gap on a short card only leaves room to spare.
 */
internal object ScaleStaffGeometry {
    /** A column's width: the played notes stand this far apart. */
    const val COLUMN_STEP = 44f

    /** A name pill: 38 dp wide and 26 high, six dp of air between two in a row. */
    const val PILL_WIDTH = 38f
    const val PILL_HEIGHT = 26f

    /** From the foot of the places to the top of the names' row. */
    const val NAMES_GAP = 16f

    /**
     * The largest gap between two lines, and so the staff space the heads, clef and signs are drawn at: 16 dp since 2026-12-08
     * (10 from 2026-12-03, chosen to keep five notes in sight on a 411 dp phone; the user found the staff too small). 16 is the
     * most at which a head with a sharp before it still clears the head before it at [COLUMN_STEP]: 8.4 dp of air, where the
     * sharp's left edge stands 26.2 dp from its head's middle. The staff is as wide as its card, 371 dp on a 411 dp phone and
     * 320 on a 360 dp one, and beside the slot it keeps there at least three played notes on the first and two on the second,
     * in every key ([columns]). `ScaleStaffGeometryTest` pins the cap, the clearance and the counts.
     */
    const val MAX_LINE_GAP = 16f

    /** The staff keeps this margin from the card's edge on every side, as the mockup's lines do. */
    const val MARGIN = 10f

    /** A staff line's thickness, the mockup's 1.6, and a ledger line's. */
    const val LINE_WIDTH = 1.6f

    /** A ledger line's half length, in staff spaces: a head's half width and about four tenths of a space beyond it. */
    private const val LEDGER_HALF = 1f

    /**
     * The slot, Hear's dashed capsule: [SLOT_HALF_LEAST], the least its half width is (half a name pill, so the note it gives and
     * the pill under it stand in one column: its width until 2026-12-08, and still its width at a small gap); [SLOT_AIR], the air
     * between a sharp's left edge and the outline's middle (at 17 the sharp touched it, in the first render of 2026-12-03); and
     * the outline's thickness. Its dashes are 6 dp on and 4 off, as Hear's. Its half width at a given gap is [slotHalfWidth].
     */
    const val SLOT_HALF_LEAST = 19f
    const val SLOT_AIR = 2f
    const val SLOT_STROKE = 3f

    /**
     * The head Hear's ink edge ([NoteStaffSymbols.HEAD_EDGE], 2.5 dp) is drawn on, as its height in dp: Hear's head formula
     * ([NoteStaffSymbols.HEAD_SHARE] of its line gap) at the line gap of the user's Galaxy A55, about 47 dp, which is 21. One
     * phone's measure, used only to scale the edge: the scales staff's edge is the same share of its own head, so a head 16 dp
     * tall has an edge of 1.9 dp (1.2 dp on the 10 dp head of 2026-12-03 to 2026-12-08, and 1.3 dp fixed before that).
     */
    private const val HEAR_HEAD = NoteStaffSymbols.HEAD_SHARE * 47f

    /** Between the key signature's last sign and the first column's pill. */
    private const val KEY_GAP = 3f

    /** A key signature's sign takes this many staff spaces: the sharp is 0.996 wide, and some air. */
    private const val SIGN_ROOM = 1.1f

    /** The clef's left edge from the margin, in staff spaces: the mockup's 4 dp at a gap of 9. */
    private const val CLEF_LEFT = 0.4f

    /** Between a note's sign and its head, in dp. */
    private const val SIGN_GAP = 0.8f

    /**
     * The drawing's own numbers, in dp unless said: a name pill's text size and the outline of the dashed pill of a note the
     * slot gives (dashes [PILL_DASH_ON] on and [PILL_DASH_OFF] off), the slot's ❓'s size (the mockup's 24; its dashes are
     * Hear's own, `NoteStaff`'s 6 on and 4 off), and how many of the older notes are drawn beside the window (clipped, so one
     * that has gone off the left is not seen) for a row that has to go further than a column (a second note inside a slide).
     */
    const val PILL_FONT = 15f
    const val PILL_OUTLINE = 2.5f
    const val PILL_DASH_ON = 5f
    const val PILL_DASH_OFF = 3f
    const val QUESTION_SIZE = 24f
    const val OLDER_HEADS = 3

    /** The motion, in milliseconds and dp: a new note slides the row a column, a miss shakes the slot six dp each way. */
    const val SLIDE_MS = 250
    const val SHAKE_MS = 300
    const val SHAKE_DP = 6f

    /**
     * The dots under the card at their most: a dot, the air between two, the rise a step gives, the row's height and a dot's ink edge. A round
     * whose row fits its room is drawn at these ([dotsLook]). Since 2026-12-08 the dots are 12 dp, 4 apart, rising 2.4 dp a step in a row
     * 40 dp tall (7, 3, 1.4 and 32 from 2026-12-03; the user, looking at the drawing: the dots are small; spec
     * `2026-12-08-scales-bigger-staff-and-pick-tray-design.md`, "The dots"). The edge, [DOT_OUTLINE], is the share of a 12 dp dot that 1.4
     * dp was of 7, and the rise 2.4 the share of a step that 1.4 was: the picture is the old one drawn larger.
     */
    const val DOT_SIZE = 12f
    const val DOT_GAP = 4f
    const val DOT_RISE = 2.4f
    const val DOTS_HEIGHT = 40f
    const val DOT_OUTLINE = 2.4f

    /**
     * The least air between two dots, as it was from 2026-12-04: a longer row stands this close before its dots shrink at last
     * ([dotsLook]).
     */
    const val DOT_GAP_LEAST = 0.6f

    /**
     * A longer row's dots first stand this close, still at [DOT_SIZE] (2026-12-08), and then shrink at this gap, down to [DOT_SIZE_SMALL]
     * ([dotsLook]).
     */
    const val DOT_GAP_CLOSER = 2f

    /** The dot of 2026-12-04, 7 dp: where the smaller dots stop, and the rule of that day (closer to [DOT_GAP_LEAST], then smaller) goes on. */
    const val DOT_SIZE_SMALL = 7f

    /**
     * The dashes of a ring to come, as shares of the dot's size: 3 dp on and 2 off for the 7 dp dot they were drawn for, the same share of
     * a dot at any size, so a 12 dp ring has the same count of dashes a 7 dp ring had.
     */
    const val DOT_DASH_ON = 3f / 7f
    const val DOT_DASH_OFF = 2f / 7f

    /** The air under the lowest dot, in the row's height: the lowest dot's middle stands its radius and this over the row's foot. */
    private const val DOT_FOOT_AIR = 2f

    /** What a dot under the card looks like: [PLAYED] in its note's color, [FAINT] for a shown note or one not heard, [NEXT] yellow, [TO_COME] dashed. */
    enum class DotLook { PLAYED, FAINT, NEXT, TO_COME }

    /**
     * Where the staff's parts stand from the card's top in a card of a given height: the places' band ([slotTop] to
     * [slotBottom], which is the slot's height too) and the names' row ([pillsTop] to [pillsBottom]), centered in the card.
     */
    class Frame(
        val lineGap: Float,
        val slotTop: Float,
        val slotBottom: Float,
        val pillsTop: Float,
        val pillsBottom: Float,
        private val topPlace: Int,
    ) {
        /** The middle of [place], from the card's top: a place is half a line gap tall, the highest at the top. */
        fun yOf(place: Int): Float = slotTop + (topPlace - place + 0.5f) * lineGap / 2
    }

    /**
     * The places the round's staff shows, fixed for the round: the staff and the spaces either side
     * ([StaffNotes.STAFF_POSITIONS], 1 to 11), stretched down to c1 and up to the round's highest note, so B-flat major
     * over two octaves is 1 to 20. A place is a line or a space, 0 for c1 ([Pitch.place]).
     */
    fun places(notes: List<Pitch>): IntRange = StaffNotes.visibleAround(notes.map { it.place })

    /**
     * The gap between two lines in a card [heightDp] tall that shows [places]: what fits the places, the margins and the
     * names' row, at most [MAX_LINE_GAP]. The clef, which reaches 0.64 of a space over the top place and 0.88 under the
     * lowest, stands in the margin and the names' gap.
     */
    fun lineGap(heightDp: Float, places: IntRange): Float =
        min(MAX_LINE_GAP, (heightDp - 2 * MARGIN - NAMES_GAP - PILL_HEIGHT) / (places.count() / 2f)).coerceAtLeast(0f)

    /** Where everything stands in a card [heightDp] tall: the whole picture's height centered in it. */
    fun frame(heightDp: Float, places: IntRange): Frame {
        val gap = lineGap(heightDp, places)
        val band = places.count() * gap / 2
        val top = (heightDp - (band + NAMES_GAP + PILL_HEIGHT)) / 2
        val pillsTop = top + band + NAMES_GAP
        return Frame(gap, top, top + band, pillsTop, pillsTop + PILL_HEIGHT, places.last)
    }

    /** The text size the music font's symbols are drawn at for a staff space [gap]: an em is four spaces ([MusicSymbols.em]). */
    fun glyphEm(gap: Float): Float = MusicSymbols.em(gap)

    /** The clef's left edge: the margin and a little air. */
    fun clefX(gap: Float): Float = MARGIN + CLEF_LEFT * gap

    /** The clef's width at the music font's own proportions: 2.684 staff spaces. */
    fun clefWidth(gap: Float): Float = MusicSymbols.CLEF_WIDTH * gap

    /** A key signature sign's room: its width and a little air. */
    fun signRoom(gap: Float): Float = SIGN_ROOM * gap

    /** The middle of the key signature's sign number [index], in the order they are written, after the clef. */
    fun keySignX(gap: Float, index: Int): Float = clefX(gap) + clefWidth(gap) + signRoom(gap) * (index + 0.5f)

    /** The left of the first column's pill, for the largest gap: the clef, the key signature and a little air. */
    private fun notesLeft(key: KeySignature, gap: Float = MAX_LINE_GAP): Float =
        clefX(gap) + clefWidth(gap) + signRoom(gap) * key.letters.size + KEY_GAP

    /**
     * How many played notes stand beside the slot on a card [widthDp] wide under [key]: as many columns as fit between the
     * key signature and the margin with the slot's room kept for the next place, at least one. The staff is as wide as its card
     * (the card's outline does not inset it): 371 dp on a 411 dp phone and 320 on a 360 dp one. At the 16 dp gap of 2026-12-08
     * that is five, five, four, four and three for none to four signs on the first, and four, three, three, three and two on
     * the second (five and four under two signs at 10 dp, until then).
     */
    fun columns(widthDp: Float, key: KeySignature): Int = columnsAt(widthDp, key, MAX_LINE_GAP)

    /** [columns] for a staff space of [gap]: the key signature and the slot take their room at that gap. */
    fun columnsAt(widthDp: Float, key: KeySignature, gap: Float): Int =
        ((widthDp - MARGIN - notesLeft(key, gap) - 2 * slotHalfWidth(gap)) / COLUMN_STEP).toInt().coerceAtLeast(1)

    /**
     * The middle of the first column: what the columns leave of the width (under a column's step) is shared between the
     * key signature's side and the margin's, so the row stands in the middle of its room.
     */
    fun firstColumnX(widthDp: Float, key: KeySignature): Float {
        val half = slotHalfWidth(MAX_LINE_GAP)
        val spare = (widthDp - MARGIN - notesLeft(key) - 2 * half - columns(widthDp, key) * COLUMN_STEP).coerceAtLeast(0f)
        return notesLeft(key) + half + spare / 2
    }

    /** The air between the end of a gone-off column's ledger line and the heads' clip ([clipLeft]), at least a pixel on any screen. */
    const val CLIP_AIR = 1f

    /**
     * Where the played notes are clipped on the left, in dp, when the staff is drawn at the staff space [gap]: [CLIP_AIR] right of where the
     * ledger line of the column that has gone off ends, a step left of the first column's middle and a staff space ([ledgerHalf]) to the
     * right of its own. The clip is there so the oldest note slides off and never over the clef or the key signature, and so that none of
     * that ledger line is seen: a clip any further right cuts a sign of the first column (until 2026-12-08 half a column step, 22 dp,
     * cut the left stroke of a sharp, which stands 26.2 dp left of its head's middle at 16 dp), and a clip on the line's end or left of
     * it shows a sliver of the line (0.2 dp of it at 16 dp when the clip was the slot's half width; on the end itself one pixel of it,
     * looked at 2026-12-08: a clip's edge is rounded out to a whole pixel). At 16 dp it is 27 dp left of the middle, 0.8 dp left of a
     * sharp's left edge; at a smaller gap the line is shorter and the clip further left, the sign nearer, and it stays right of the last
     * key sign ([firstColumnX] leaves the room at the largest gap). `ScaleStaffGeometryTest` pins both sides at every gap.
     */
    fun clipLeft(firstColumnX: Float, gap: Float): Float = firstColumnX - (COLUMN_STEP - ledgerHalf(gap)) + CLIP_AIR

    /**
     * Where the names are clipped on the left: the first column's own edge, half a [COLUMN_STEP] left of its middle (the clip the
     * whole row had until 2026-12-08). The sign of the first column hangs further left than that ([clipLeft]), over the end of the
     * pill of the column before; that pill, 25 dp left of the first middle at its nearest, is gone off the staff and is not seen.
     */
    fun pillsClipLeft(firstColumnX: Float): Float = firstColumnX - COLUMN_STEP / 2

    /**
     * The row's place while a note slides in, as a count of notes that is a whole number when the row is at rest ([drawnCount]):
     * how many columns the older notes have gone off to the left, none until the [columns] are full.
     */
    fun rowOffset(count: Float, columns: Int): Float = maxOf(0f, count - columns)

    /**
     * The middle of the head of played note [index], in dp, with the row at [count] notes: its column less what the row has
     * gone left. The new note's head starts where the slot stood and arrives in its column as the count reaches its number.
     */
    fun headX(index: Int, count: Float, columns: Int, firstColumnX: Float): Float =
        firstColumnX + (index - rowOffset(count, columns)) * COLUMN_STEP

    /**
     * The middle of the slot after [played] notes (before a shake): on the newest column at once while the row fills, and on
     * the last column once it is full, where it stands while the heads go left. It does not follow the row's count: a second
     * note inside a slide left it behind the new head, over the older columns, until the slide ended.
     */
    fun slotX(played: Int, columns: Int, firstColumnX: Float): Float = firstColumnX + min(played, columns) * COLUMN_STEP

    /**
     * The count of notes the row is drawn at: [animated], the value of the slide (a note on its way), or [played] itself when
     * there is nothing to slide. A slide is one note: when [played] is one more than [seen], the notes the effect that starts
     * the slide last saw, [animated] holds the row where it is (the effect has not yet begun it, or a slide is on its way and
     * is taken on from there); two or more at once (the phone did not hear one), a round that began again, and [reduce] (the
     * phone's "remove animations") put the row where the notes are.
     */
    fun drawnCount(played: Int, seen: Int, animated: Float, reduce: Boolean): Float = when {
        reduce -> played.toFloat()
        played == seen || played == seen + 1 -> animated
        else -> played.toFloat()
    }

    /**
     * The played notes that stand on a staff with [columns] columns: the newest, at the right, and the older ones gone off
     * to the left a note at a time. Their numbers in the round's notes, empty before the first.
     */
    fun shownPlayed(played: Int, columns: Int): IntRange = (played - columns).coerceAtLeast(0) until played

    /** A head's half width, the music font's black head at the staff space [gap]: 1.18 spaces wide. */
    fun headHalfWidth(gap: Float): Float = MusicSymbols.NOTE_WIDTH * gap / 2

    /** A head's height: one staff space, so it fills its space between two lines. */
    fun headHeight(gap: Float): Float = 2 * MusicSymbols.NOTE_HALF_HEIGHT * glyphEm(gap) / 4

    /** A head's ink edge: Hear's, in proportion to the head it is drawn on ([HEAR_HEAD]). */
    fun headEdge(gap: Float): Float = NoteStaffSymbols.HEAD_EDGE * headHeight(gap) / HEAR_HEAD

    /** A ledger line's half length: a head and a little beyond it. */
    fun ledgerHalf(gap: Float): Float = LEDGER_HALF * gap

    /** Half a sign's width in the music font at the staff space [gap] ([MusicSymbols.widthOf]). */
    fun signHalfWidth(sign: Accidental, gap: Float): Float = MusicSymbols.widthOf(sign) * gap / 2

    /** How far left of its head's middle a note's [sign] stands (its own middle): clear of the head by [SIGN_GAP]. */
    fun signOffset(sign: Accidental, gap: Float): Float = -(headHalfWidth(gap) + SIGN_GAP + signHalfWidth(sign, gap))

    /**
     * Half the slot's width at a staff space [gap] (2026-12-08): a head's half width, the air between a sign and its head, a
     * sharp's width (the widest sign) and [SLOT_AIR], so the slot that holds a note with its sign (the tonic at the start, a note
     * after its second miss) keeps the sign inside its outline; at least [SLOT_HALF_LEAST], the width it had. 28.2 dp at 16, and the
     * least at 10 or under. The first column stands this far from the key signature ([firstColumnX]).
     */
    fun slotHalfWidth(gap: Float): Float =
        maxOf(SLOT_HALF_LEAST, headHalfWidth(gap) + SIGN_GAP + MusicSymbols.widthOf(Accidental.SHARP) * gap + SLOT_AIR)

    /**
     * What the dot of each note of the round looks like: a played note's is [DotLook.PLAYED], or [DotLook.FAINT] when it was
     * shown (the spec's "faint one for a shown note") or the phone did not hear it (a note taken as played because she played
     * the next, which counts a faint star as a shown note's does, though its mark is [ScaleMark.SECOND]); the one she is on
     * is [DotLook.NEXT] (none once the round is over: every note is played then); the rest are [DotLook.TO_COME].
     */
    fun dots(round: ScaleState): List<DotLook> = round.notes.indices.map { i ->
        val played = round.played.getOrNull(i)
        when {
            played != null -> if (played.mark == ScaleMark.SHOWN || played.heard == null) DotLook.FAINT else DotLook.PLAYED
            i == round.index -> DotLook.NEXT
            else -> DotLook.TO_COME
        }
    }

    /** What a row of dots is drawn at, in dp: [size] a dot, [gap] of air between two, [rise] a step of the hill. */
    data class DotsLook(val size: Float, val gap: Float, val rise: Float)

    /**
     * What a row of [total] dots is drawn at in [room] dp. The first of these that holds (2026-12-08, spec
     * `2026-12-08-scales-bigger-staff-and-pick-tray-design.md`, "The dots"; the second and third are new, the fourth and fifth are the rule
     * of 2026-12-04, spec `2026-12-04-scales-lighter-pick-design.md`, "The new kinds in a round": a chromatic scale over two octaves is 49
     * notes, wider than a phone at 7 dp):
     *
     * 1. the row fits [room] at [DOT_SIZE] and [DOT_GAP]: drawn at them;
     * 2. dots of [DOT_SIZE] standing closer, their gap at least [DOT_GAP_CLOSER];
     * 3. smaller dots [DOT_GAP_CLOSER] apart, the size at least [DOT_SIZE_SMALL];
     * 4. dots of [DOT_SIZE_SMALL] standing closer, their gap at least [DOT_GAP_LEAST];
     * 5. smaller dots [DOT_GAP_LEAST] apart, until the row is as wide as [room].
     *
     * So no row has dots smaller than it had until 2026-12-08. On a 411 dp phone's 371 dp, one octave (15 dots) is 12 dp, two octaves
     * (29) 10.9 and a chromatic scale over two octaves (49) 7. The rise a step is [DOT_RISE] in proportion to the size ([DOT_SIZE] is its
     * full), or what keeps the highest dot inside the row's [DOTS_HEIGHT]: every round goes up to its top note and back, so the hill is at
     * most half the dots (a dominant seventh's last note, the tonic, stands a step over its first, and its hill is no higher). A room of
     * nothing or less gives dots of no size, a round of none too.
     */
    fun dotsLook(total: Int, room: Float): DotsLook {
        val count = total.coerceAtLeast(1)
        val between = (total - 1).coerceAtLeast(1)
        val gapOfLarge = (room - total * DOT_SIZE) / between
        val gapOfSmall = (room - total * DOT_SIZE_SMALL) / between
        val sizeAtCloser = (room + DOT_GAP_CLOSER) / count - DOT_GAP_CLOSER
        val (size, gap) = when {
            room > 0f && fullWidth(total) <= room -> DOT_SIZE to DOT_GAP
            gapOfLarge >= DOT_GAP_CLOSER -> DOT_SIZE to gapOfLarge
            sizeAtCloser >= DOT_SIZE_SMALL -> sizeAtCloser to DOT_GAP_CLOSER
            gapOfSmall >= DOT_GAP_LEAST -> DOT_SIZE_SMALL to gapOfSmall
            else -> ((room + DOT_GAP_LEAST) / count - DOT_GAP_LEAST).coerceAtLeast(0f) to DOT_GAP_LEAST
        }
        val hill = ((total - 1) / 2).coerceAtLeast(1)
        return DotsLook(size, gap, min(DOT_RISE * size / DOT_SIZE, (DOTS_HEIGHT - DOT_FOOT_AIR - size) / hill))
    }

    /**
     * How many steps up the hill each dot of a round stands ([DotsLook.rise] dp a step): none for the first note, a step more for a note
     * higher than the one before it and a step less for a lower one. A round that goes up to its top note and back is the hill the dots
     * always had, and a dominant seventh's last note, the tonic it resolves to over the dominant it began on, stands a step up from the foot.
     */
    fun dotRises(notes: List<Pitch>): List<Int> {
        var steps = 0
        return notes.mapIndexed { index, note ->
            if (index > 0) steps += (note.midi - notes[index - 1].midi).sign
            steps
        }
    }

    /** The dots' row is [total] dots of [look]'s size with its gap between: none for a round of none (not a gap less than nothing). */
    fun dotsWidth(total: Int, look: DotsLook): Float = (total * (look.size + look.gap) - look.gap).coerceAtLeast(0f)

    /** The row of [total] dots at their most ([DOT_SIZE] and [DOT_GAP]): 460 dp for the 29 of two octaves, 780 for a chromatic scale's 49. */
    fun fullWidth(total: Int): Float = dotsWidth(total, DotsLook(DOT_SIZE, DOT_GAP, DOT_RISE))

    /** The middle of a dot [steps] up the hill ([dotRises]) from the top of the row ([DOTS_HEIGHT], 40 dp): the lowest stands its radius and a little air over the foot. */
    fun dotCenterY(steps: Int, look: DotsLook): Float = DOTS_HEIGHT - (look.size / 2 + DOT_FOOT_AIR) - steps * look.rise

    /**
     * What the staff draws for [round] under [key] with [columns] columns, [signs] being the round's own
     * ([hr.bertlab.fluteassistant.domain.engrave.Engraver.signsInOneBar]: a note's sign is the round's, not the window's):
     * the played notes that stand on the staff, then the note given in the slot when there is one (the tonic at the start
     * or a note after its second miss), and whether the slot asks. When the round is over there is no slot.
     */
    fun drawn(round: ScaleState, key: KeySignature, signs: List<Accidental?>, columns: Int): ScaleStaffDrawn {
        val heads = shownPlayed(round.played.size, columns).map { DrawnHead(round.played[it].pitch, signs.getOrNull(it), shown = false) }.toMutableList()
        val wanted = round.wanted
        val given = wanted != null && round.headGiven
        if (given) heads += DrawnHead(wanted, signs.getOrNull(round.index), shown = true)
        return ScaleStaffDrawn(heads, slotAsks = wanted != null && !given, keySigns = KeySignaturePlaces.of(key))
    }
}
