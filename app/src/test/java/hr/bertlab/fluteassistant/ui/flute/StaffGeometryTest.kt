// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.engrave.LineMark
import hr.bertlab.fluteassistant.domain.engrave.StaffLine
import hr.bertlab.fluteassistant.domain.engrave.StepPart
import hr.bertlab.fluteassistant.domain.engrave.indexOfStep
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.notes.StaffNotes
import hr.bertlab.fluteassistant.domain.perform.Pulse
import hr.bertlab.fluteassistant.domain.perform.Timetable
import hr.bertlab.fluteassistant.domain.score.Articulation
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.NoteValue
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.rest
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.domain.tuner.Accidental
import hr.bertlab.fluteassistant.domain.score.Marks
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.ui.common.MusicSymbols
import hr.bertlab.fluteassistant.ui.common.NamePill
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.roundToInt

class StaffGeometryTest {

    @Test
    fun `notes sit a step apart, c1 on its ledger line under the staff`() {
        val c4 = StaffNotes.positionOf(60)
        val g4 = StaffNotes.positionOf(67)
        assertEquals(StaffGeometry.BOTTOM_LINE_Y + StaffGeometry.LINE_GAP, StaffGeometry.yOf(c4))
        assertEquals(StaffGeometry.BOTTOM_LINE_Y - StaffGeometry.LINE_GAP, StaffGeometry.yOf(g4))
        // The five lines are the line positions, e¹ at the bottom and f² on top, b¹ in the middle.
        assertEquals(StaffGeometry.BOTTOM_LINE_Y, StaffGeometry.yOf(StaffNotes.LINE_POSITIONS.first()))
        assertEquals(StaffGeometry.MIDDLE_LINE_Y, StaffGeometry.yOf(StaffNotes.LINE_POSITIONS[2]))
        assertEquals(StaffGeometry.TOP_LINE_Y, StaffGeometry.yOf(StaffNotes.LINE_POSITIONS.last()))
    }

    @Test
    fun `the first screen's lines take a tap from the lit rectangle's top to its foot with no names row`() {
        // A tune on the staff, and the empty staff: just over the top line to just under the bottom line.
        val lines = StaffGeometry.BAND_TOP..StaffGeometry.BOTTOM_LINE_Y + StaffGeometry.BAND_AIR
        assertEquals(lines, StaffGeometry.tapBand(listOf(note(67, HoldLength.QUARTER), note(69, HoldLength.HALF)), under = 0f))
        assertEquals(lines, StaffGeometry.tapBand(emptyList(), under = 0f))
        // c³ over the staff and c¹ under it: past their heads, as the lit rectangle reaches.
        val wide = StaffGeometry.tapBand(listOf(note(60, HoldLength.QUARTER), note(84, HoldLength.QUARTER)), under = 0f)
        assertEquals(StaffGeometry.yOf(StaffNotes.positionOf(84)) - StaffGeometry.LIT_AIR, wide.start)
        assertEquals(StaffGeometry.yOf(StaffNotes.positionOf(60)) + StaffGeometry.LIT_AIR, wide.endInclusive)
        // A breath's face over the staff is on them too.
        val breath = StaffGeometry.tapBand(listOf(note(67, HoldLength.QUARTER), Breath), under = 0f)
        assertEquals(StaffGeometry.BREATH_FACE_Y - StaffGeometry.LIT_AIR, breath.start)
        // Never the names' room, where the words that say how to choose a part stand.
        assertTrue("${wide.endInclusive}", wide.endInclusive < StaffGeometry.NAMES_TOP)
        // A staccato under c¹: its dot is on the lines' band too.
        val dotted = listOf(n(60, 4).copy(marks = Marks(setOf(Articulation.STACCATO))))
        val dot = MarkGeometry.marksFoot(dotted.single())!!
        assertTrue("the dot's foot $dot under c¹'s head", dot > StaffGeometry.yOf(StaffNotes.positionOf(60)))
        assertTrue("the dot's foot $dot", dot < StaffGeometry.tapBand(dotted, under = 0f).endInclusive)
    }

    @Suppress("KotlinConstantConditions", "SimplifyBooleanWithConstants")
    @Test
    fun `every note, lit and tied, with its stem up, stays inside the staff's box and the room allowed around it`() {
        for (position in StaffNotes.ALL.indices) {
            val extent = noteExtent(position)
            assertTrue("position $position reaches ${extent.start}", extent.start >= -StaffGeometry.OVERFLOW_TOP)
            assertTrue("position $position reaches ${extent.endInclusive}", extent.endInclusive <= StaffGeometry.HEIGHT + StaffGeometry.OVERFLOW_BOTTOM)
        }
        // c³'s stem uses the room above all the way: the box is no taller than it needs to be.
        assertEquals(-StaffGeometry.OVERFLOW_TOP, noteExtent(StaffNotes.ALL.size - 1).start)
        // The stage's padding (16 dp, 3 of them its border) and the 14 dp gap above the line of pills hold what reaches out.
        assertTrue(StaffGeometry.OVERFLOW_TOP <= 16f - 3f && StaffGeometry.OVERFLOW_BOTTOM < 14f)
        // The lit rectangle covers the staff and the names under it, and stays in the whole.
        assertTrue(StaffGeometry.BAND_TOP >= 0f && StaffGeometry.BAND_BOTTOM <= StaffGeometry.TOTAL_HEIGHT)
        assertTrue(StaffGeometry.BAND_BOTTOM >= StaffGeometry.NAMES_TOP + StaffGeometry.PILL_HEIGHT)
        // What reaches below the staff (c¹'s yellow and tie) stops short of the names, and a tie under the pills starts above the marks row.
        assertTrue(StaffGeometry.HEIGHT + StaffGeometry.OVERFLOW_BOTTOM <= StaffGeometry.NAMES_TOP)
        assertTrue(StaffGeometry.NAMES_TOP + StaffGeometry.PILL_HEIGHT + StaffGeometry.PILL_TIE_GAP <= StaffGeometry.MARKS_TOP)
        assertEquals(StaffGeometry.TOTAL_HEIGHT, StaffGeometry.MARKS_TOP + StaffGeometry.MARKS_HEIGHT)
    }

    @Suppress("KotlinConstantConditions", "SimplifyBooleanWithConstants")
    @Test
    fun `the marks row sits under the names and the whole staff grew by sixteen`() {
        assertEquals(StaffGeometry.NAMES_TOP + StaffGeometry.PILL_HEIGHT + StaffGeometry.MARKS_GAP, StaffGeometry.MARKS_TOP)
        assertEquals(257f, StaffGeometry.TOTAL_HEIGHT)
        assertTrue(StaffGeometry.MARK_SIZE <= StaffGeometry.MARKS_HEIGHT)
    }

    /**
     * A staff with no names row (on its side with a piano, since 2026-12-11, the user's pick A) leaves out the pills and the
     * gap under them, and its marks row stands where the names stood: the slurs, the loud and soft letters and the arcs keep
     * the room they keep from the names.
     */
    @Test
    fun `with no names row the staff is 42 shorter and its marks stand where the names stood`() {
        assertEquals(StaffGeometry.PILL_HEIGHT + StaffGeometry.MARKS_GAP, StaffGeometry.NAMES_ROW)
        assertEquals(42f, StaffGeometry.NAMES_ROW)
        assertEquals(StaffGeometry.TOTAL_HEIGHT, StaffGeometry.totalHeight(namesRow = true))
        assertEquals(215f, StaffGeometry.totalHeight(namesRow = false))
        assertEquals(StaffGeometry.MARKS_TOP, StaffGeometry.marksTop(namesRow = true))
        assertEquals(StaffGeometry.NAMES_TOP, StaffGeometry.marksTop(namesRow = false))
        assertEquals(StaffGeometry.totalHeight(namesRow = false), StaffGeometry.marksTop(namesRow = false) + StaffGeometry.MARKS_HEIGHT)
    }

    /** What hangs from the pills goes with them: the arcs under them are not drawn, and the lit rectangle ends inside the box. */
    @Test
    fun `with no names row nothing hangs below the box`() {
        val lowest = StaffGeometry.yOf(0) // c¹'s head
        for (under in listOf(0f, MarkGeometry.UNDER_MOST)) {
            assertEquals(StaffGeometry.NAMES_TOP + StaffGeometry.PILL_HEIGHT + StaffGeometry.PILL_TIE_GAP + under, StaffGeometry.pillArcTop(under, pills = true))
            assertEquals(null, StaffGeometry.pillArcTop(under, pills = false))
            assertEquals(StaffGeometry.BAND_BOTTOM + under, StaffGeometry.litBottom(null, under, namesRow = true))
            assertTrue(StaffGeometry.litBottom(lowest, under, namesRow = false) <= StaffGeometry.marksTop(namesRow = false) + under)
            assertTrue(StaffGeometry.litBottom(null, under, namesRow = false) > StaffGeometry.BOTTOM_LINE_Y)
        }
    }

    /**
     * With no names row, what stands under the staff keeps the room it kept from the names, now from the marks row: the
     * loud and soft letters' baseline [MarkGeometry.LOUD_OVER_NAMES] over it, the slurs' floor [StaffGeometry.SLUR_PILL_AIR].
     */
    @Test
    fun `with no names row the loud and soft letters and the slurs keep their room over the marks row`() {
        for (under in listOf(0f, MarkGeometry.UNDER_MOST)) {
            val marksTop = StaffGeometry.marksTop(namesRow = false) + under
            assertEquals(MarkGeometry.LOUD_OVER_NAMES, marksTop - MarkGeometry.loudBaseline(under), 0.001f)
            val slurFloor = StaffGeometry.NAMES_TOP + under - StaffGeometry.SLUR_PILL_AIR
            assertEquals(StaffGeometry.SLUR_PILL_AIR, marksTop - slurFloor, 0.001f)
        }
    }

    /**
     * A page with the piano gives the flute's marks row to the music (since 2026-12-11, the user: "give it to music"): the
     * staff then ends under the arcs its names row draws, or with no names row (a duet on its side) at the names' top.
     */
    @Test
    fun `with no marks row the staff ends under its names' arcs, or at the names' top with no names row`() {
        assertEquals(StaffGeometry.NAMES_TOP + StaffGeometry.PILL_HEIGHT + StaffGeometry.PILL_ARC_ROOM, StaffGeometry.totalHeight(namesRow = true, marksRow = false), 0f)
        assertEquals(StaffGeometry.NAMES_TOP, StaffGeometry.totalHeight(namesRow = false, marksRow = false), 0f)
        // With the marks row, as before.
        assertEquals(StaffGeometry.TOTAL_HEIGHT, StaffGeometry.totalHeight(namesRow = true, marksRow = true), 0f)
        assertEquals(StaffGeometry.TOTAL_HEIGHT - StaffGeometry.NAMES_ROW, StaffGeometry.totalHeight(namesRow = false, marksRow = true), 0f)
    }

    /**
     * What a names row draws under its pills stays inside a staff with no marks row: the muted arcs under joined steps (their
     * top, their dip and half the waiting arc's 2.2 stroke, `StaffSlurs.kt`) and the lit rectangle's foot; with no names row
     * the rectangle's foot under c¹ and the slurs' floor, at any room under the staff.
     */
    @Test
    fun `the arcs under the pills and the lit rectangle end inside a staff with no marks row`() {
        for (under in listOf(0f, MarkGeometry.UNDER_MOST)) {
            val withNames = StaffGeometry.totalHeight(namesRow = true, marksRow = false) + under
            val arcFoot = StaffGeometry.pillArcTop(under, pills = true)!! + StaffGeometry.PILL_TIE_DIP + 1.1f
            assertTrue("$under: the arcs' foot $arcFoot inside $withNames", arcFoot <= withNames)
            assertTrue("$under: the rectangle's foot", StaffGeometry.litBottom(null, under, namesRow = true) <= withNames)
            val noNames = StaffGeometry.totalHeight(namesRow = false, marksRow = false) + under
            val foot = StaffGeometry.litBottom(StaffGeometry.yOf(0), under, namesRow = false)
            assertTrue("$under: the rectangle's foot under c¹ with no names row, $foot", foot <= noNames)
            assertTrue("$under: the slurs' floor with no names row", StaffGeometry.NAMES_TOP + under - StaffGeometry.SLUR_PILL_AIR <= noNames)
        }
    }

    @Test
    fun `the running animal walks near the knob's height, above the staff, inside its box, over no head but c3's edge`() {
        val s = RunningStaffScale
        val half = StaffGeometry.ANIMAL_SIZE * s / 2
        // Half a knob under the box's top, where the knob's middle was before the knob was lifted: the
        // knob does not grow with the running staff, so neither does this height.
        assertEquals(StaffGeometry.CORNER_BUTTON / 2, StaffGeometry.ANIMAL_Y)
        // At the top of its hop (8 dp) it is still inside the staff's box, and it stands clear of the top line.
        assertTrue(StaffGeometry.ANIMAL_Y - half - 8f >= 0f)
        assertTrue(StaffGeometry.ANIMAL_Y + half <= StaffGeometry.TOP_LINE_Y * s)
        // Every head is under it, but the top edge of the highest note's, c³'s, by a few dp (the head's tilt adds a quarter dp to its height).
        val headTop = { position: Int -> (StaffGeometry.yOf(position) - StaffGeometry.HEAD_RY - 0.25f - StaffGeometry.HEAD_AIR) * s }
        for (position in 0 until StaffNotes.ALL.size - 1) {
            assertTrue("position $position", headTop(position) >= StaffGeometry.ANIMAL_Y + half)
        }
        assertTrue(headTop(StaffNotes.ALL.size - 1) >= StaffGeometry.ANIMAL_Y + half - 4f)
    }

    @Test
    fun `on each click the animal stands a new place on, a beat's room in four four and half of one in six eight`() {
        val half = listOf(StepPart.Length(NoteValue.HALF))
        assertEquals(StaffGeometry.HEAD_X, StaffGeometry.beatX(half, Duration(0)))
        assertEquals(StaffGeometry.HEAD_X + StaffGeometry.BEAT_WIDTH, StaffGeometry.beatX(half, Duration(4))) // 4/4: the second click
        val whole = listOf(StepPart.Length(NoteValue.WHOLE))
        assertEquals(listOf(14.5f, 43.5f, 72.5f, 101.5f), listOf(0, 4, 8, 12).map { StaffGeometry.beatX(whole, Duration(it)) })
        val quarter = listOf(StepPart.Length(NoteValue.QUARTER))
        assertEquals(StaffGeometry.BEAT_WIDTH, StaffGeometry.beatX(quarter, Duration(2))) // 6/8: the second click, at the room's edge
        // The next note's head is the same distance on again: one place a click, all along the line.
        assertEquals(StaffGeometry.BEAT_WIDTH / 2, StaffGeometry.slotWidth(NoteValue.QUARTER) + StaffGeometry.HEAD_X - StaffGeometry.beatX(quarter, Duration(2)))
        // A half note tied over a bar line: its second beat is past the bar line, over the second head.
        val tied = listOf(StepPart.Length(NoteValue.QUARTER), LineMark.BarLine, StepPart.Length(NoteValue.QUARTER))
        assertEquals(StaffGeometry.BEAT_WIDTH + StaffGeometry.BAR_SLOT + StaffGeometry.HEAD_X, StaffGeometry.beatX(tied, Duration(4)))
        // An eighth only ever has its head; past a step's end the animal stays on its last head.
        assertEquals(StaffGeometry.HEAD_X, StaffGeometry.beatX(listOf(StepPart.Length(NoteValue.EIGHTH)), Duration(0)))
        assertEquals(StaffGeometry.BEAT_WIDTH + StaffGeometry.BAR_SLOT + StaffGeometry.HEAD_X, StaffGeometry.beatX(tied, Duration(18)))
    }

    /**
     * The writing staff keeps the note before the lit one at its left ([StaffLine.anchor]); the head a held key grows
     * can lie past the row then, so the staff scrolls on by just as much as it needs. From 2026-11-13 to 2026-11-28
     * this kept the walking animal in its row too (the child's report of 2026-11-12: on a whole note after a whole
     * note the animal walked off the staff's right edge); while the tune runs the animal now keeps the row's second
     * place ([StaffGeometry.runKept]) and is never past the row.
     */
    @Test
    fun `the staff scrolls on just enough to keep a held key's growing head in its row`() {
        val s = RunningStaffScale
        val whole = listOf(StepPart.Length(NoteValue.WHOLE))
        val start = StaffGeometry.slotWidth(NoteValue.WHOLE) + StaffGeometry.BAR_SLOT // the second whole note
        val lastBeat = start + StaffGeometry.beatX(whole, Duration(12))
        val row = 300f
        val scroll = StaffGeometry.followScroll(anchorStart = 0f, heldX = lastBeat, rowWidth = row, scale = s)
        assertTrue("the last beat is past the row: $scroll", scroll > 0f)
        val middle = (StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP) * s + lastBeat * s - scroll
        assertEquals("half the knob's box of room after it, to the row's end", row, middle + StaffGeometry.CORNER_BUTTON / 2, 0.01f)
        assertEquals("its head needs no scroll", 0f, StaffGeometry.followScroll(0f, start + StaffGeometry.beatX(whole, Duration(0)), row, s))
        assertEquals("at rest there is room", 0f, StaffGeometry.followScroll(0f, lastBeat, row, 1f))
    }

    // ---- The lead-in of a run on the beat (2026-11-28): a stone a click before the tune ----

    @Test
    fun `a stone a beat's room, the last one a beat before the first step`() {
        assertEquals(-101.5f, StaffGeometry.stoneX(0, 4), 0.001f)
        assertEquals(-14.5f, StaffGeometry.stoneX(3, 4), 0.001f)
        assertEquals(116f, StaffGeometry.leadRoom(4), 0.001f)
        for (k in 0..2) assertEquals(StaffGeometry.BEAT_WIDTH, StaffGeometry.stoneX(k + 1, 4) - StaffGeometry.stoneX(k, 4), 0.001f)
    }

    @Test
    fun `through the lead-in the staff keeps the stone before the animal's, so the animal stays at the second place`() {
        fun kept(stone: Int) = StaffGeometry.runKept(StaffGeometry.stoneX(stone, 4), 4)
        assertEquals("the row's start", -116f, kept(0), 0.001f)
        assertEquals(-116f, kept(1), 0.001f)
        assertEquals(-87f, kept(2), 0.001f)
        assertEquals(-58f, kept(3), 0.001f)
        assertEquals("on the first step the last stone's place stays", -29f, StaffGeometry.runKept(StaffGeometry.HEAD_X, 4), 0.001f)
        assertEquals("with no lead-in the row starts at its first mark", 0f, StaffGeometry.runKept(StaffGeometry.HEAD_X, 0), 0.001f)
        // From the second stone on the animal is one beat and a head from what the staff keeps.
        for (k in 1..3) assertEquals(StaffGeometry.RUN_PLACE, StaffGeometry.stoneX(k, 4) - kept(k), 0.001f)
        assertEquals(43.5f, StaffGeometry.RUN_PLACE, 0.001f)
    }

    // ---- A part's lead-in (since 2026-12-16, spec `2026-12-15-flute-play-a-part-design.md`, call 5): stones before its first step ----

    @Test
    fun `the stones lead to a part's first step, else to the row's first mark`() {
        val q = HoldLength.QUARTER
        val written = score(listOf(60, 62, 64, 65).map { note(it, q) } + Breath + listOf(67, 69).map { note(it, q) }, time = TimeSignature.FOUR_FOUR)
        val lineMarks = StaffLine.of(written).marks
        // C4 D4 E4 F4 | , G4 A4: the bar line is mark 4, the breath (line index 4) mark 5, G4 (line index 5) mark 6.
        assertEquals("G4, after the bar line and the breath", 6, StaffGeometry.leadMark(lineMarks, leadIn = 4, leadStep = 5))
        assertEquals("the breath", 5, StaffGeometry.leadMark(lineMarks, leadIn = 4, leadStep = 4))
        assertEquals("D4", 1, StaffGeometry.leadMark(lineMarks, leadIn = 5, leadStep = 1))
        assertEquals("no part, or a part from the tune's start", 0, StaffGeometry.leadMark(lineMarks, leadIn = 4, leadStep = 0))
        assertEquals("no stones: the row's start", 0, StaffGeometry.leadMark(lineMarks, leadIn = 0, leadStep = 5))
        assertEquals("a step not on the row", 0, StaffGeometry.leadMark(lineMarks, leadIn = 4, leadStep = 99))
    }

    @Suppress("KotlinMisorderedAssertEqualsArguments")
    @Test
    fun `with an origin the last stone stands a beat before the part's first step`() {
        // c d e f | g a b c: the second bar's last quarter starts 213 dp in (seven quarters and a bar line), seven stones.
        val origin = 213f
        val leadIn = 7
        assertEquals(
            "the last stone a beat's room before the step, where a quarter's head would stand",
            origin - StaffGeometry.BEAT_WIDTH + StaffGeometry.HEAD_X,
            StaffGeometry.stoneX(leadIn - 1, leadIn, origin),
            0.001f,
        )
        assertEquals("the first stone", origin - leadIn * StaffGeometry.BEAT_WIDTH + StaffGeometry.HEAD_X, StaffGeometry.stoneX(0, leadIn, origin), 0.001f)
        for (k in 0 until leadIn - 1) {
            assertEquals("a beat's room apart", StaffGeometry.BEAT_WIDTH, StaffGeometry.stoneX(k + 1, leadIn, origin) - StaffGeometry.stoneX(k, leadIn, origin), 0.001f)
        }
    }

    @Test
    fun `the lead room is only what the tune before the part lacks`() {
        assertEquals("well into the tune the steps before the part hold every stone", 0f, StaffGeometry.leadRoom(4, 400f), 0f)
        assertEquals("early in the tune they hold some", 4 * StaffGeometry.BEAT_WIDTH - 50f, StaffGeometry.leadRoom(4, 50f), 0.001f)
        assertEquals("a lead-in's room exactly", 0f, StaffGeometry.leadRoom(4, 116f), 0f)
        assertEquals("the tune's start", 116f, StaffGeometry.leadRoom(4, 0f), 0f)
        assertEquals("no lead-in", 0f, StaffGeometry.leadRoom(0, 50f), 0f)
    }

    @Test
    @Suppress("KotlinMisorderedAssertEqualsArguments")
    fun `the running row keeps the first stone's room before the origin`() {
        val origin = 400f
        val leadIn = 6
        fun kept(stone: Int) = StaffGeometry.runKept(StaffGeometry.stoneX(stone, leadIn, origin), leadIn, origin = origin)
        val floor = origin - leadIn * StaffGeometry.BEAT_WIDTH
        assertEquals("the first stone at the row's first place", floor, kept(0), 0.001f)
        assertEquals("the animal steps to the second place, the staff still", floor, kept(1), 0.001f)
        for (k in 1 until leadIn) {
            assertEquals("stone $k: the animal at the second place", StaffGeometry.RUN_PLACE, StaffGeometry.stoneX(k, leadIn, origin) - kept(k), 0.001f)
        }
        assertEquals(
            "on the part's first step the last stone's place stays",
            origin - StaffGeometry.BEAT_WIDTH,
            StaffGeometry.runKept(origin + StaffGeometry.HEAD_X, leadIn, origin = origin),
            0.001f,
        )
        // Early in the tune the first stone's place is in the row's start padding, as the whole tune's is.
        assertEquals(-StaffGeometry.leadRoom(4, 50f), StaffGeometry.runKept(StaffGeometry.stoneX(0, 4, 50f), 4, origin = 50f), 0.001f)
    }

    @Test
    fun `at origin 0 every lead-in value is today's`() {
        val s = RunningStaffScale
        val today = StaffGeometry.endPadding(running = true) * s
        for (leadIn in 0..8) {
            assertEquals(leadIn * 29f, StaffGeometry.leadRoom(leadIn, 0f), 0f)
            for (stone in 0 until leadIn) {
                val x = StaffGeometry.stoneX(stone, leadIn, 0f)
                assertEquals((stone - leadIn) * 29f + 14.5f, x, 0f)
                for (between in listOf(0f, 10f, 18f, 28f)) {
                    assertEquals(maxOf(-leadIn * 29f, x - 43.5f - maxOf(0f, between - 5f)), StaffGeometry.runKept(x, leadIn, between, 0f), 0f)
                }
            }
            for (tune in listOf(155f, 600f)) for (row in listOf(0f, 265f)) {
                val expected = if (leadIn == 0 || row <= 0f) today else maxOf(today, row - (5f + tune) * s)
                assertEquals(expected, StaffGeometry.runEndRoom(leadIn, row, tune, s), 0f)
            }
        }
    }

    /**
     * A part's running row ends as the tune's does (the spec: the row scrolls past the part's end only as far as it does at a
     * tune's end): its end room is the tune's, counted from the tune's start whatever step the stones lead to, so where the row
     * cannot bring a part near the tune's end to the first place the animal walks, and at the end and after a Stop the steps stand
     * as they do after the whole tune's Play.
     */
    @Test
    fun `a part's running row has the tune's own end room`() {
        val s = RunningStaffScale
        val today = StaffGeometry.endPadding(running = true) * s
        // A tune longer than the row: the running pad, with a part's lead-in as with the whole tune's.
        for (leadIn in listOf(4, 5, 6, 7)) assertEquals("lead-in $leadIn", today, StaffGeometry.runEndRoom(leadIn, 265f, 600f, s), 0f)
        // A tune that fits the row: room to scroll its lead-in out whole, the tune counted from its start.
        for (leadIn in listOf(4, 7)) assertEquals("lead-in $leadIn", maxOf(today, 265f - (5f + 155f) * s), StaffGeometry.runEndRoom(leadIn, 265f, 155f, s), 0f)
    }

    /**
     * At beat one a part's row never slides back: it slides on by the one rule, as on any bar's first beat mid-tune, so the animal
     * stands on the step's head at the second place, past what stands before the step ([roomBefore]: a bar line, a breath or the
     * step's own sign, 5 dp of it in view at the first place).
     */
    @Test
    fun `at beat one a part's row never slides back, after a bar line, a breath or on a signed step`() {
        val q = HoldLength.QUARTER
        fun quarters(vararg midis: Int): List<LineItem> = midis.map { note(it, q) }
        val cases = listOf(
            Triple("after a bar line", quarters(60, 62, 64, 65, 67, 69, 71, 72), 4),
            Triple("after a breath", quarters(60, 62) + Breath + quarters(64, 65, 67, 69), 3),
            Triple("on a signed step", quarters(60, 62, 61, 65, 67, 69), 2),
            Triple("on a signed step after a bar line", quarters(60, 62, 64, 65, 66, 69, 71, 72), 4),
        )
        for ((case, items, first) in cases) {
            val written = score(items, time = TimeSignature.FOUR_FOUR)
            val tune = written.line.items
            val lineMarks = StaffLine.of(written).marks
            val starts = lineMarks.runningFold(0f) { x, mark -> x + StaffGeometry.markWidth(mark) }
            val timetable = Timetable.ofPart(tune, first..tune.lastIndex, Pulse(80, TimeSignature.FOUR_FOUR), Duration.ZERO)
            val leadIn = timetable.leadIn
            val mark = StaffGeometry.markOf(lineMarks, first)
            val origin = starts[mark]
            val sign = StaffGeometry.signRoom(lineMarks[mark] as LineMark.Step)
            var last = Float.NEGATIVE_INFINITY
            var lastStone = Float.NaN
            for (click in 0 until 200) {
                val place = timetable.placeAt(click) ?: break
                val animal = StaffAnimal(place.index, "🐇", { 0f }, at = place.at, stone = place.stone)
                val x = animalX(animal, tune, lineMarks, starts, leadIn, origin)!!
                val between = roomBefore(animal, tune, lineMarks)
                val kept = StaffGeometry.runKept(x, leadIn, between, origin)
                assertTrue("$case, click $click: the staff never slides back ($last to $kept)", kept >= last)
                if (click == leadIn - 1) lastStone = kept
                if (click == leadIn) {
                    assertEquals("$case: beat one on the part's first step", first, place.index)
                    assertEquals("$case: the animal on its head", origin + sign + StaffGeometry.HEAD_X, x, 0.001f)
                    assertTrue("$case: something stands before the step ($between)", between > 0f)
                    assertEquals("$case: at the second place, past what stands before it", StaffGeometry.RUN_PLACE + maxOf(0f, between - 5f), x - kept, 0.001f)
                    assertTrue("$case: beat one slides the row on (${kept - lastStone})", kept - lastStone > 0f)
                }
                last = kept
            }
            assertTrue("$case: the part was walked ($last)", last > origin)
        }
    }

    /**
     * The child's report of 2026-11-28: mid-tune the animal was hard to follow. The staff kept the note before the lit
     * one at its left, so it stood still along a long note while the animal walked on and then slid a whole note at
     * once while the animal leapt back (on this tune 168 dp of a 272 dp row, the animal 129 dp back). Now the staff
     * keeps a beat's room before the animal's own place, on every click, as it did in the count-in.
     */
    @Test
    fun `while the tune runs the animal keeps the second place whatever the notes' lengths`() {
        val q = HoldLength.QUARTER
        val tune = listOf(
            note(67, q), note(69, q), note(71, HoldLength.HALF), note(72, HoldLength.WHOLE),
            note(71, q), note(69, q), note(67, HoldLength.EIGHTH), note(69, HoldLength.EIGHTH), note(70, q),
            note(72, HoldLength.HALF), note(71, HoldLength.HALF), note(69, HoldLength.WHOLE), note(67, HoldLength.WHOLE),
        )
        val written = score(tune, time = TimeSignature.FOUR_FOUR)
        val items = written.line.items
        val lineMarks = StaffLine.of(written).marks
        val starts = lineMarks.runningFold(0f) { x, mark -> x + StaffGeometry.markWidth(mark) }
        val timetable = Timetable.of(items, Pulse(80, TimeSignature.FOUR_FOUR))
        val leadIn = timetable.leadIn
        var last = -StaffGeometry.leadRoom(leadIn)
        var clicks = 0
        val nudged = mutableListOf<Int>()
        for (click in 1 until 200) {
            val place = timetable.placeAt(click) ?: break
            val animal = StaffAnimal(place.index, "🐇", { 0f }, at = place.at, stone = place.stone)
            val x = animalX(animal, items, lineMarks, starts, leadIn)!!
            val between = roomBefore(animal, items, lineMarks)
            val kept = StaffGeometry.runKept(x, leadIn, between)
            // Past a bar line or a sign it stands 5 dp further on, so the beat before it is whole in the row.
            if (between > 0f) nudged += click
            assertEquals("click $click: the animal's place in the row", StaffGeometry.RUN_PLACE + if (between > 0f) 5f else 0f, x - kept, 0.001f)
            assertEquals("click $click: the beat before starts where the row is cut", kept - 5f, x - StaffGeometry.HEAD_X - between - StaffGeometry.BEAT_WIDTH, if (between > 0f) 0.001f else 5.001f)
            assertTrue("click $click: the staff never slides back ($last to $kept)", kept >= last)
            // A click's slide is a beat's room, and what stands between two beats' places: a bar line, a sign, two eighths.
            assertTrue("click $click: the staff slides ${kept - last}", kept - last <= 2 * StaffGeometry.BEAT_WIDTH + StaffGeometry.BAR_SLOT + 0.001f)
            last = kept
            clicks++
        }
        assertEquals("the count-in from its second click, and every click of the tune's six bars", 3 + 24, clicks)
        // The first beat of bars two to six, and the black note on the last beat of bar three (its sign's room).
        assertEquals(listOf(8, 12, 15, 16, 20, 24), nudged)
    }

    @Test
    fun `what stands between the animal and the beat before it`() {
        // A quarter, a breath, a black quarter, a half, a bar line, a half tied over the next bar line.
        val written = score(
            note(60, HoldLength.QUARTER), Breath, note(61, HoldLength.QUARTER), note(62, HoldLength.HALF),
            note(64, HoldLength.DOTTED_HALF), note(65, HoldLength.HALF),
            time = TimeSignature.FOUR_FOUR,
        )
        val items = written.line.items
        val lineMarks = StaffLine.of(written).marks
        fun before(index: Int, sixteenths: Int = 0, stone: Int? = null) =
            roomBefore(StaffAnimal(index, "🐇", { 0f }, at = Duration(sixteenths), stone = stone), items, lineMarks)
        assertEquals("the tune's first note", 0f, before(0), 0f)
        assertEquals("on a stone", 0f, before(0, stone = 2), 0f)
        assertEquals("a breath and the note's own sign", StaffGeometry.BREATH_SLOT + StaffGeometry.ACCIDENTAL_ROOM, before(2), 0.001f)
        assertEquals("a note after a note", 0f, before(3), 0f)
        assertEquals("inside a note the beat before is its own", 0f, before(3, sixteenths = 4), 0f)
        assertEquals("a bar line", StaffGeometry.BAR_SLOT, before(4), 0.001f)
        assertEquals("the bar line a tied note crosses", StaffGeometry.BAR_SLOT, before(5, sixteenths = 4), 0.001f)
    }

    @Test
    fun `the mark whose room a place lies in`() {
        val starts = listOf(0f, 29f, 39f, 155f) // a quarter, a bar line, a whole note
        assertEquals(0, StaffGeometry.markAt(starts, 0f))
        assertEquals(0, StaffGeometry.markAt(starts, 28.9f))
        assertEquals(1, StaffGeometry.markAt(starts, 29f))
        assertEquals(2, StaffGeometry.markAt(starts, 100f))
        assertEquals("a place in the lead-in is the first mark's", 0, StaffGeometry.markAt(starts, -58f))
        assertEquals("past the end, the last mark's", 2, StaffGeometry.markAt(starts, 400f))
    }

    // ---- The step a finger holds, for choosing a part (2026-12-15) ----

    /** Four quarters, a bar line, a breath and a half note: steps 0 to 3, the bar line, the breath (4) and step 5. */
    private val choosing: List<LineItem> = listOf(
        note(60, HoldLength.QUARTER), note(62, HoldLength.QUARTER), note(64, HoldLength.QUARTER), note(65, HoldLength.QUARTER),
        Breath, note(67, HoldLength.HALF),
    )

    @Test
    fun `stepAt finds the step whose room holds the place`() {
        val marks = StaffLine.of(score(choosing)).marks
        val starts = StaffGeometry.itemStarts(marks, scale = 0.8f, density = 2.625f)
        assertEquals(listOf(0, 1, 2, 3), (0..3).map { StaffGeometry.markOf(marks, it) })
        // Each step from its room's start up to the next's, the breath's slot its own.
        for (step in 0..3) {
            val at = StaffGeometry.markOf(marks, step)
            assertEquals("step $step's start", step, StaffGeometry.stepAt(marks, starts, starts[at]))
            assertEquals("step $step's middle", step, StaffGeometry.stepAt(marks, starts, (starts[at] + starts[at + 1]) / 2))
            assertEquals("step $step's end", step, StaffGeometry.stepAt(marks, starts, starts[at + 1] - 0.01f))
        }
        val breath = StaffGeometry.markOf(marks, 4)
        assertEquals("the breath's slot", 4, StaffGeometry.stepAt(marks, starts, (starts[breath] + starts[breath + 1]) / 2))
        val half = StaffGeometry.markOf(marks, 5)
        assertEquals("the half note", 5, StaffGeometry.stepAt(marks, starts, starts[half] + 1f))
    }

    @Test
    fun `stepAt on a bar line gives the step before it, past the end the last step, before the first nothing`() {
        val marks = StaffLine.of(score(choosing)).marks
        val starts = StaffGeometry.itemStarts(marks, scale = 1f, density = 2.625f)
        val bar = marks.indexOf(LineMark.BarLine)
        assertEquals("the bar line after the first bar", 4, bar)
        assertEquals("on the bar line: the step before it", 3, StaffGeometry.stepAt(marks, starts, (starts[bar] + starts[bar + 1]) / 2))
        assertEquals("past the row's end: the last step", 5, StaffGeometry.stepAt(marks, starts, starts.last() + 300f))
        assertEquals("at the row's very end: the last step", 5, StaffGeometry.stepAt(marks, starts, starts.last()))
        assertEquals("before the first mark: nothing", null, StaffGeometry.stepAt(marks, starts, -0.01f))
        assertEquals("far before it, over the clef: nothing", null, StaffGeometry.stepAt(marks, starts, -60f))
        // A row that ends on a bar line (a full last bar): past it, the step before that bar line.
        val full = StaffLine.of(score(choosing.take(4))).marks
        assertEquals("a full last bar ends on its bar line", LineMark.BarLine, full.last())
        val fullStarts = StaffGeometry.itemStarts(full, scale = 1f, density = 2.625f)
        assertEquals("past a closing bar line: its step", 3, StaffGeometry.stepAt(full, fullStarts, fullStarts.last() + 10f))
        assertEquals("an empty row: nothing", null, StaffGeometry.stepAt(emptyList(), listOf(0f), 10f))
    }

    // ---- A long step sliding out at the row's left keeps its name and its mark in view (2026-11-28) ----

    private fun layoutOf(vararg parts: StepPart, sign: Accidental? = null) =
        StaffGeometry.layout(LineMark.Step(0, parts.toList(), sign = sign))

    @Test
    fun `a long note's name goes along to its end as the note slides out, and a one-beat note's stays`() {
        val whole = layoutOf(StepPart.Length(NoteValue.WHOLE))
        assertEquals("not slid out", 0f, StaffGeometry.stuck(whole, 0f), 0f)
        assertEquals("still coming", 0f, StaffGeometry.stuck(whole, -40f), 0f)
        assertEquals("its second beat at the row's first place", 29f, StaffGeometry.stuck(whole, 29f), 0.001f)
        assertEquals("its last beat there: the name is at its end", 87f, StaffGeometry.stuck(whole, 87f), 0.001f)
        assertEquals("and goes out with it", 87f, StaffGeometry.stuck(whole, 110f), 0.001f)
        for (value in listOf(NoteValue.QUARTER, NoteValue.EIGHTH, NoteValue.SIXTEENTH)) {
            assertEquals("$value", 0f, StaffGeometry.stuck(layoutOf(StepPart.Length(value)), 20f), 0f)
        }
        // A signed note: the name's room is a beat's and the sign's, and ends with the note.
        val signed = layoutOf(StepPart.Length(NoteValue.HALF), sign = Accidental.SHARP)
        assertEquals(signed.width - StaffGeometry.BEAT_WIDTH - StaffGeometry.ACCIDENTAL_ROOM, StaffGeometry.stuck(signed, 60f), 0.001f)
    }

    @Test
    fun `a lit head goes out at the row's edge, and leaves no sliver there`() {
        val head = StaffGeometry.HEAD_X // a whole note's head, in its first beat's room
        assertEquals("the note at the second place", 1f, StaffGeometry.litShare(head, -29f), 0f)
        assertEquals("its second beat: the head at the first place", 1f, StaffGeometry.litShare(head, 0f), 0f)
        assertEquals("halfway out", 0.5f, StaffGeometry.litShare(head, 21.75f), 0.001f)
        assertEquals("its third beat: the head has just gone under the row's edge", 0f, StaffGeometry.litShare(head, 29f), 0f)
        assertEquals(0f, StaffGeometry.litShare(head, 87f), 0f)
        // There a quarter's or a half's head ends where the row is cut, 5 dp before the first place; a whole note's wider
        // head would not, so it is not drawn then. (The rectangle behind the step is cut at the row's edge with it.)
        val cut = StaffGeometry.BEAT_WIDTH - (StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP)
        assertTrue(head + StaffGeometry.HEAD_RX <= cut + 0.1f)
        assertTrue(head + StaffGeometry.WHOLE_RX > cut)
    }

    @Test
    fun `a name that goes along keeps clear of a bar line through its pill`() {
        // A half tied to a half over a bar line: two beats' room, the bar line's, two beats' room.
        val tied = layoutOf(StepPart.Length(NoteValue.HALF), LineMark.BarLine, StepPart.Length(NoteValue.HALF))
        val bar = tied.bars.single()
        fun middle(slid: Float) = StaffGeometry.stuck(tied, slid) + StaffGeometry.BEAT_WIDTH / 2
        assertEquals("the second beat, before the bar line", 29f + 14.5f, middle(29f), 0.001f)
        // The animal on the beat after the bar line: a beat's room before it is 19 dp into the beat before the line.
        assertEquals("over the bar line the name stands after it, in the next beat's room", bar + StaffGeometry.BAR_SLOT / 2 + 14.5f, middle(39f), 0.001f)
        assertEquals("the last beat", tied.width - 14.5f, middle(97f), 0.001f)
        for (slid in 0..120) {
            val at = middle(slid.toFloat())
            assertTrue("slid $slid: the name's middle $at, the bar line $bar", kotlin.math.abs(at - bar) >= StaffGeometry.HEAD_X - 0.001f)
        }
    }

    @Suppress("KotlinMisorderedAssertEqualsArguments")
    @Test
    fun `a short tune's row has the end room for its lead-in to scroll out whole, and no more`() {
        val s = RunningStaffScale
        val today = StaffGeometry.endPadding(running = true) * s
        // A row 265 dp wide, a tune 155 dp at rest: the tune alone would end 265 - (5 + 155) * s short of the row's end.
        assertEquals(265f - 160f * s, StaffGeometry.runEndRoom(leadIn = 4, rowWidth = 265f, tuneWidth = 155f, scale = s), 0.01f)
        assertEquals("a tune longer than the row", today, StaffGeometry.runEndRoom(4, 265f, 600f, s), 0.001f)
        assertEquals("no lead-in", today, StaffGeometry.runEndRoom(0, 265f, 155f, s), 0.001f)
        assertEquals("before the row is measured", today, StaffGeometry.runEndRoom(4, 0f, 155f, s), 0.001f)
    }

    @Test
    fun `a stone lies at the animal's feet, over the staff's top line, at every scale the staff runs at`() {
        for (scale in listOf(0.5f, 0.75f, 1f, RunningStaffScale)) {
            val top = StaffGeometry.stoneTop(scale)
            assertEquals(StaffGeometry.animalY(scale) + 13.5f * scale, top, 0.001f)
            assertTrue("at $scale", top + StaffGeometry.STONE_HEIGHT * scale < StaffGeometry.TOP_LINE_Y * scale)
        }
    }

    @Test
    fun `a mark's room is what the staff draws for it`() {
        val tied = LineMark.Step(0, listOf(StepPart.Length(NoteValue.QUARTER), LineMark.BarLine, StepPart.Length(NoteValue.HALF)))
        assertEquals(29f + 10f + 58f, StaffGeometry.markWidth(tied))
        assertEquals(StaffGeometry.BAR_SLOT, StaffGeometry.markWidth(LineMark.BarLine))
        assertEquals(StaffGeometry.BREATH_SLOT, StaffGeometry.markWidth(LineMark.Breath(1)))
    }

    @Suppress("KotlinConstantConditions", "SimplifyBooleanWithConstants")
    @Test
    fun `the knob's badge stops where the notes start and holds its animal`() {
        val badgeEnd = StaffGeometry.CORNER_BUTTON + StaffGeometry.KNOB_BADGE_OVERHANG
        assertTrue("no note may run under it", badgeEnd <= StaffGeometry.NOTES_CLIP)
        assertTrue(StaffGeometry.KNOB_BADGE_ANIMAL <= StaffGeometry.KNOB_BADGE - 2 * StaffGeometry.KNOB_BADGE_EDGE)
    }

    @Test
    fun `every drawn value has its room`() {
        // A sixteenth takes an eighth's room, the floor; a dotted eighth the room its dot needs (2026-11-25).
        assertEquals(
            listOf(29f, 29f, StaffGeometry.DOTTED_ROOM, 29f, 43.5f, 58f, 87f, 116f),
            NoteValue.entries.map(StaffGeometry::slotWidth),
        )
    }

    @Test
    fun `the animal walks a dotted quarter beat by beat`() {
        val dotted = listOf(StepPart.Length(NoteValue.DOTTED_QUARTER))
        assertEquals(listOf(14.5f, 29f, 43.5f), listOf(0, 2, 4).map { StaffGeometry.beatX(dotted, Duration(it)) })
    }

    @Test
    fun `space grows with the length, 29 per beat, and heads never touch`() {
        val head = StaffGeometry.WHOLE_RX * 2 + StaffGeometry.HEAD_AIR * 2 // the widest head, a whole note
        assertTrue(NoteValue.entries.all { StaffGeometry.slotWidth(it) > head })
        // Two 4/4 bars of quarters fit the canvas's 334 dp staff.
        val twoBars = 2 * (4 * StaffGeometry.slotWidth(NoteValue.QUARTER) + StaffGeometry.BAR_SLOT)
        assertTrue(StaffGeometry.NOTES_START + twoBars + StaffGeometry.NOTES_END_PADDING <= 334f)
        // Each pill fits its note's room with a gap, wide enough for a name.
        assertTrue(NoteValue.entries.all { StaffGeometry.slotWidth(it) - StaffGeometry.PILL_GAP >= 26f })
    }

    @Test
    fun `the arrow beside the last note's bubble stays inside a running row's end`() {
        // The arrow stands right of the bubble, centered in the step's first beat; a one-beat step at the row's end leaves
        // only the end padding past it (the emulator showed it cut to a sliver with the 4 dp of before, 2026-11-14).
        val reach = StaffGeometry.BEAT_WIDTH / 2 + StaffGeometry.PITCH_ARROW_X + StaffGeometry.PITCH_ARROW_SIZE / 2
        assertTrue(reach <= StaffGeometry.BEAT_WIDTH + StaffGeometry.endPadding(running = true))
        assertEquals("writing keeps its end as it was", StaffGeometry.NOTES_END_PADDING, StaffGeometry.endPadding(running = false), 0f)
    }

    // ---- The walking animal on a tie (2026-11-16): Listen to me walks a tie as one note ----

    @Test
    fun `the animal walks onto the second note of a tie`() {
        // Since 2026-11-25 a tie is drawn as one note (a half here): the animal walks across it, a beat's room on.
        // A tie is one line item since 2026-11-26.
        val tie = score(note(60, HoldLength.QUARTER), note(60, HoldLength.QUARTER, joined = true))
        val apart = score(note(60, HoldLength.QUARTER), note(60, HoldLength.QUARTER))
        val animal = StaffAnimal(index = 0, emoji = "🐇", flash = { 0f }, at = Duration(4))
        for ((written, expected) in listOf(tie to StaffGeometry.HEAD_X + StaffGeometry.BEAT_WIDTH, apart to StaffGeometry.HEAD_X)) {
            val tune = written.line.items
            val lineMarks = StaffLine.of(written).marks
            val starts = lineMarks.runningFold(0f) { x, mark -> x + StaffGeometry.markWidth(mark) }
            assertEquals(starts[0] + expected, animalX(animal, tune, lineMarks, starts)!!, 0.001f)
        }
    }

    @Test
    fun `the animal walks across a merged note by the beat`() {
        // c¹ quarter tied to c¹ half (a dotted half): Play's clicks on each step's beats, and Your turn's walk from the head.
        val written = score(note(60, HoldLength.QUARTER), note(60, HoldLength.HALF, joined = true))
        val tune = written.line.items
        val lineMarks = StaffLine.of(written).marks
        val starts = lineMarks.runningFold(0f) { x, mark -> x + StaffGeometry.markWidth(mark) }
        fun at(index: Int, sixteenth: Int) =
            animalX(StaffAnimal(index = index, emoji = "🐇", flash = { 0f }, at = Duration(sixteenth)), tune, lineMarks, starts)!!
        // Play and Your turn both name the one tied note now (2026-11-26) and walk it by the beat.
        val walk = listOf(at(0, 0), at(0, 4), at(0, 8))
        assertEquals(listOf(14.5f, 43.5f, 72.5f), walk)
    }

    /**
     * A Play of a part counts in over its own stones (since 2026-12-16): on a stone the animal stands on the stone's place
     * before the part's first step ([StaffGeometry.stoneX] with the origin), and on the step's head once the part begins.
     */
    @Test
    fun `on a part's stone the animal stands on the stone before the part's first step`() {
        val written = score(n(60, 4), n(62, 4), n(64, 4), n(65, 4), n(67, 4), n(69, 4))
        val tune = written.line.items
        val lineMarks = StaffLine.of(written).marks
        val starts = lineMarks.runningFold(0f) { x, mark -> x + StaffGeometry.markWidth(mark) }
        val origin = starts[lineMarks.indexOfStep(4)] // g, right after the bar line
        val onStone = StaffAnimal(index = 4, emoji = "🐇", flash = { 0f }, stone = 3)
        val onStep = onStone.copy(stone = null)

        assertEquals("the step's head", origin + StaffGeometry.HEAD_X, animalX(onStep, tune, lineMarks, starts, leadIn = 4, origin = origin)!!, 0.001f)
        assertEquals("the last stone, a beat before it", StaffGeometry.stoneX(3, 4, origin), animalX(onStone, tune, lineMarks, starts, leadIn = 4, origin = origin)!!, 0.001f)
        assertEquals("with no part the whole tune's stone", StaffGeometry.stoneX(3, 4), animalX(onStone, tune, lineMarks, starts, leadIn = 4)!!, 0.001f)
    }

    // ---- The slur (2026-11-16): under the heads, tilting with them, clear of the heads and ties between, above the pills ----

    private val c1 = StaffGeometry.yOf(StaffNotes.positionOf(60))
    private val d1 = StaffGeometry.yOf(StaffNotes.positionOf(62))
    private val e1 = StaffGeometry.yOf(StaffNotes.positionOf(64))

    /** The outer curve's y at [t]. */
    private fun StaffGeometry.SlurCurve.y(t: Float): Float {
        val u = 1 - t
        return u * u * u * y0 + 3 * u * u * t * c1y + 3 * u * t * t * c2y + t * t * t * y1
    }

    private fun StaffGeometry.SlurCurve.x(t: Float): Float {
        val u = 1 - t
        return u * u * u * x0 + 3 * u * u * t * c1x + 3 * u * t * t * c2x + t * t * t * x1
    }

    /** The outer curve's y where it passes [x], sampled. */
    private fun lowestAt(c: StaffGeometry.SlurCurve, x: Float): Float =
        (0..1000).map { it / 1000f }.minBy { abs(c.x(it) - x) }.let { c.y(it) }

    private fun lowestOf(c: StaffGeometry.SlurCurve): Float = (0..1000).maxOf { c.y(it / 1000f) }

    @Test
    fun `a slur between notes at different heights tilts with them`() {
        val c = StaffGeometry.slurCurve(14.5f, c1, 43.5f, d1, emptyList())
        assertEquals(c1 + StaffGeometry.SLUR_END_DROP, c.y0, 0.001f)
        assertEquals(d1 + StaffGeometry.SLUR_END_DROP, c.y1, 0.001f)
        assertEquals(14.5f + StaffGeometry.SLUR_END_INSET, c.x0, 0.001f)
        assertTrue("${c.c1y} > ${c.c2y}", c.c1y > c.c2y)
        assertTrue("the belly lies under the line from end to end", lowestAt(c, 29f) > (c.y0 + c.y1) / 2 + StaffGeometry.SLUR_BELLY / 2)
    }

    @Test
    fun `a slur clears the heads and ties between its ends`() {
        val middle = 29f to c1 + StaffGeometry.HEAD_RY
        val c = StaffGeometry.slurCurve(0f, e1, 58f, e1, listOf(middle))
        assertTrue("${lowestAt(c, 29f)}", lowestAt(c, 29f) >= middle.second + StaffGeometry.SLUR_CLEAR - 0.5f)
        val open = StaffGeometry.slurCurve(0f, e1, 58f, e1, emptyList())
        assertTrue("nothing to clear: the plain belly", lowestAt(open, 29f) < middle.second)
    }

    @Test
    fun `a slur under the lowest notes stays above the pills`() {
        val c = StaffGeometry.slurCurve(14.5f, c1, 43.5f, d1, emptyList())
        assertTrue("${lowestOf(c)}", lowestOf(c) + StaffGeometry.SLUR_THICKNESS < StaffGeometry.NAMES_TOP)
        val tie = 29f to c1 + (StaffGeometry.TIE_START + StaffGeometry.TIE_CONTROL) / 2 + StaffGeometry.TIE_WIDTH / 2
        val over = StaffGeometry.slurCurve(14.5f, c1, 72.5f, c1, listOf(tie))
        assertTrue("${lowestOf(over)}", lowestOf(over) < StaffGeometry.NAMES_TOP)
    }

    @Suppress("KotlinConstantConditions", "SimplifyBooleanWithConstants")
    @Test
    fun `the waiting arc fits the room after the newest note`() {
        // The staff scrolls its newest note to the end: the arc after it has the rest of its beat and the end padding.
        val room = StaffGeometry.BEAT_WIDTH - StaffGeometry.HEAD_X + StaffGeometry.NOTES_END_PADDING
        assertTrue("${StaffGeometry.WAITING_ARC_LENGTH} in $room", StaffGeometry.SLUR_END_INSET + StaffGeometry.WAITING_ARC_LENGTH <= room)
    }

    @Test
    fun `a steep slur clearing a tie under c1 never reaches the pills`() {
        // The final review of 2026-11-16: c¹ tied to c¹ slurred to c³ reached 194.7 dp, the cap checking only its middle.
        val c3 = StaffGeometry.yOf(StaffNotes.positionOf(84))
        val tie = 29f to c1 + (StaffGeometry.TIE_START + StaffGeometry.TIE_CONTROL) / 2 + StaffGeometry.TIE_WIDTH / 2
        val steep = StaffGeometry.slurCurve(14.5f, c1, 72.5f, c3, listOf(tie))
        // The cap samples the curve: a tenth of a dp past the air between samples is nothing against 2 dp of it.
        assertTrue("${lowestOf(steep)}", lowestOf(steep) <= StaffGeometry.NAMES_TOP - StaffGeometry.SLUR_PILL_AIR + 0.1f)
    }

    // ---- Signs before the notes (2026-11-16, sharps and flats): ten dp more room, the sign inside it ----

    @Test
    fun `a step with a sign takes ten dp more room`() {
        val plain = LineMark.Step(0, listOf(StepPart.Length(NoteValue.QUARTER)))
        assertEquals(StaffGeometry.markWidth(plain) + 10f, StaffGeometry.markWidth(plain.copy(sign = Accidental.SHARP)), 0.001f)
        assertEquals(StaffGeometry.markWidth(plain) + 10f, StaffGeometry.markWidth(plain.copy(sign = Accidental.NATURAL)), 0.001f)
        assertEquals(0f, StaffGeometry.signRoom(plain), 0.001f)
    }

    // ---- A step widens for its name (2026-12-17, four more languages, the user's pick B) ----

    @Test
    fun `a step's name room stands before its first head and widens it`() {
        val plain = LineMark.Step(0, listOf(StepPart.Length(NoteValue.QUARTER), LineMark.BarLine, StepPart.Length(NoteValue.HALF)))
        val roomy = plain.copy(nameRoom = 4f)
        val before = StaffGeometry.layout(plain)
        val after = StaffGeometry.layout(roomy)
        assertEquals(before.heads[0] + 4f, after.heads[0], 0.001f)
        assertEquals(before.heads[1] + 4f, after.heads[1], 0.001f)
        assertEquals(before.bars[0] + 4f, after.bars[0], 0.001f)
        assertEquals(StaffGeometry.markWidth(plain) + 4f, StaffGeometry.markWidth(roomy), 0.001f)
        assertEquals(before.headRoom + 4f, after.headRoom, 0.001f)
        assertEquals(4f, StaffGeometry.headRoom(roomy), 0.001f)
        val signed = roomy.copy(sign = Accidental.SHARP)
        assertEquals(StaffGeometry.ACCIDENTAL_ROOM + 4f, StaffGeometry.headRoom(signed), 0.001f)
        assertEquals(StaffGeometry.ACCIDENTAL_ROOM, StaffGeometry.signRoom(signed), 0.001f)
        assertEquals(StaffGeometry.markWidth(plain) + StaffGeometry.ACCIDENTAL_ROOM + 4f, StaffGeometry.markWidth(signed), 0.001f)
        assertEquals(before.heads[0] + StaffGeometry.ACCIDENTAL_ROOM + 4f, StaffGeometry.layout(signed).heads[0], 0.001f)
    }

    @Test
    fun `name rooms are only what a name lacks`() {
        val tune = listOf(note(67, HoldLength.QUARTER), note(66, HoldLength.QUARTER), rest(HoldLength.QUARTER), note(69, HoldLength.QUARTER))
        val line = StaffLine.of(score(tune, time = TimeSignature.FOUR_FOUR))
        fun rooms(width: Float, scale: Float) =
            nameRooms(line, tune, scale) { width }.marks.filterIsInstance<LineMark.Step>().map { it.nameRoom }
        // A letter (14 dp) fits the beat's room: nothing changes.
        assertEquals(listOf(0f, 0f, 0f, 0f), rooms(14f, 1f))
        // Sol⁴ (22 dp) wants 22 + 6 (the outline) + 1 (air) = 29 of the 26 a plain step gives; the signed F♯ has 36, the
        // rest has no name.
        assertEquals(listOf(3f, 0f, 0f, 3f), rooms(22f, 1f))
        // On a staff drawn at 0.8 the 29 dp are 36.25 staff units: the plain step lacks 10.25, the signed one 0.25.
        val small = rooms(22f, 0.8f)
        assertEquals(29f / 0.8f - 26f, small[0], 0.001f)
        assertEquals(29f / 0.8f - 36f, small[1], 0.001f)
        assertEquals(0f, small[2], 0.001f)
        // The beams and the slurs stay the line's own.
        val widened = nameRooms(line, tune, 1f) { 22f }
        assertTrue(widened.beams === line.beams && widened.slurs === line.slurs)
    }

    @Suppress("KotlinConstantConditions", "SimplifyBooleanWithConstants")
    @Test
    fun `the sign lies inside its own step's room`() =
        assertTrue(StaffGeometry.ACCIDENTAL_ROOM + StaffGeometry.HEAD_X - StaffGeometry.SIGN_X - StaffGeometry.SIGN_HALF_WIDTH >= 0f)

    @Test
    fun `the animal stands over a signed note's head, after its room`() {
        val tune = listOf(note(65, HoldLength.QUARTER), note(66, HoldLength.QUARTER))
        val lineMarks = StaffLine.of(score(tune, time = TimeSignature.FOUR_FOUR)).marks
        val starts = lineMarks.runningFold(0f) { x, mark -> x + StaffGeometry.markWidth(mark) }
        val animal = StaffAnimal(index = 1, emoji = "🐇", flash = { 0f }, at = Duration(0))
        assertEquals(starts[1] + 10f + StaffGeometry.HEAD_X, animalX(animal, tune, lineMarks, starts)!!, 0.001f)
    }

    /**
     * The slur layer's places (the final review, 2026-11-16): a signed note split at a bar line has its sign's room once,
     * before its first head, as `drawStep` draws it; its later heads stand where an unsigned split note's do, moved by the
     * room alone. Counted twice, a slur or the waiting arc ending on its second head hung 10 dp past it.
     */
    @Test
    fun `a split signed note's heads in the slur layer stand where they are drawn`() {
        fun headsOf(last: Int): List<Float> {
            val tune = listOf(note(60, HoldLength.QUARTER), note(62, HoldLength.QUARTER), note(64, HoldLength.QUARTER), note(last, HoldLength.HALF))
            val lineMarks = StaffLine.of(score(tune, time = TimeSignature.FOUR_FOUR)).marks
            val starts = lineMarks.runningFold(0f) { x, mark -> x + StaffGeometry.markWidth(mark) }
            return stepPlaces(lineMarks, starts).getValue(3).heads
        }
        val plain = headsOf(65)
        val signed = headsOf(66)
        assertEquals(2, signed.size)
        assertEquals(plain[0] + StaffGeometry.ACCIDENTAL_ROOM, signed[0], 0.001f)
        assertEquals(plain[1] + StaffGeometry.ACCIDENTAL_ROOM, signed[1], 0.001f)
    }

    /** A ledger line beside a sign starts clear of it (the final review): it ran 3 dp into C♯4's sharp. */
    @Test
    fun `a ledger line beside a sign starts clear of it, and still shows left of the head`() {
        assertEquals(StaffGeometry.LEDGER_HALF, StaffGeometry.ledgerLeft(signed = false), 0.001f)
        assertTrue(StaffGeometry.ledgerLeft(signed = true) <= StaffGeometry.SIGN_X - StaffGeometry.SIGN_HALF_WIDTH - 1f)
        assertTrue(StaffGeometry.ledgerLeft(signed = true) > StaffGeometry.HEAD_RX)
    }

    /**
     * A slur passes under the signs of the notes it reaches, as under their heads (the final review's look, 2026-11-16: it
     * ran through the foot of C♯4's sharp): the sign's ink reaches [StaffGeometry.SIGN_BELOW] under its head's center. The
     * sign is the second note's.
     */
    private fun assertTheSlurClearsTheSign(vararg midis: Int) {
        val tune = midis.mapIndexed { k, midi -> note(midi, HoldLength.EIGHTH, joined = k > 0) }
        val lineMarks = StaffLine.of(score(tune, time = TimeSignature.FOUR_FOUR)).marks
        val starts = lineMarks.runningFold(0f) { x, mark -> x + StaffGeometry.markWidth(mark) }
        val places = stepPlaces(lineMarks, starts)
        val curve = slurFor(StaffLine.of(score(tune)).slurs.single(), tune, places)
        val sign = places.getValue(1).heads.first() - StaffGeometry.SIGN_X
        val foot = StaffGeometry.yOf(Pitch.of(midis[1]).place) + StaffGeometry.SIGN_BELOW
        for (x in listOf(sign - 3f, sign, sign + 3f)) {
            assertTrue("under the sign at $x: ${lowestAt(curve, x)} against its foot $foot", lowestAt(curve, x) >= foot + 1f)
        }
    }

    @Test
    fun `a slur passes under the sign of a note inside it`() = assertTheSlurClearsTheSign(64, 66, 67)

    @Test
    fun `a slur passes under the sign of the note it ends on`() = assertTheSlurClearsTheSign(71, 73)

    @Test
    fun `a slur clears the sign of every black note, inside it, at its end and coming down onto it`() {
        val misses = mutableListOf<String>()
        for (black in listOf(61, 63, 66, 68, 70, 73, 75, 78, 80, 82)) {
            val runs = listOf("inside" to intArrayOf(black - 1, black, black + 1), "at its end" to intArrayOf(black - 1, black), "coming down" to intArrayOf(black + 3, black))
            for ((how, midis) in runs) {
                try {
                    assertTheSlurClearsTheSign(*midis)
                } catch (e: AssertionError) {
                    misses += "$how $black: ${e.message}"
                }
            }
        }
        assertTrue(misses.joinToString("\n"), misses.isEmpty())
    }


    // ---- The room over the staff for a tune above c³ (2026-11-18): every released number stands, the box gets taller ----

    @Test
    fun `the room over the staff fits the tune`() {
        fun room(vararg midi: Int) = StaffGeometry.roomOver(midi.map { note(it, HoldLength.QUARTER) })
        assertEquals(0f, StaffGeometry.roomOver(emptyList()))
        assertEquals(0f, room(60, 84))
        assertEquals(9f, room(86))
        assertEquals(18f, room(88))
        assertEquals("b3 (B♭6) on h3's place", 54f, room(94))
        assertEquals(54f, room(95))
        assertEquals(63f, room(72, 96))
        assertEquals(63f, StaffGeometry.HIGH_ROOM)
    }

    @Test
    fun `every note up to c4 stays inside the box with its own room`() {
        for (position in 0..21) {
            val room = maxOf(0, position - 14) * StaffGeometry.STEP
            val extent = noteExtent(position)
            assertTrue("position $position reaches ${extent.start + room}", extent.start + room >= -StaffGeometry.OVERFLOW_TOP)
        }
        // c⁴'s stem, with all the room, reaches where c³'s does with none.
        assertEquals(noteExtent(14).start, noteExtent(21).start + StaffGeometry.HIGH_ROOM)
    }

    @Test
    fun `the resting staff keeps the released height for every highest note`() {
        for (steps in 0..7) {
            val room = steps * StaffGeometry.STEP
            assertEquals("room $room", StaffGeometry.TOTAL_HEIGHT, (StaffGeometry.TOTAL_HEIGHT + room) * StaffGeometry.restingScale(room), 0.01f)
        }
        assertEquals(1f, StaffGeometry.restingScale(0f))
        assertEquals("up to d3, 3% smaller", 0.966f, StaffGeometry.restingScale(9f), 0.001f)
        assertEquals("up to g3, 12%", 0.877f, StaffGeometry.restingScale(36f), 0.001f)
        assertEquals("up to c4, 20%", 0.803f, StaffGeometry.restingScale(63f), 0.001f)
    }

    @Test
    fun `a taller box draws a high tune at full size while it has the room`() {
        // The A55's box, 292 dp (the released 257 and 35 to spare): up to f3 at full size, c4 9% smaller.
        assertEquals(1f, StaffGeometry.restingScale(0f, box = 292f))
        assertEquals(1f, StaffGeometry.restingScale(27f, box = 292f))
        assertEquals("up to g3 needs 293: almost", 0.997f, StaffGeometry.restingScale(36f, box = 292f), 0.001f)
        assertEquals(0.9125f, StaffGeometry.restingScale(63f, box = 292f), 0.0001f)
        // A box with all the room, on a taller phone: every tune at full size.
        assertEquals(1f, StaffGeometry.restingScale(63f, box = StaffGeometry.TOTAL_HEIGHT + StaffGeometry.HIGH_ROOM))
    }

    @Test
    fun `a tune up to c3 runs as before, and one above it no taller`() {
        assertEquals(RunningStaffScale, StaffGeometry.runningScale(0f))
        for (steps in 0..7) {
            val room = steps * StaffGeometry.STEP
            assertTrue("room $room", (StaffGeometry.TOTAL_HEIGHT + room) * StaffGeometry.runningScale(room) <= StaffGeometry.TOTAL_HEIGHT * RunningStaffScale + 0.01f)
        }
        assertEquals(1.07f, StaffGeometry.runningScale(63f), 0.005f)
    }

    @Test
    fun `the running animal covers at most four dp of the top note's head at every scale, and its hop stays in the box`() {
        assertEquals("as before over a tune up to c3", StaffGeometry.ANIMAL_Y, StaffGeometry.animalY(RunningStaffScale))
        // Every scale a running staff takes, upright or on its side. The highest note of a box with its room stands where c³ does.
        val topNote = StaffGeometry.yOf(14) - StaffGeometry.HEAD_RY - 0.25f - StaffGeometry.HEAD_AIR
        var step = 0
        while (0.9f + step * 0.01f <= RunningStaffScale + 0.001f) {
            val s = 0.9f + step * 0.01f
            val half = StaffGeometry.ANIMAL_SIZE * s / 2
            val y = StaffGeometry.animalY(s)
            assertTrue("scale $s: its hop leaves the box at $y", y - half - 8f >= -0.01f)
            assertTrue("scale $s: it covers ${y + half - topNote * s} dp of the top head", y + half - topNote * s <= 4f + 0.01f)
            step++
        }
        assertEquals("over a tune up to c4, as high as its hop allows", 20.86f, StaffGeometry.animalY(StaffGeometry.runningScale(63f)), 0.05f)
    }

    // ---- The staff's symbols from the music font (spec 2026-11-24-flute-staff-music-symbols-design.md, part 3) ----

    @Test
    fun `the heads, stems and dots are the font's at their shares`() {
        assertEquals(9.558f, StaffGeometry.HEAD_RX, 0.01f)
        assertEquals(8.1f, StaffGeometry.HEAD_RY, 0.01f)
        assertEquals(10.634f, StaffGeometry.WHOLE_RX, 0.01f)
        assertEquals(6.3f, StaffGeometry.WHOLE_RY, 0.01f)
        assertEquals(8.558f, StaffGeometry.STEM_X, 0.01f)
        assertEquals(3.6f, StaffGeometry.DOT_RADIUS, 0.01f)
    }

    @Test
    fun `the clef is the font's at its share, to its right edge`() {
        assertEquals(38.65f, StaffGeometry.CLEF_RIGHT, 0.01f)
    }

    /**
     * The figures' ink must not reach under the notes' row, which starts at NOTES_CLIP, nor meet the clef: they stand in
     * the middle between, with air each side (a note scrolled to the row's left edge sat 0.2 dp from the 4 at x 50).
     */
    @Suppress("KotlinConstantConditions", "SimplifyBooleanWithConstants")
    @Test
    fun `the time signature's figures stand clear of the clef and of the notes' row`() {
        val notesAir = StaffGeometry.NOTES_CLIP - (StaffGeometry.SIGNATURE_X + StaffGeometry.SIGNATURE_FIGURE_HALF)
        val clefAir = StaffGeometry.SIGNATURE_X - StaffGeometry.SIGNATURE_FIGURE_HALF - StaffGeometry.CLEF_RIGHT
        assertTrue("air before the notes' row: $notesAir", notesAir >= 2f)
        assertTrue("air after the clef: $clefAir", clefAir >= 2f)
        assertEquals("in the middle", clefAir, notesAir, 0.01f)
    }

    // The key signature (stage 2): between the clef and the time figures, as a book prints it.

    @Test
    fun `no key signature moves nothing`() {
        assertEquals(0f, StaffGeometry.keyRoom(KeySignature.NONE))
        assertEquals(StaffGeometry.NOTES_START, StaffGeometry.notesStart(KeySignature.NONE))
        assertEquals(StaffGeometry.NOTES_CLIP, StaffGeometry.notesClip(KeySignature.NONE))
        assertEquals(StaffGeometry.SIGNATURE_X, StaffGeometry.signatureX(KeySignature.NONE))
        assertTrue(StaffGeometry.keySigns(KeySignature.NONE).isEmpty())
    }

    @Test
    fun `three sharps take thirty dp`() = assertEquals(StaffGeometry.NOTES_START + 30f, StaffGeometry.notesStart(KeySignature(3)))

    @Test
    fun `sharps stand on F, C and G, flats on B and E`() {
        assertEquals(listOf(10, 7, 11), StaffGeometry.keySigns(KeySignature(3)).map { it.place })
        assertEquals(listOf(Accidental.SHARP), StaffGeometry.keySigns(KeySignature(3)).map { it.sign }.distinct())
        assertEquals(listOf(6, 9), StaffGeometry.keySigns(KeySignature(-2)).map { it.place })
        assertEquals(listOf(Accidental.FLAT), StaffGeometry.keySigns(KeySignature(-2)).map { it.sign }.distinct())
    }

    /** Since 2026-12-02 a file may bring any key to seven signs: they stand where a treble clef book writes them. */
    @Test
    fun `seven sharps and seven flats take seventy dp, each on its letter's place`() {
        assertEquals(StaffGeometry.NOTES_START + 70f, StaffGeometry.notesStart(KeySignature(7)))
        assertEquals(StaffGeometry.NOTES_START + 70f, StaffGeometry.notesStart(KeySignature(-7)))
        assertEquals(listOf(10, 7, 11, 8, 5, 9, 6), StaffGeometry.keySigns(KeySignature(7)).map { it.place }) // F C G D A E B
        assertEquals(listOf(6, 9, 5, 8, 4, 7, 3), StaffGeometry.keySigns(KeySignature(-7)).map { it.place }) // B E A D G C F
        val xs = StaffGeometry.keySigns(KeySignature(7)).map { it.x }
        assertEquals("each sign a room of its own", xs.sorted().distinct(), xs)
        // A 360 dp phone's staff, upright: the tab's side room (20 dp) and the stage's padding (16 dp) off each side. At
        // rest more than five beats of notes still show after seven signs (the final review of 2026-12-02; running, at
        // 4/3, less than a beat shows ahead of the animal: known, and seven signs are past Grade 5).
        val staff = 360f - 2 * 20f - 2 * 16f
        assertTrue("room for notes: ${staff - StaffGeometry.notesClip(KeySignature(7))}", staff - StaffGeometry.notesClip(KeySignature(7)) > 5 * StaffGeometry.BEAT_WIDTH)
    }

    @Test
    fun `the last sign ends before the time figures begin`() {
        for (fifths in KeySignature.WRITTEN) {
            val key = KeySignature(fifths)
            val last = StaffGeometry.keySigns(key).lastOrNull() ?: continue
            assertTrue("key $fifths", last.x + StaffGeometry.KEY_SIGN_ROOM / 2 <= StaffGeometry.signatureX(key) - StaffGeometry.SIGNATURE_FIGURE_HALF)
        }
    }

    private fun signHalfWidths() = listOf(MusicSymbols.SHARP_WIDTH, MusicSymbols.FLAT_WIDTH, MusicSymbols.NATURAL_WIDTH)
        .map { it * StaffGeometry.LINE_GAP * StaffGeometry.SIGN_SHARE / 2 }

    /**
     * The flag hangs right of its stem no further than [StaffGeometry.FLAG_RIGHT] from its head, and never above the stem's
     * top, so checking across is enough at every interval: the next head stands a beat on, a signed one's sign before it.
     */
    @Suppress("KotlinConstantConditions", "SimplifyBooleanWithConstants")
    @Test
    fun `an eighth's flag keeps clear of the next step`() {
        val nextHead = StaffGeometry.BEAT_WIDTH - StaffGeometry.HEAD_RX - StaffGeometry.HEAD_AIR / 2
        assertTrue("to the next head: ${nextHead - StaffGeometry.FLAG_RIGHT}", StaffGeometry.FLAG_RIGHT + 2.5f <= nextHead)
        signHalfWidths().forEach { half ->
            val nextSign = StaffGeometry.BEAT_WIDTH + StaffGeometry.ACCIDENTAL_ROOM - StaffGeometry.SIGN_X - half
            assertTrue("to a sign $half wide each side: ${nextSign - StaffGeometry.FLAG_RIGHT}", StaffGeometry.FLAG_RIGHT + 0.5f <= nextSign)
        }
    }

    /** Boxes: the shapes keep 1.1 dp. */
    @Test
    fun `a whole head keeps clear of its own sign`() {
        signHalfWidths().forEach { half ->
            assertTrue("a sign $half wide each side", StaffGeometry.SIGN_X - half - StaffGeometry.WHOLE_RX >= 0.9f)
        }
    }

    @Test
    fun `a sign fits today's half width and its foot is counted`() {
        signHalfWidths().forEach { assertTrue("$it", it <= StaffGeometry.SIGN_HALF_WIDTH) }
        val share = StaffGeometry.LINE_GAP * StaffGeometry.SIGN_SHARE
        assertTrue(StaffGeometry.SIGN_BELOW >= MusicSymbols.SHARP_DROP * share)
        assertTrue(StaffGeometry.SIGN_BELOW >= MusicSymbols.NATURAL_DROP * share)
        assertTrue(StaffGeometry.SIGN_BELOW >= MusicSymbols.FLAT_DROP * share)
    }

    /** The half and the whole rest's block about the width drawn before the font (15 dp), and a dotted half rest's dot clear of it. */
    @Test
    fun `a half rest is today's width and its dot keeps clear of it`() {
        val block = MusicSymbols.REST_BLOCK_WIDTH * StaffGeometry.LINE_GAP * StaffGeometry.REST_BLOCK_SHARE
        assertEquals("the block's width", 15f, block, 1f)
        val gap = StaffGeometry.REST_DOT_X - StaffGeometry.DOT_RADIUS - block / 2
        assertTrue("the dot is $gap from the block", gap >= 1.5f)
    }

    // ---- Beams (2026-11-25): along the stems' tops, as a book lays them, never higher than today's stems ----

    /** Today's stem top of a note at staff [position]. */
    private fun topAt(position: Int) = StaffGeometry.yOf(position) - StaffGeometry.STEM_REACH

    private fun top(midi: Int) = topAt(Pitch.of(midi).place)

    @Test
    fun `two eighths a step apart are beamed along their stems`() {
        val line = StaffGeometry.beamLine(listOf(0f to top(65), 29f to top(67)))
        assertEquals(top(65), line.y0, 0.001f)
        assertEquals(top(67), line.y1, 0.001f)
    }

    @Test
    fun `a beam slants at most a staff space, from its higher note`() {
        val line = StaffGeometry.beamLine(listOf(0f to top(60), 29f to top(72)))
        assertEquals(top(72), line.y1, 0.001f)
        assertEquals(StaffGeometry.LINE_GAP, line.y0 - line.y1, 0.001f)
    }

    @Test
    fun `a beam lies flat when a middle note is the highest`() {
        val line = StaffGeometry.beamLine(listOf(0f to top(64), 29f to top(72), 58f to top(65)))
        assertEquals(top(72), line.y0, 0.001f)
        assertEquals(top(72), line.y1, 0.001f)
    }

    @Test
    fun `no beamed stem is shorter than today's and none reaches higher than its group's highest`() {
        val places = 0..21 // c¹ to c⁴
        val groups = places.flatMap { a -> places.map { b -> listOf(a, b) } } +
            places.flatMap { a -> places.flatMap { b -> places.map { c -> listOf(a, b, c) } } } +
            // Four stems, as 2/2 beams them: every other place keeps the count in hand.
            places.step(2).let { p -> p.flatMap { a -> p.flatMap { b -> p.flatMap { c -> p.map { d -> listOf(a, b, c, d) } } } } }
        // The gaps between stems: a slot (29 dp), or a slot and a sign's room before the next head (39 dp).
        val gaps = listOf(StaffGeometry.BEAT_WIDTH, StaffGeometry.BEAT_WIDTH + StaffGeometry.ACCIDENTAL_ROOM)
        for (group in groups) {
            for (mask in 0 until (1 shl (group.size - 1))) {
                var x = 0f
                val stems = group.mapIndexed { k, position ->
                    if (k > 0) x += gaps[(mask shr (k - 1)) and 1]
                    x to topAt(position)
                }
                val line = StaffGeometry.beamLine(stems)
                for ((at, top) in stems) assertTrue("$group $mask at $at", line.yAt(at) <= top + 0.001f)
                assertTrue("$group $mask", minOf(line.y0, line.y1) >= stems.minOf { it.second } - 0.001f)
            }
        }
    }

    @Test
    fun `a beamed sharp's stem stands at its head`() {
        val tune = listOf(note(65, HoldLength.EIGHTH), note(66, HoldLength.EIGHTH))
        val lineMarks = StaffLine.of(score(tune, time = TimeSignature.FOUR_FOUR)).marks
        val starts = lineMarks.runningFold(0f) { x, mark -> x + StaffGeometry.markWidth(mark) }
        val places = stepPlaces(lineMarks, starts)
        val stems = beamStems(StaffLine.of(score(tune, time = TimeSignature.FOUR_FOUR)).beams.single(), tune, places)
        assertEquals(places.getValue(1).heads[0] + StaffGeometry.STEM_X, stems[1].first, 0.001f)
        assertEquals(starts[1] + StaffGeometry.ACCIDENTAL_ROOM + StaffGeometry.HEAD_X + StaffGeometry.STEM_X, stems[1].first, 0.001f)
        assertEquals(top(66), stems[1].second, 0.001f)
    }

    @Test
    fun `item starts fall on the whole pixels the row lays its items at`() {
        val marks = StaffLine.of(score(List(8) { note(60 + it, HoldLength.EIGHTH) }, time = TimeSignature.FOUR_FOUR)).marks
        for ((scale, density) in listOf(4f / 3 to 2.625f, 1.19f to 2.625f, 1f to 2.625f, 1f to 3.3f)) {
            val starts = StaffGeometry.itemStarts(marks, scale, density)
            var px = 0
            marks.forEachIndexed { k, mark ->
                assertEquals("$scale x $density, mark $k", px.toFloat(), starts[k] * scale * density, 0.001f)
                px += (StaffGeometry.markWidth(mark) * scale * density).roundToInt()
            }
            assertEquals(px.toFloat(), starts.last() * scale * density, 0.001f)
        }
    }

    @Test
    fun `a beamed stem reaches the beam's top edge at its own x`() {
        val tune = listOf(note(60, HoldLength.EIGHTH), note(67, HoldLength.EIGHTH))
        val marks = StaffLine.of(score(tune, time = TimeSignature.FOUR_FOUR)).marks
        val places = stepPlaces(marks, StaffGeometry.itemStarts(marks, 4f / 3, 2.625f))
        val beam = beamPlaces(StaffLine.of(score(tune, time = TimeSignature.FOUR_FOUR)).beams, tune, places).single()
        assertEquals(2, beam.tops.size)
        for ((piece, top) in beam.tops) {
            val x = places.getValue(piece.step).heads[piece.piece] + StaffGeometry.STEM_X
            assertEquals(beam.line.yAt(x), top, 0.001f)
        }
        // c¹ is the lower note: its stem grows up to the beam, past today's top.
        assertTrue(beam.tops.getValue(hr.bertlab.fluteassistant.domain.engrave.BeamedPiece(0, 0)) < top(60))
    }

    // ---- Sixteenths (2026-11-25): the second beam, the hooks, the flags ----

    /** The one beam over [tune] in 4/4, laid out at rest. */
    private fun beamOver(tune: List<LineItem>, signature: TimeSignature = TimeSignature.FOUR_FOUR): Pair<BeamPlace, Map<Int, StepPlace>> {
        val marks = StaffLine.of(score(tune, time = signature)).marks
        val places = stepPlaces(marks, marks.runningFold(0f) { x, mark -> x + StaffGeometry.markWidth(mark) })
        return beamPlaces(StaffLine.of(score(tune, time = signature)).beams, tune, places).single() to places
    }

    private fun stemX(places: Map<Int, StepPlace>, step: Int, piece: Int = 0) = places.getValue(step).heads[piece] + StaffGeometry.STEM_X

    @Test
    fun `the second beam lies under the first, the gap and a beam's thickness down, all along`() {
        // Bravura's own spacing between beams (engravingDefaults.beamSpacing, a quarter of a staff space).
        assertEquals(0.25f * StaffGeometry.LINE_GAP, StaffGeometry.BEAM_GAP, 0.001f)
        val (beam, places) = beamOver(listOf(note(60, HoldLength.SIXTEENTH), note(64, HoldLength.SIXTEENTH), note(67, HoldLength.SIXTEENTH), note(72, HoldLength.SIXTEENTH)))
        val half = StaffGeometry.STEM_WIDTH / 2
        assertEquals(listOf(stemX(places, 0) - half to stemX(places, 3) + half), beam.seconds)
        for (x in listOf(beam.left, (beam.left + beam.right) / 2, beam.right)) {
            assertEquals(beam.line.yAt(x) + StaffGeometry.BEAM_THICKNESS + StaffGeometry.BEAM_GAP, StaffGeometry.secondBeamTop(beam.line, x), 0.001f)
        }
        // An eighth and two sixteenths: the second beam over the sixteenths only.
        val (mixed, at) = beamOver(listOf(note(60, HoldLength.EIGHTH), note(62, HoldLength.SIXTEENTH), note(64, HoldLength.SIXTEENTH)))
        assertEquals(listOf(stemX(at, 1) - half to stemX(at, 2) + half), mixed.seconds)
    }

    @Test
    fun `a hook is one head wide and points the way its value says`() {
        assertEquals(2 * StaffGeometry.HEAD_RX, StaffGeometry.BEAM_HOOK, 0.001f)
        val half = StaffGeometry.STEM_WIDTH / 2
        // A sixteenth and a dotted eighth: the sixteenth's hook points forward, to the note it goes with.
        val (snap, places) = beamOver(listOf(note(60, HoldLength.SIXTEENTH), note(62, HoldLength.QUARTER)))
        assertEquals(listOf(stemX(places, 0) - half to stemX(places, 0) + StaffGeometry.BEAM_HOOK), snap.seconds)
        // A dotted eighth (a tail over the bar line) and a sixteenth: backward.
        val dotted = listOf(
            note(60, HoldLength.HALF), note(60, HoldLength.QUARTER), note(60, HoldLength.EIGHTH),
            note(60, HoldLength.SIXTEENTH), note(62, HoldLength.QUARTER), note(64, HoldLength.SIXTEENTH),
        )
        val marks = StaffLine.of(score(dotted, time = TimeSignature.FOUR_FOUR)).marks
        val at = stepPlaces(marks, marks.runningFold(0f) { x, mark -> x + StaffGeometry.markWidth(mark) })
        val tail = beamPlaces(StaffLine.of(score(dotted, time = TimeSignature.FOUR_FOUR)).beams, dotted, at).last()
        assertEquals(listOf(stemX(at, 5) - StaffGeometry.BEAM_HOOK to stemX(at, 5) + half), tail.seconds)
    }

    /** The first beam's ends and its second beam's span, which `beamPath` draws from (the band tests held `left` until 2026-11-30). */
    @Test
    fun `a beam runs from half a stem before its first stem to half a stem past its last, its second beam too`() {
        val half = StaffGeometry.STEM_WIDTH / 2
        // c¹ d¹ e¹ f¹ as sixteenths: one beam, and a second under all of it.
        val (beam, places) = beamOver(listOf(60, 62, 64, 65).map { note(it, HoldLength.SIXTEENTH) })
        assertEquals(stemX(places, 0) - half, beam.left, 0.001f)
        assertEquals(stemX(places, 3) + half, beam.right, 0.001f)
        assertEquals(listOf(beam.left to beam.right), beam.seconds)
    }

    // ---- The yellow rectangle behind the current step (2026-12-12), where a ring (and a disc before it) was ----

    @Suppress("KotlinConstantConditions", "SimplifyBooleanWithConstants")
    @Test
    fun `the lit rectangle starts just over the top line, or over a head or a breath's face higher than that`() {
        assertEquals(StaffGeometry.TOP_LINE_Y - 6f, StaffGeometry.litTop(null))
        for (position in StaffNotes.ALL.indices) {
            val head = StaffGeometry.yOf(position)
            val top = StaffGeometry.litTop(head)
            assertTrue("position $position: the rectangle's top $top", top <= StaffGeometry.BAND_TOP && top <= head - StaffGeometry.LIT_AIR)
            // As high as it must be and no higher: the top line's air, or the head's.
            assertEquals(minOf(StaffGeometry.BAND_TOP, head - StaffGeometry.LIT_AIR), top)
        }
        // Over the staff it reaches as far over a head as the ring did, 16 dp, well clear of the head's top.
        assertEquals(16f, StaffGeometry.LIT_AIR)
        assertTrue(StaffGeometry.HEAD_RY + 2f <= StaffGeometry.LIT_AIR)
        val face = StaffGeometry.BREATH_FACE_Y
        assertTrue("a chosen breath's face inside it", StaffGeometry.litTop(face) <= face - StaffGeometry.BREATH_FACE_SIZE / 2 - 2f)
    }

    @Suppress("KotlinMisorderedAssertEqualsArguments")
    @Test
    fun `the lit rectangle ends under the names, or with no names row just under the staff or a head lower than that`() {
        assertEquals(StaffGeometry.NAMES_TOP + StaffGeometry.PILL_HEIGHT + 6f, StaffGeometry.litBottom(null, 0f, namesRow = true))
        assertEquals(StaffGeometry.BAND_BOTTOM + 24f, StaffGeometry.litBottom(StaffGeometry.yOf(0), 24f, namesRow = true))
        assertEquals(StaffGeometry.BOTTOM_LINE_Y + 6f, StaffGeometry.litBottom(null, 0f, namesRow = false))
        assertEquals(StaffGeometry.BOTTOM_LINE_Y + 6f, StaffGeometry.litBottom(StaffGeometry.yOf(10), 0f, namesRow = false))
        val c1 = StaffGeometry.yOf(0)
        assertEquals(c1 + StaffGeometry.LIT_AIR, StaffGeometry.litBottom(c1, 0f, namesRow = false))
        // c¹'s yellow stays in the room under the box, where its ring stood.
        assertTrue(StaffGeometry.litBottom(c1, 0f, namesRow = false) <= StaffGeometry.HEIGHT + StaffGeometry.OVERFLOW_BOTTOM)
        // With no names row the room under the staff moves nothing it covers down: a loudness mark elsewhere in the tune
        // (the room at 22) leaves an e² step's foot just under the staff and c¹'s under its head (the review of 2026-12-12).
        assertEquals(StaffGeometry.BOTTOM_LINE_Y + 6f, StaffGeometry.litBottom(StaffGeometry.yOf(9), 22f, namesRow = false))
        assertEquals(c1 + StaffGeometry.LIT_AIR, StaffGeometry.litBottom(c1, 22f, namesRow = false))
    }

    /** With no names row the rectangle covers the step's own marks under the staff, and never reaches past its box. */
    @Test
    fun `with no names row the lit rectangle ends under the step's own marks under the staff`() {
        val f1 = n(65, 4).copy(marks = Marks(setOf(Articulation.STACCATO, Articulation.ACCENT)))
        val foot = MarkGeometry.marksFoot(f1)!!
        assertTrue("the marks reach under the staff's air: $foot", foot + 6f > StaffGeometry.BOTTOM_LINE_Y + 6f)
        assertEquals(foot + 6f, StaffGeometry.litBottom(StaffGeometry.yOf(3), 0f, namesRow = false, marksFoot = foot))
        // With the names row the marks stand inside it anyway.
        assertEquals(StaffGeometry.BAND_BOTTOM, StaffGeometry.litBottom(StaffGeometry.yOf(3), 0f, namesRow = true, marksFoot = foot))
        // Marks kept only NAMES_AIR over the names: the foot stops at the step's box.
        val low = StaffGeometry.NAMES_TOP - MarkGeometry.NAMES_AIR
        assertEquals(StaffGeometry.NAMES_TOP, StaffGeometry.litBottom(null, 0f, namesRow = false, marksFoot = low))
        assertEquals(StaffGeometry.NAMES_TOP + 10f, StaffGeometry.litBottom(null, 10f, namesRow = false, marksFoot = low + 10f))
    }

    /** Every rest stands wholly inside the rectangle, from its top to its foot with no names row (the least of them). */
    @Test
    fun `a lit rest stands inside its rectangle`() {
        val m = StaffGeometry.MIDDLE_LINE_Y
        val symbol = StaffGeometry.LINE_GAP * StaffGeometry.REST_SHARE
        val block = StaffGeometry.LINE_GAP * StaffGeometry.REST_BLOCK_SHARE
        val hangs = m - StaffGeometry.LINE_GAP
        val rests = mapOf(
            "the sixteenth" to (m - MusicSymbols.REST_SIXTEENTH_RISE * symbol)..(m + MusicSymbols.REST_SIXTEENTH_DROP * symbol),
            "the quarter" to (m - MusicSymbols.REST_QUARTER_RISE * symbol)..(m + MusicSymbols.REST_QUARTER_DROP * symbol),
            "the half" to (m - MusicSymbols.REST_HALF_RISE * block)..(m + MusicSymbols.REST_HALF_DROP * block),
            "the whole" to (hangs - MusicSymbols.REST_WHOLE_RISE * block)..(hangs + MusicSymbols.REST_WHOLE_DROP * block),
        )
        val inside = StaffGeometry.litTop(null)..StaffGeometry.litBottom(null, 0f, namesRow = false)
        for ((name, reach) in rests) {
            assertTrue("$name rest, $reach, inside $inside", reach.start >= inside.start + 2f && reach.endInclusive <= inside.endInclusive - 2f)
        }
    }

    @Suppress("KotlinConstantConditions", "SimplifyBooleanWithConstants")
    @Test
    fun `the rectangle's corners and a name pill's are nearly square, a fifth of the pill's height`() {
        assertEquals(7f, StaffGeometry.PILL_RADIUS)
        assertEquals("every name pill's share", NamePill.corner(StaffGeometry.PILL_HEIGHT), StaffGeometry.PILL_RADIUS)
        assertEquals(StaffGeometry.PILL_RADIUS, StaffGeometry.BAND_RADIUS)
        assertTrue(StaffGeometry.PILL_RADIUS <= StaffGeometry.PILL_HEIGHT / 5)
    }

    @Suppress("KotlinConstantConditions", "SimplifyBooleanWithConstants")
    @Test
    fun `a sixteenth's flags keep clear of the next step and nothing it draws reaches over the room above the staff`() {
        val nextHead = StaffGeometry.BEAT_WIDTH - StaffGeometry.HEAD_RX - StaffGeometry.HEAD_AIR / 2
        assertTrue("to the next head: ${nextHead - StaffGeometry.FLAG_SIXTEENTH_RIGHT}", StaffGeometry.FLAG_SIXTEENTH_RIGHT + 2f <= nextHead)
        // The flags hang from the stem's top, as the eighth's; the second beam hangs under the first, so the room above
        // the staff (noteExtent, OVERFLOW_TOP) is the eighth's.
        val flagRise = MusicSymbols.FLAG_SIXTEENTH_RISE * StaffGeometry.LINE_GAP * StaffGeometry.FLAG_SHARE
        assertTrue("the flags' rise $flagRise stays under the stem's round end", flagRise <= StaffGeometry.STEM_WIDTH / 2)
    }

    /**
     * A dotted value's dot (since the final review of 2026-11-25: a dotted eighth's ran 1.6 dp into a bar line after it and
     * 3.6 dp into the next note's sharp) keeps clear of whatever comes next: a bar line, a black or a whole head, a sign.
     */
    @Test
    fun `a dotted value's dot keeps clear of what follows it`() {
        val dotRight = StaffGeometry.HEAD_X + StaffGeometry.DOT_X + StaffGeometry.DOT_RADIUS
        for (length in NoteValue.entries.filter { it.dotted }) {
            val slot = StaffGeometry.slotWidth(length)
            val barLine = slot + StaffGeometry.BAR_SLOT / 2 - StaffGeometry.BAR_LINE_WIDTH / 2
            val blackHead = slot + StaffGeometry.HEAD_X - StaffGeometry.HEAD_RX - StaffGeometry.HEAD_AIR / 2
            val wholeHead = slot + StaffGeometry.HEAD_X - StaffGeometry.WHOLE_RX - StaffGeometry.HEAD_AIR / 2
            for ((what, left) in listOf("a bar line" to barLine, "a head" to blackHead, "a whole head" to wholeHead)) {
                assertTrue("$length's dot to $what: ${left - dotRight}", left - dotRight >= 1f)
            }
            signHalfWidths().forEach { half ->
                val sign = slot + StaffGeometry.ACCIDENTAL_ROOM + StaffGeometry.HEAD_X - StaffGeometry.SIGN_X - half
                assertTrue("$length's dot to a sign $half wide each side: ${sign - dotRight}", sign - dotRight >= 1f)
            }
        }
    }

    /**
     * A key held on the third press of a tie of whole notes (the final review of 2026-11-25): the merged note is wider
     * than the writing staff's row, so the staff follows the held piece's head as it follows the walking animal.
     */
    @Test
    fun `the staff follows the head a held key grows on a long tie`() {
        // The three tied wholes are one note, step 1, since 2026-11-26: the key held grows that note.
        val written = score(listOf(note(60, HoldLength.QUARTER)) + List(3) { note(62, HoldLength.WHOLE, joined = it > 0) })
        val tune = written.line.items
        val lineMarks = StaffLine.of(written).marks
        val starts = lineMarks.runningFold(0f) { x, mark -> x + StaffGeometry.markWidth(mark) }
        val at = lineMarks.indexOfFirst { it is LineMark.Step && it.index == 1 }
        val mark = lineMarks[at] as LineMark.Step
        val x = heldX(1, tune, lineMarks, starts)!!
        assertEquals(starts[at] + StaffGeometry.layout(mark).heads.last(), x, 0.001f)
        val anchor = StaffLine.anchor(lineMarks, tune, 1)
        assertTrue("past a 282 dp row", StaffGeometry.followScroll(starts[anchor], x, 282f, 1f) > 0f)
        assertEquals("nothing held, nothing followed", null, heldX(null, tune, lineMarks, starts))
    }

    // The room under the staff (since 2026-12-09, spec `2026-12-09-flute-marks-and-dynamics-design.md`, "The room under the
    // staff" and "Answered after the builder's check").

    @Test
    fun `the writing scale counts the rise`() {
        // A box of 292 and the writing screen's 257, a highest note at e2, g2, c3 and c4, with the full 24 dp under the
        // staff. Since 2026-12-10 the toggle stands over the box upright, so the box's room alone sets the scale,
        // box / (257 + room over + 24); the spec's table (0.89 to 0.62) counted the toggle in the box too.
        val table = listOf(9 to (1f to 0.91f), 11 to (1f to 0.91f), 14 to (1f to 0.91f), 21 to (0.85f to 0.75f))
        for ((place, scales) in table) {
            val needed = ((place - 14) * StaffGeometry.STEP).coerceIn(0f, StaffGeometry.HIGH_ROOM)
            for ((box, expected) in listOf(292f to scales.first, 257f to scales.second)) {
                val fit = StaffGeometry.fit(false, 1f, box, needed, under = 24f)
                assertEquals("place $place in $box", expected, fit.scale, 0.01f)
                assertEquals(24f, fit.under)
                // The box keeps its height, so the keys under it never move.
                assertEquals(box, (StaffGeometry.TOTAL_HEIGHT + fit.room + fit.under) * fit.scale, 0.01f)
            }
        }
    }

    @Test
    fun `a tune with no marks has the scale of before`() {
        val random = kotlin.random.Random(61)
        repeat(500) {
            val box = 257f + random.nextInt(64)
            val top = if (random.nextInt(5) == 0) null else random.nextInt(22)
            val needed = top?.let { ((it - 14) * StaffGeometry.STEP).coerceIn(0f, StaffGeometry.HIGH_ROOM) } ?: 0f
            // The box's room alone since 2026-12-10, the toggle standing over the box upright.
            val scale = StaffGeometry.restingScale(needed, box)
            assertEquals(StaffGeometry.Fit(scale, box / scale - StaffGeometry.TOTAL_HEIGHT), StaffGeometry.fit(false, 1f, box, needed))
            assertEquals(scale, StaffGeometry.fit(false, 1f, box, needed, under = 0f).scale)
        }
        // A tune with no mark: no room under, and the room over it as its highest note says.
        val tune = listOf(n(60, 4), n(96, 4))
        assertEquals(0f, MarkGeometry.under(tune))
        assertEquals(StaffGeometry.HIGH_ROOM, StaffGeometry.roomOver(tune))
    }

    @Test
    fun `the names keep their floor at 0_62`() {
        assertEquals(17f, StaffGeometry.nameSize(1f))
        assertEquals(17f * 0.66f, StaffGeometry.nameSize(0.66f), 0.0001f)
        assertEquals(StaffGeometry.NAME_FLOOR, StaffGeometry.nameSize(0.62f))
        assertEquals(11f, StaffGeometry.NAME_FLOOR)
    }

    /**
     * c¹ with a fermata beamed to g²: c¹'s stem grows up to the beam, which stands where g²'s stem ends. The fermata stood
     * over c¹'s own stem's top, on the staff: through the grown stem, under the beam (the review of 2026-12-22).
     */
    @Test
    fun `a fermata over a beamed note clears the beam all along its width`() {
        val tune = listOf(n(60, 2).copy(marks = Marks(fermata = true)), n(79, 2), n(60, 4))
        val (beam, places) = beamOver(tune)
        val over = fermataBeams(listOf(beam), tune, places)
        assertEquals("only the step with the fermata", setOf(0), over.keys)
        val foot = MarkGeometry.fermataTop(tune[0], over.getValue(0))!! + MarkGeometry.fermataHeight()
        val head = places.getValue(0).heads.last()
        val half = MarkGeometry.fermataWidth() / 2
        var x = head - half
        while (x <= head + half) {
            if (x in beam.left..beam.right) {
                assertTrue("at $x the fermata's foot $foot is over the beam ${beam.line.yAt(x)}", foot <= beam.line.yAt(x) - MarkGeometry.FERMATA_AIR + 0.001f)
            }
            x += 1f
        }
        // A fermata on the group's highest note, whose stem is today's, stands where it stood.
        val high = listOf(n(60, 2), n(79, 2).copy(marks = Marks(fermata = true)), n(60, 4))
        val (highBeam, highPlaces) = beamOver(high)
        assertEquals(MarkGeometry.fermataTop(high[1])!!, MarkGeometry.fermataTop(high[1], fermataBeams(listOf(highBeam), high, highPlaces)[1])!!, 0.001f)
    }

    /** The room over the staff is asked before the row is laid out: it counts such a fermata over its group's highest stem, which no beam stands over. */
    @Test
    fun `roomOver counts a fermata over a beamed note's beam`() {
        val tune = score(listOf(n(60, 2).copy(marks = Marks(fermata = true)), n(96, 2), n(60, 4)))
        // To the stem's edge, as a fermata over c⁴ itself counts its stem: the beam's corner past its end stem is under it.
        val c4Stem = StaffGeometry.yOf(Pitch.of(96).place) - StaffGeometry.STEM_REACH - StaffGeometry.STEM_WIDTH / 2
        val top = MarkGeometry.fermataTop(tune.line.items[0], c4Stem)!!
        assertTrue("the fermata reaches over the box: $top", -StaffGeometry.OVERFLOW_TOP - top > StaffGeometry.HIGH_ROOM)
        assertEquals(-StaffGeometry.OVERFLOW_TOP - top, StaffGeometry.roomOver(tune), 0.001f)
        // With no beam the score's room is its line's.
        val plain = score(listOf(n(84, 4).copy(marks = Marks(fermata = true)), n(60, 4)))
        assertEquals(StaffGeometry.roomOver(plain.line.items), StaffGeometry.roomOver(plain), 0f)
    }

    @Test
    fun `roomOver counts a fermata over a high stem`() {
        val c3 = n(84, 4).copy(marks = Marks(fermata = true))
        val room = StaffGeometry.roomOver(listOf(c3))
        assertEquals(-StaffGeometry.OVERFLOW_TOP - MarkGeometry.fermataTop(c3)!!, room, 0.001f)
        assertTrue(room > 0f)
        val c4 = n(96, 4).copy(marks = Marks(fermata = true))
        assertEquals(StaffGeometry.HIGH_ROOM + MarkGeometry.FERMATA_AIR + MarkGeometry.fermataHeight(), StaffGeometry.roomOver(listOf(c4)), 0.001f)
        // A fermata over a low note needs no room over the staff.
        assertEquals(0f, StaffGeometry.roomOver(listOf(n(60, 4).copy(marks = Marks(fermata = true)))))
    }

    @Test
    fun `on its side the writing staff grows by under times the scale`() {
        // Writing on its side since stage 5 (2026-12-11): the card's inside, 245 at 360 tall; a run is the first screen's page.
        for (needed in listOf(0f, 27f, 63f)) {
            val fit = StaffGeometry.fit(true, 1f, 245f, needed, under = 17f)
            assertEquals(245f / (StaffGeometry.TOTAL_HEIGHT + needed + 17f), fit.scale, 0.0001f)
            assertEquals(needed, fit.room)
            assertEquals(17f, fit.under)
            assertEquals((17f * fit.scale), (tuneStaffHeight(fit.scale, fit.room, fit.under) - tuneStaffHeight(fit.scale, fit.room)).value, 0.001f)
        }
    }

    // ---- The writing staff's caret (since 2026-12-12): a place between steps, drawn over the row, nothing moving for it ----

    /** C D E F | G in 4/4: marks C D E F, the bar line, G. */
    private val fiveQuarters = StaffLine.of(score(listOf(60, 62, 64, 65, 67).map { note(it, HoldLength.QUARTER) })).marks

    @Test
    fun `the caret stands before the mark after its step, and past a bar line right after it`() {
        assertEquals(LineMark.BarLine, fiveQuarters[4])
        assertEquals("before E", 2, StaffGeometry.caretCut(fiveQuarters, 2))
        assertEquals("before C", 0, StaffGeometry.caretCut(fiveQuarters, 0))
        assertEquals("after F, past the bar line", 5, StaffGeometry.caretCut(fiveQuarters, 4))
        assertEquals("at the end", fiveQuarters.size, StaffGeometry.caretCut(fiveQuarters, 5))
        // A breath is a step of the line: C, a breath, D, the caret after the breath stands before D.
        val breath = StaffLine.of(score(listOf(note(60, HoldLength.QUARTER), Breath, note(62, HoldLength.QUARTER)))).marks
        assertEquals(LineMark.Breath(1), breath[1])
        assertEquals(2, StaffGeometry.caretCut(breath, 2))
        assertEquals(1, StaffGeometry.caretCut(breath, 1))
    }

    @Test
    fun `the caret's x is a boundary, a bar line's own x inside the tune, and a little past the end`() {
        val starts = fiveQuarters.runningFold(0f) { x, mark -> x + StaffGeometry.markWidth(mark) }
        assertEquals("between D and E", starts[2], StaffGeometry.caretX(fiveQuarters, starts, 2), 0.001f)
        assertEquals("on the bar line", starts[4] + StaffGeometry.BAR_SLOT / 2, StaffGeometry.caretX(fiveQuarters, starts, 5), 0.001f)
        assertEquals("past the last step", starts.last() + StaffGeometry.CARET_END_X, StaffGeometry.caretX(fiveQuarters, starts, fiveQuarters.size), 0.001f)
        val fullBar = StaffLine.of(score(listOf(60, 62, 64, 65).map { note(it, HoldLength.QUARTER) })).marks
        assertEquals(LineMark.BarLine, fullBar.last())
        val barStarts = fullBar.runningFold(0f) { x, mark -> x + StaffGeometry.markWidth(mark) }
        assertEquals(
            "past a last bar line", barStarts.last() + StaffGeometry.CARET_END_X_AFTER_BAR,
            StaffGeometry.caretX(fullBar, barStarts, fullBar.size), 0.001f,
        )
    }

    @Suppress("KotlinConstantConditions", "SimplifyBooleanWithConstants")
    @Test
    fun `the caret's numbers are the drawing's, and the writing staff's end room holds it`() {
        assertEquals(3f, StaffGeometry.CARET_WIDTH)
        assertEquals(14f, StaffGeometry.CARET_END_ROOM)
        assertTrue(StaffGeometry.CARET_END_X_AFTER_BAR + StaffGeometry.CARET_WIDTH / 2 < StaffGeometry.CARET_END_ROOM)
    }

    @Test
    fun `the writing staff keeps the note before the caret's step at its start, the line's start at 0 and its end at the end`() {
        val tune = listOf(60, 62, 64, 65, 67).map { note(it, HoldLength.QUARTER) } // C D E F | G
        val marks = StaffLine.of(score(tune)).marks
        assertEquals("caret 3, after E: D first, E second", 1, StaffGeometry.writingAnchor(marks, tune, litIndex = null, caret = 3))
        assertEquals("caret 0: the line's start, not its end", 0, StaffGeometry.writingAnchor(marks, tune, null, caret = 0))
        assertEquals("caret 1: C, the first step, first", 0, StaffGeometry.writingAnchor(marks, tune, null, caret = 1))
        assertEquals("at the end, the end", marks.lastIndex, StaffGeometry.writingAnchor(marks, tune, null, caret = 5))
        assertEquals("a step chosen: the end, as before", marks.lastIndex, StaffGeometry.writingAnchor(marks, tune, null, caret = null))
        assertEquals("a held step: the note before it", 2, StaffGeometry.writingAnchor(marks, tune, litIndex = 3, caret = 4))
    }

    @Test
    fun `a breath just before the caret stands second, with the note before it first, never the line's end`() {
        // C D 😮‍💨 E F | G: a breath is a mark of its own (the stage gate's review of 2026-12-13: it sent the staff to the end).
        val tune = listOf(note(60, HoldLength.QUARTER), note(62, HoldLength.QUARTER), Breath, note(64, HoldLength.QUARTER), note(65, HoldLength.QUARTER), note(67, HoldLength.QUARTER))
        val marks = StaffLine.of(score(tune)).marks
        assertEquals(LineMark.Breath(2), marks[2])
        assertEquals("caret 3, after the breath: D first, the breath second", 1, StaffGeometry.writingAnchor(marks, tune, null, caret = 3))
        // A breath right after the first note: that note first.
        val early = listOf(note(60, HoldLength.QUARTER), Breath, note(62, HoldLength.QUARTER))
        val earlyMarks = StaffLine.of(score(early)).marks
        assertEquals("caret 2, after a breath after C: C first", 0, StaffGeometry.writingAnchor(earlyMarks, early, null, caret = 2))
        // A breath ending the line, the caret at the end: the end, as every caret at the end.
        val ending = listOf(note(60, HoldLength.QUARTER), note(62, HoldLength.QUARTER), Breath)
        val endingMarks = StaffLine.of(score(ending)).marks
        assertEquals("at the end, the end", endingMarks.lastIndex, StaffGeometry.writingAnchor(endingMarks, ending, null, caret = 3))
    }

    @Test
    fun `a key held in the middle moves the staff on only for its head, and never back as its length goes round`() {
        val row = 250f
        fun held(head: Float) = StaffGeometry.HeldPlace(start = head - 9f, head = head, last = false)
        assertEquals("its head in the row", StaffGeometry.WritingMove.Stay, StaffGeometry.writingMove(row, caret = 220f, before = 150f, held = held(160f), scale = 1f))
        val past = StaffGeometry.writingMove(row, caret = 300f, before = 200f, held = held(240f), scale = 1f)
        assertEquals("on by its head and half the knob's box", StaffGeometry.WritingMove.On(240f + StaffGeometry.CORNER_BUTTON / 2 - row), past)
        // The length came round to a sixteenth: the head is where it was, the caret back near it: nothing moves back.
        assertEquals("shorter again", StaffGeometry.WritingMove.Stay, StaffGeometry.writingMove(row, caret = 180f, before = 151f, held = held(160f), scale = 1f))
        // A key held where the child dragged the staff away: the step is off the row, so the staff goes to it.
        assertEquals("off the row", StaffGeometry.WritingMove.ToAnchor, StaffGeometry.writingMove(row, caret = 420f, before = 391f, held = held(400f), scale = 1f))
    }

    @Test
    fun `a key held at the end follows it to the anchor as before, where the row's end stops it`() {
        val last = StaffGeometry.HeldPlace(start = 200f, head = 209f, last = true)
        assertEquals(StaffGeometry.WritingMove.ToAnchor, StaffGeometry.writingMove(250f, caret = 233f, before = 200f, held = last, scale = 1f))
    }

    /**
     * Where a tap's caret takes the row (2026-12-15, "it should behave exactly same as text editors"): nowhere while the caret is
     * whole on it; cut at the right edge, on by its hidden part and a dp of air; a row or more past it, and cut at or past the
     * left edge, to the anchor. Until 2026-12-19 a caret under half its width inside the left edge sent the row back by almost
     * its whole width (`On` by the caret's place less the row), so the caret landed at the right edge.
     */
    @Test
    fun `a tapped caret brings the row on from the right edge and takes it to the anchor from the left`() {
        val row = 330f
        val half = StaffGeometry.CARET_WIDTH / 2
        assertEquals("whole on the row", StaffGeometry.WritingMove.Stay, StaffGeometry.tapMove(row, caret = 120f, scale = 1f))
        assertEquals("whole at the left edge", StaffGeometry.WritingMove.Stay, StaffGeometry.tapMove(row, caret = half, scale = 1f))
        assertEquals("whole at the right edge", StaffGeometry.WritingMove.Stay, StaffGeometry.tapMove(row, caret = row - half, scale = 1f))
        assertEquals(
            "cut at the right edge: on by what hides and the air",
            StaffGeometry.WritingMove.On(1f + half + StaffGeometry.TAP_EDGE_AIR),
            StaffGeometry.tapMove(row, caret = row + 1f, scale = 1f),
        )
        assertEquals("a row past the right edge", StaffGeometry.WritingMove.ToAnchor, StaffGeometry.tapMove(row, caret = 2 * row, scale = 1f))
        assertEquals("past the left edge", StaffGeometry.WritingMove.ToAnchor, StaffGeometry.tapMove(row, caret = -3f, scale = 1f))
        assertEquals("on the left edge", StaffGeometry.WritingMove.ToAnchor, StaffGeometry.tapMove(row, caret = 0f, scale = 1f))
        assertEquals("a sliver inside the left edge", StaffGeometry.WritingMove.ToAnchor, StaffGeometry.tapMove(row, caret = 0.04f, scale = 1f))
        assertEquals("cut at the left edge", StaffGeometry.WritingMove.ToAnchor, StaffGeometry.tapMove(row, caret = half - 0.1f, scale = 1f))
        assertEquals("the caret's width is the staff's", StaffGeometry.WritingMove.ToAnchor, StaffGeometry.tapMove(row, caret = half, scale = 1.2f))
    }

    @Test
    fun `with no key held the staff moves only when the caret or the step before it leaves the row`() {
        val row = 250f
        assertEquals("in the row", StaffGeometry.WritingMove.Stay, StaffGeometry.writingMove(row, caret = 120f, before = 91f, scale = 1f))
        assertEquals("past its end", StaffGeometry.WritingMove.ToAnchor, StaffGeometry.writingMove(row, caret = 251f, before = 222f, scale = 1f))
        assertEquals("half the caret cut at the end", StaffGeometry.WritingMove.ToAnchor, StaffGeometry.writingMove(row, caret = row - 1f, before = 200f, scale = 1f))
        // 🧽 walking back: the step it takes next must be in view, not only the caret.
        assertEquals("the step before under the clef", StaffGeometry.WritingMove.ToAnchor, StaffGeometry.writingMove(row, caret = 10f, before = -19f, scale = 1f))
        assertEquals("the line's start in view", StaffGeometry.WritingMove.Stay, StaffGeometry.writingMove(row, caret = 5f, before = null, scale = 1f))
        assertEquals("the line's start under the clef", StaffGeometry.WritingMove.ToAnchor, StaffGeometry.writingMove(row, caret = -3f, before = null, scale = 1f))
    }

    @Test
    fun `on its side the writing scale counts under`() {
        // The card's inside at its least (218: 250 less its padding), at 360 tall (245) and at 411 (296).
        for (box in listOf(218f, 245f, 296f)) {
            val fit = StaffGeometry.fit(true, 1f, box, 0f, under = 24f)
            assertEquals(minOf(1f, box / (StaffGeometry.TOTAL_HEIGHT + 24f)), fit.scale, 0.0001f)
            assertEquals(24f, fit.under)
        }
        // With no mark, the card's inside over the staff alone.
        assertEquals(245f / StaffGeometry.TOTAL_HEIGHT, StaffGeometry.fit(true, 1f, 245f, 0f).scale, 0.0001f)
    }

    @Test
    fun `the names row's middle is past the room over and under, the names' gap and half a pill`() {
        assertEquals(63f + StaffGeometry.NAMES_TOP + 24f + StaffGeometry.PILL_HEIGHT / 2, StaffGeometry.namesMiddle(63f, 24f), 0.01f)
        assertEquals(StaffGeometry.NAMES_TOP + StaffGeometry.PILL_HEIGHT / 2, StaffGeometry.namesMiddle(0f, 0f), 0.01f)
    }
}

/**
 * The highest and the lowest y anything drawn for a note at [position] reaches, lit and tied: its stem, the lit rectangle's
 * reach past its head ([StaffGeometry.LIT_AIR], where the ring reached), its head,
 * ledger lines and the tie under it (in `StaffGeometry` until stage 5 of the redesign, when the toggle's fit, its last user
 * in the app, went: the box's room is checked by it here).
 */
private fun noteExtent(position: Int): ClosedFloatingPointRange<Float> {
    val y = StaffGeometry.yOf(position)
    val ring = StaffGeometry.LIT_AIR
    val stem = StaffGeometry.STEM_REACH + StaffGeometry.STEM_WIDTH / 2
    val ledgers = StaffNotes.ledgerLinesFor(position).map(StaffGeometry::yOf)
    return minOf(y - maxOf(ring, stem), ledgers.minOrNull() ?: y)..maxOf(y + maxOf(ring, StaffGeometry.TIE_LOW), ledgers.maxOrNull() ?: y)
}
