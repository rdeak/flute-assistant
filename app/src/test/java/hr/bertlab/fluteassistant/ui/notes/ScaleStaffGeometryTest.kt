// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import hr.bertlab.fluteassistant.domain.engrave.Engraver
import hr.bertlab.fluteassistant.domain.notes.ChromaticScale
import hr.bertlab.fluteassistant.domain.notes.KeyArpeggio
import hr.bertlab.fluteassistant.domain.notes.PlayedNote
import hr.bertlab.fluteassistant.domain.notes.ScaleItem
import hr.bertlab.fluteassistant.domain.notes.ScaleItems
import hr.bertlab.fluteassistant.domain.notes.ScaleKey
import hr.bertlab.fluteassistant.domain.notes.ScaleMark
import hr.bertlab.fluteassistant.domain.notes.ScaleState
import hr.bertlab.fluteassistant.domain.notes.SeventhChord
import hr.bertlab.fluteassistant.domain.notes.StaffNotes
import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.scales.Scale
import hr.bertlab.fluteassistant.domain.scales.ScaleNotes
import hr.bertlab.fluteassistant.domain.scales.Shape
import hr.bertlab.fluteassistant.domain.scales.Span
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.Letter
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.tuner.Accidental
import hr.bertlab.fluteassistant.domain.tuner.Accidental.FLAT
import hr.bertlab.fluteassistant.domain.tuner.Accidental.NATURAL
import hr.bertlab.fluteassistant.domain.tuner.Accidental.SHARP
import hr.bertlab.fluteassistant.ui.common.KeySignaturePlaces
import hr.bertlab.fluteassistant.ui.common.MusicSymbols
import hr.bertlab.fluteassistant.ui.notes.ScaleStaffGeometry.DotLook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The scales game's running staff and its dots: where everything stands, in dp, and what is drawn. Plain numbers, so the
 * JVM pins them (spec `2026-12-03-notes-scales-game-design.md`, "What she sees").
 */
class ScaleStaffGeometryTest {
    private fun notesOf(tonic: Pitch, mode: Mode, span: Span, shape: Shape = Shape.SCALE) = ScaleNotes.of(Scale(tonic, mode, span, shape))

    private val g4 = Pitch(Letter.G, 0, 4)
    private val d4 = Pitch(Letter.D, 0, 4)
    private val c4 = Pitch(Letter.C, 0, 4)
    private val bFlat4 = Pitch(Letter.B, -1, 4)

    private fun played(notes: List<Pitch>, count: Int, mark: ScaleMark = ScaleMark.FIRST) =
        notes.take(count).map { PlayedNote(it, it.midi, mark) }

    @Test
    fun `the places are the staff and its spaces, stretched to the round's notes`() {
        assertEquals(1..11, ScaleStaffGeometry.places(notesOf(g4, Mode.MAJOR, Span.OCTAVE)))
        assertEquals(1..15, ScaleStaffGeometry.places(notesOf(d4, Mode.MAJOR, Span.TWO_OCTAVES)))
        assertEquals(0..11, ScaleStaffGeometry.places(notesOf(c4, Mode.MAJOR, Span.TWELFTH)))
        assertEquals(1..20, ScaleStaffGeometry.places(notesOf(bFlat4, Mode.MAJOR, Span.TWO_OCTAVES)))
        assertEquals("no notes: the staff and its spaces", 1..11, ScaleStaffGeometry.places(emptyList()))
    }

    /** The ledger lines are `StaffNotes`' own, for any place: c1's line under the staff, and every line over it up to the note. */
    @Suppress("KotlinMisorderedAssertEqualsArguments")
    @Test
    fun `ledger lines run from c1 to c4`() {
        assertEquals(listOf(0), StaffNotes.ledgerLinesFor(0))
        assertEquals(listOf(12, 14, 16, 18, 20), StaffNotes.ledgerLinesFor(21))
        assertEquals(emptyList<Int>(), StaffNotes.ledgerLinesFor(11))
    }

    @Test
    fun `the staff space is 16 dp at most and a head is as tall`() {
        assertEquals(16f, ScaleStaffGeometry.MAX_LINE_GAP, 0f)
        assertEquals(16f, ScaleStaffGeometry.headHeight(16f), 0.01f)
    }

    /** A head's half width, the 0.8 dp between it and its sign, a sharp's width and 2 dp of air: 28.18 at a gap of 16, never under the 19 it was. */
    @Test
    fun `the slot is as wide as a head and its sharp need, never under what it was`() {
        assertEquals(28.18f, ScaleStaffGeometry.slotHalfWidth(16f), 0.01f)
        assertEquals(19f, ScaleStaffGeometry.slotHalfWidth(10f), 0f)
        assertEquals(19f, ScaleStaffGeometry.slotHalfWidth(6f), 0f)
    }

    @Test
    fun `a sign stays inside its slot at every gap`() {
        generateSequence(6f) { it + 0.5f }.takeWhile { it <= 16f }.forEach { gap ->
            Accidental.entries.forEach { sign ->
                val leftEdge = -ScaleStaffGeometry.signOffset(sign, gap) + ScaleStaffGeometry.signHalfWidth(sign, gap)
                assertTrue("$sign at $gap", leftEdge + ScaleStaffGeometry.SLOT_STROKE / 2 <= ScaleStaffGeometry.slotHalfWidth(gap))
            }
        }
    }

    @Test
    fun `the played notes in sight at 16 dp`() {
        // The staff is as wide as the card: 371 dp on a 411 dp phone, 320 on a 360 dp one. Sharps and flats take the same room.
        listOf(1, -1).forEach { way ->
            assertEquals(listOf(5, 5, 4, 4, 3), (0..4).map { ScaleStaffGeometry.columns(371f, KeySignature(way * it)) })
            assertEquals(listOf(4, 3, 3, 3, 2), (0..4).map { ScaleStaffGeometry.columns(320f, KeySignature(way * it)) })
        }
        // The promise, with a few dp to spare (the widths the tests counted at before).
        (-4..4).forEach { fifths ->
            assertTrue("411 dp, $fifths", ScaleStaffGeometry.columns(365f, KeySignature(fifths)) >= 3)
            assertTrue("360 dp, $fifths", ScaleStaffGeometry.columns(314f, KeySignature(fifths)) >= 2)
        }
    }

    @Test
    fun `the row stands clear of the key signature and of the margin`() {
        listOf(371f, 320f, 346f, 500f).forEach { width ->
            (-4..4).forEach { fifths ->
                val key = KeySignature(fifths)
                val columns = ScaleStaffGeometry.columns(width, key)
                val first = ScaleStaffGeometry.firstColumnX(width, key)
                val half = ScaleStaffGeometry.slotHalfWidth(ScaleStaffGeometry.MAX_LINE_GAP)
                // A key of no signs has none to stand clear of: its edge is the clef's right one.
                val signs = ScaleStaffGeometry.keySignX(16f, key.letters.size - 1) + ScaleStaffGeometry.signRoom(16f) / 2
                assertTrue("$width $fifths: the first slot after the signature", first - half >= signs)
                assertTrue(
                    "$width $fifths: the last slot inside the margin",
                    ScaleStaffGeometry.slotX(columns, columns, first) + half <= width - ScaleStaffGeometry.MARGIN + 0.01f,
                )
            }
        }
    }

    /**
     * The played notes are clipped on the left just right of where the ledger line of the column that has gone off ends, at every gap
     * the staff is drawn at (the column stands a step left of the first; its ledger line runs a staff space to the right of its middle):
     * none of the line is seen. Both sides are pinned: the clip is a dp of air right of that end (a clip on it, or left of it, shows a
     * sliver of the line: 0.2 dp of it at 16 dp when the clip was the slot's half width, one pixel of it on the end itself), and not
     * right of the first column's sign, whole (a sharp's left edge is 26.2 dp from its head's middle at 16 dp, and the clip, 27, stands
     * 0.8 dp left of it; half a column step, the clip until 2026-12-08, cut its left stroke). It also stays right of the last key
     * sign, so a note never slides over the clef or the signs.
     */
    @Test
    fun `the row's clip hides the ledger line of a column gone off and keeps the first column's sign whole`() {
        listOf(371f, 320f, 346f, 500f).forEach { width ->
            (-4..4).forEach { fifths ->
                val key = KeySignature(fifths)
                val first = ScaleStaffGeometry.firstColumnX(width, key)
                generateSequence(6f) { it + 0.5f }.takeWhile { it <= 16f }.forEach { gap ->
                    val clip = ScaleStaffGeometry.clipLeft(first, gap)
                    val says = "$width $fifths at $gap"
                    val goneOffEnd = first - ScaleStaffGeometry.COLUMN_STEP + ScaleStaffGeometry.ledgerHalf(gap)
                    assertTrue("$says: the gone-off ledger line ends at $goneOffEnd, a dp left of the clip $clip", goneOffEnd + ScaleStaffGeometry.CLIP_AIR <= clip + tolerance)
                    Accidental.entries.forEach { sign ->
                        val leftEdge = first + ScaleStaffGeometry.signOffset(sign, gap) - ScaleStaffGeometry.signHalfWidth(sign, gap)
                        assertTrue("$says: a $sign, left edge $leftEdge, is whole inside the clip $clip", leftEdge >= clip)
                    }
                    val signs = ScaleStaffGeometry.keySignX(gap, key.letters.size - 1) + ScaleStaffGeometry.signRoom(gap) / 2
                    assertTrue("$says: the clip $clip is right of the key signature's $signs", clip >= signs)
                }
            }
        }
        assertEquals("27 dp left of the first column's middle at 16 dp", 100f - 27f, ScaleStaffGeometry.clipLeft(100f, 16f), 0.001f)
    }

    /**
     * The names are clipped at the column's own edge, half a step left of its middle: the pill of the column that has gone off (its
     * right end 25 dp left of the first column's middle) is not seen, though the first column's sign hangs further left than that, and
     * the first column's own pill, 19 dp either side of its middle, is whole. The clip is a distance from the first column's middle, so
     * one first column stands for all.
     */
    @Test
    fun `the names' clip hides the pill of a column gone off and keeps the first column's whole`() {
        val first = ScaleStaffGeometry.firstColumnX(371f, KeySignature(2))
        val clip = ScaleStaffGeometry.pillsClipLeft(first)
        val goneOffPillRight = first - ScaleStaffGeometry.COLUMN_STEP + ScaleStaffGeometry.PILL_WIDTH / 2
        val firstPillLeft = first - ScaleStaffGeometry.PILL_WIDTH / 2
        assertTrue("the gone-off pill ends at $goneOffPillRight, left of the clip $clip", goneOffPillRight <= clip)
        assertTrue("the first pill begins at $firstPillLeft, right of the clip $clip", firstPillLeft >= clip)
    }

    /** At 16 dp a sharp's left edge is 26.2 dp from its head's middle, and the head before stands 44 dp off: 8.4 dp of air, at least 8. */
    @Test
    fun `at the cap a sharp stands clear of the head before it`() {
        val gap = ScaleStaffGeometry.MAX_LINE_GAP
        val sharpLeft = -ScaleStaffGeometry.signOffset(SHARP, gap) + ScaleStaffGeometry.signHalfWidth(SHARP, gap)
        assertTrue(ScaleStaffGeometry.COLUMN_STEP - ScaleStaffGeometry.headHalfWidth(gap) - sharpLeft >= 8f)
    }

    /** The staff is drawn at 16 dp whenever the card has the room, and on a short card at what it had (10 dp at most) or more. */
    @Test
    fun `no card draws the staff smaller than before`() {
        listOf(1..11, 1..20, 0..18).forEach { places ->
            (120..520 step 10).forEach { height ->
                // The old cap, 10, is the number of before; the margin, the names' gap and the pill are the staff's own.
                val room = height - 2 * ScaleStaffGeometry.MARGIN - ScaleStaffGeometry.NAMES_GAP - ScaleStaffGeometry.PILL_HEIGHT
                val before = minOf(10f, room / (places.count() / 2f)).coerceAtLeast(0f)
                assertTrue("$places at $height", ScaleStaffGeometry.lineGap(height.toFloat(), places) >= before)
            }
        }
        assertEquals(16f, ScaleStaffGeometry.lineGap(304f, 1..20), 0f)      // the card at the tab's least height, the tallest round
    }

    /** The drawing's heads fill a staff space (rx 6.2, ry 4.6 at a gap of 9): at the music font's own proportions, one space tall, at any gap. */
    @Test
    fun `a head is one line gap tall, and the clef and the signs are the font's own size at it`() {
        listOf(ScaleStaffGeometry.MAX_LINE_GAP, 9f, 6f).forEach { gap ->
            assertEquals("a head at $gap", gap, ScaleStaffGeometry.headHeight(gap), 0.001f)
            assertEquals("its em is four spaces", 4 * gap, ScaleStaffGeometry.glyphEm(gap), 0.001f)
            assertEquals("a head's width", 1.18f * gap, 2 * ScaleStaffGeometry.headHalfWidth(gap), 0.001f)
            assertEquals("the clef's width", 2.684f * gap, ScaleStaffGeometry.clefWidth(gap), 0.001f)
            assertEquals("a sharp's width", 0.996f * gap, 2 * ScaleStaffGeometry.signHalfWidth(SHARP, gap), 0.001f)
        }
    }

    /** Hear's ink edge, 2.5 dp on its head about 21 dp tall on the user's phone, in proportion on ours. */
    @Suppress("KotlinMisorderedAssertEqualsArguments")
    @Test
    fun `the ink edge is Hear's in proportion to the head`() {
        val hearHead = NoteStaffSymbols.HEAD_SHARE * 47f // Hear's head on the user's phone: a line gap of about 47 dp
        assertEquals(NoteStaffSymbols.HEAD_EDGE, ScaleStaffGeometry.headEdge(hearHead), 0.001f)
        assertEquals(NoteStaffSymbols.HEAD_EDGE * ScaleStaffGeometry.MAX_LINE_GAP / hearHead, ScaleStaffGeometry.headEdge(ScaleStaffGeometry.MAX_LINE_GAP), 0.001f)
        assertTrue("under 2 dp at the cap: ${ScaleStaffGeometry.headEdge(ScaleStaffGeometry.MAX_LINE_GAP)}", ScaleStaffGeometry.headEdge(ScaleStaffGeometry.MAX_LINE_GAP) < 2f)
    }

    @Test
    fun `a wider card gets more columns and a key signature takes room`() {
        assertTrue(ScaleStaffGeometry.columns(500f, KeySignature(0)) > ScaleStaffGeometry.columns(366f, KeySignature(0)))
        assertTrue(ScaleStaffGeometry.columns(314f, KeySignature(0)) >= ScaleStaffGeometry.columns(314f, KeySignature(-4)))
        assertTrue("never none, however narrow", ScaleStaffGeometry.columns(100f, KeySignature(-4)) >= 1)
    }

    @Suppress("KotlinMisorderedAssertEqualsArguments")
    @Test
    fun `the newest stand at the right and older ones go a note at a time`() {
        assertEquals(4..8, ScaleStaffGeometry.shownPlayed(9, 5))
        assertEquals(0..2, ScaleStaffGeometry.shownPlayed(3, 5))
        assertEquals(0..4, ScaleStaffGeometry.shownPlayed(5, 5))
        assertEquals(1..5, ScaleStaffGeometry.shownPlayed(6, 5))
        assertTrue(ScaleStaffGeometry.shownPlayed(0, 5).isEmpty())
    }

    /**
     * A head and its sign stand clear of each other and inside the slot at the largest line gap: the sign's left edge
     * within the slot's outline when the slot holds its note, and its right edge clear of the head's left one, for each of
     * the three signs (the sharp is the widest). Since 2026-12-08 (spec `2026-12-08-scales-bigger-staff-and-pick-tray-design.md`)
     * a sharp's or a flat's left edge stands further than half a column step, or a name pill, from its head's middle: it is clear of
     * the head before it instead (`at the cap a sharp stands clear of the head before it`), and the pill is in a row of its own under the staff.
     */
    @Test
    fun `a head and its sign stand clear of each other and inside the slot at the largest line gap`() {
        val gap = ScaleStaffGeometry.MAX_LINE_GAP
        val half = ScaleStaffGeometry.COLUMN_STEP / 2
        val head = ScaleStaffGeometry.headHalfWidth(gap)
        assertTrue("the head: $head of $half", head <= half)
        Accidental.entries.forEach { sign ->
            val left = ScaleStaffGeometry.signOffset(sign, gap) - ScaleStaffGeometry.signHalfWidth(sign, gap)
            val right = ScaleStaffGeometry.signOffset(sign, gap) + ScaleStaffGeometry.signHalfWidth(sign, gap)
            assertTrue("$sign stands clear of its head: its right edge $right, the head's left edge ${-head}", right <= -head)
            val slotInside = ScaleStaffGeometry.slotHalfWidth(gap) - ScaleStaffGeometry.SLOT_STROKE / 2
            assertTrue("$sign stands inside the slot's outline when the slot holds its note: $left of ${-slotInside}", left >= -slotInside)
        }
    }

    @Suppress("KotlinConstantConditions", "SimplifyBooleanWithConstants")
    @Test
    fun `the sizes are the drawing's`() {
        assertEquals(44f, ScaleStaffGeometry.COLUMN_STEP, 0f)
        assertEquals(38f, ScaleStaffGeometry.PILL_WIDTH, 0f)
        assertEquals(26f, ScaleStaffGeometry.PILL_HEIGHT, 0f)
        assertTrue("a pill fits its column with air between", ScaleStaffGeometry.PILL_WIDTH < ScaleStaffGeometry.COLUMN_STEP)
    }

    @Test
    fun `the line gap is the card's, up to the largest`() {
        val places = 1..11
        assertEquals("a tall card: the cap", ScaleStaffGeometry.MAX_LINE_GAP, ScaleStaffGeometry.lineGap(1000f, places), 0f)
        val short = ScaleStaffGeometry.lineGap(100f, places)
        assertTrue("a short card: smaller, $short", short < ScaleStaffGeometry.MAX_LINE_GAP)
        assertTrue("and more places in the same room: smaller still", ScaleStaffGeometry.lineGap(100f, 1..20) < short)
    }

    /** B-flat major over two octaves is the tallest round (places 1..20): from the card's top margin to its pills' foot, in any card. */
    @Test
    fun `the tallest round fits its card top to foot`() {
        listOf(250f, 300f, 360f, 520f).forEach { height ->
            listOf(1..11, 1..15, 0..11, 1..20).forEach { places ->
                val frame = ScaleStaffGeometry.frame(height, places)
                val says = "a card $height tall, places $places"
                assertTrue("$says: the slot's top ${frame.slotTop}", frame.slotTop >= ScaleStaffGeometry.MARGIN - 0.01f)
                assertTrue("$says: the pills' foot ${frame.pillsBottom}", frame.pillsBottom <= height - ScaleStaffGeometry.MARGIN + 0.01f)
                assertTrue("$says: the pills stand under the slot", frame.pillsTop > frame.slotBottom)
                assertEquals("$says: the lowest place is the lowest", frame.slotBottom - frame.lineGap / 4, frame.yOf(places.first), 0.01f)
                assertEquals("$says: the highest place is the highest", frame.slotTop + frame.lineGap / 4, frame.yOf(places.last), 0.01f)
                // The clef at the font's own size reaches over the top line and under the bottom one: it stays in the card.
                val clefTop = frame.yOf(StaffNotes.G_LINE) - MusicSymbols.CLEF_RISE * frame.lineGap
                val clefFoot = frame.yOf(StaffNotes.G_LINE) + MusicSymbols.CLEF_DROP * frame.lineGap
                assertTrue("$says: the clef's top $clefTop", clefTop >= 0f)
                assertTrue("$says: the clef's foot $clefFoot", clefFoot <= height)
            }
        }
    }

    @Test
    fun `the staff's lines are one line gap apart and the bottom line is e1`() {
        val frame = ScaleStaffGeometry.frame(360f, 1..15)
        assertEquals(frame.lineGap, frame.yOf(2) - frame.yOf(4), 0.01f)
        assertEquals(frame.lineGap / 2, frame.yOf(1) - frame.yOf(2), 0.01f)
    }

    @Test
    fun `the dots - played in color, a shown one faint, the next yellow, the rest to come`() {
        val notes = notesOf(d4, Mode.MAJOR, Span.TWO_OCTAVES)
        val round = ScaleState(
            notes = notes.take(15),
            played = listOf(PlayedNote(notes[0], notes[0].midi, ScaleMark.FIRST), PlayedNote(notes[1], notes[1].midi, ScaleMark.SHOWN)),
        )
        assertEquals(
            listOf(DotLook.PLAYED, DotLook.FAINT, DotLook.NEXT) + List(12) { DotLook.TO_COME },
            ScaleStaffGeometry.dots(round),
        )
    }

    @Test
    fun `a second try is played, a note the phone did not hear is faint`() {
        val notes = notesOf(g4, Mode.MAJOR, Span.OCTAVE)
        val round = ScaleState(
            notes = notes,
            played = listOf(
                PlayedNote(notes[0], notes[0].midi, ScaleMark.SECOND),
                PlayedNote(notes[1], null, ScaleMark.SECOND), // the phone did not hear it
                PlayedNote(notes[2], notes[2].midi, ScaleMark.FIRST),
            ),
        )
        assertEquals(listOf(DotLook.PLAYED, DotLook.FAINT, DotLook.PLAYED, DotLook.NEXT), ScaleStaffGeometry.dots(round).take(4))
    }

    @Test
    fun `when the round is over no dot is next`() {
        val notes = notesOf(g4, Mode.MAJOR, Span.OCTAVE)
        val round = ScaleState(notes = notes, played = played(notes, notes.size))
        assertEquals(List(notes.size) { DotLook.PLAYED }, ScaleStaffGeometry.dots(round))
    }

    /** The round of [item] over [span], the notes it plays. */
    private fun notesOf(item: ScaleItem, span: Span) = ScaleNotes.of(item.scale(span))

    private val gMajorTwoOctaves get() = notesOf(g4, Mode.MAJOR, Span.TWO_OCTAVES)
    private val chromaticTwoOctaves get() = notesOf(ChromaticScale.FROM_G, Span.TWO_OCTAVES)

    /** What a layout and a float's sums leave: a thousandth of a dp, which no screen draws. */
    private val tolerance = 0.001f

    /**
     * What a row of [notes] in a room [room] dp wide is drawn as: its width within the room, and every dot inside the row's own
     * height, the highest with its top at or under the row's top and the lowest with its foot at or over the row's foot.
     */
    private fun assertDotsFit(case: String, notes: List<Pitch>, room: Float) {
        val look = ScaleStaffGeometry.dotsLook(notes.size, room)
        val width = ScaleStaffGeometry.dotsWidth(notes.size, look)
        assertTrue("$case in $room: $width wide, over the room", width <= room + tolerance)
        ScaleStaffGeometry.dotRises(notes).forEachIndexed { i, steps ->
            val y = ScaleStaffGeometry.dotCenterY(steps, look)
            assertTrue("$case in $room, dot $i: top ${y - look.size / 2}, over the row's", y - look.size / 2 >= -tolerance)
            assertTrue("$case in $room, dot $i: foot ${y + look.size / 2}, under the row's", y + look.size / 2 <= ScaleStaffGeometry.DOTS_HEIGHT + tolerance)
        }
    }

    /** A dot's size by the rule that stood until 2026-12-08 (7 dp, closer, then smaller): no row's dots are smaller than these. */
    private fun before(total: Int, room: Float): Float {
        val between = (total - 1).coerceAtLeast(1)
        return when {
            total * 10f - 3f <= room -> 7f
            (room - total * 7f) / between >= 0.6f -> 7f
            else -> ((room + 0.6f) / total - 0.6f).coerceAtLeast(0f)
        }
    }

    @Test
    fun `a row that fits is 12 dp dots 4 apart`() {
        listOf(7, 15, 23).forEach {                                  // 23 dots are 364 dp: the last that fit a 411 dp phone
            val look = ScaleStaffGeometry.dotsLook(it, 371f)
            assertEquals(12f, look.size, 0f); assertEquals(4f, look.gap, 0f)
        }
        assertEquals(40f, ScaleStaffGeometry.DOTS_HEIGHT, 0f)
        assertEquals(12f, ScaleStaffGeometry.DOT_SIZE, 0f)
        assertEquals(4f, ScaleStaffGeometry.DOT_GAP, 0f)
    }

    @Test
    fun `a longer row stands closer, then smaller, and never smaller than before`() {
        val twoOctaves = ScaleStaffGeometry.dotsLook(29, 371f)
        assertEquals(10.86f, twoOctaves.size, 0.01f); assertEquals(2f, twoOctaves.gap, 0f)
        val small = ScaleStaffGeometry.dotsLook(29, 320f)
        assertEquals(9.10f, small.size, 0.01f); assertEquals(2f, small.gap, 0f)
        val closer = ScaleStaffGeometry.dotsLook(25, 371f)          // 12 dp dots, 2.96 apart
        assertEquals(12f, closer.size, 0f); assertEquals(2.96f, closer.gap, 0.01f)
        val chromatic = ScaleStaffGeometry.dotsLook(49, 371f)       // no room to grow: as before
        assertEquals(6.98f, chromatic.size, 0.01f); assertEquals(0.6f, chromatic.gap, 0f)
        (1..60).forEach { total ->
            (200..700 step 7).forEach { room ->
                val look = ScaleStaffGeometry.dotsLook(total, room.toFloat())
                assertTrue("$total in $room: ${look.size}", look.size >= before(total, room.toFloat()) - 0.001f)
                assertTrue("$total in $room: at most 12", look.size <= 12f)
                assertTrue("$total in $room: fits", ScaleStaffGeometry.dotsWidth(total, look) <= room + 0.01f)
            }
        }
    }

    /**
     * The five stages of [ScaleStaffGeometry.dotsLook], each at its edge (a row of `total` dots of `size` and `gap` is `total * (size + gap) - gap`
     * wide): the row fits at 12 and 4; 12 dp dots closer down to a gap of 2; smaller dots 2 apart down to 7 dp; 7 dp dots closer down to 0.6;
     * smaller dots 0.6 apart. A hair under an edge the next stage begins from where this one ended.
     */
    @Test
    fun `each stage holds to its edge and the next begins from it`() {
        fun look(total: Int, room: Float) = ScaleStaffGeometry.dotsLook(total, room)
        val hair = 0.01f
        // 12 dp and 4 apart: 29 dots are 460 dp. A hair under, the gap gives and the size stays.
        assertEquals(12f, look(29, 460f).size, 0f); assertEquals(4f, look(29, 460f).gap, 0f)
        assertEquals(12f, look(29, 460f - hair).size, 0f); assertTrue(look(29, 460f - hair).gap in 3.99f..4f)
        // 12 dp and 2 apart: 29 dots are 404 dp. A hair under, the size gives and the gap stays at 2.
        assertEquals(12f, look(29, 404f).size, 0f); assertEquals(2f, look(29, 404f).gap, 0.0001f)
        assertTrue(look(29, 404f - hair).size in 11.99f..12f); assertEquals(2f, look(29, 404f - hair).gap, 0f)
        // 7 dp and 2 apart: 35 dots are 313 dp. A hair under, the size stays 7 and the gap gives.
        assertEquals(7f, look(35, 313f).size, 0.0001f); assertEquals(2f, look(35, 313f).gap, 0.0001f)
        assertEquals(7f, look(35, 313f - hair).size, 0f); assertTrue(look(35, 313f - hair).gap in 1.99f..2f)
        // 7 dp and 0.6 apart: 49 dots are 371.8 dp. A hair under, the gap stays and the size gives, as it did before.
        assertEquals(7f, look(49, 371.8f).size, 0.0001f); assertEquals(0.6f, look(49, 371.8f).gap, 0.0001f)
        assertTrue(look(49, 371.8f - hair).size in 6.99f..7f); assertEquals(0.6f, look(49, 371.8f - hair).gap, 0f)
    }

    /** What a dot's edge and the dashes of its ring to come are, in proportion: 1.4 dp and 3 on, 2 off, for the 7 dp dot they were drawn for. */
    @Test
    fun `a dot's edge and dashes are in proportion to its size`() {
        val seven = ScaleStaffGeometry.DOT_SIZE_SMALL
        assertEquals(1.4f, ScaleStaffGeometry.DOT_OUTLINE * seven / ScaleStaffGeometry.DOT_SIZE, 0.0001f)
        assertEquals(3f, ScaleStaffGeometry.DOT_DASH_ON * seven, 0.0001f)
        assertEquals(2f, ScaleStaffGeometry.DOT_DASH_OFF * seven, 0.0001f)
        assertEquals(2.4f, ScaleStaffGeometry.DOT_OUTLINE, 0f)
    }

    @Test
    fun `49 notes fit 320 dp and 372 dp`() {
        assertEquals(49, chromaticTwoOctaves.size)
        listOf(320f, 372f).forEach { room ->
            val look = ScaleStaffGeometry.dotsLook(49, room)
            assertTrue("a dot of ${look.size} dp in $room is under 4", look.size >= 4f)
            assertTrue("a rise of ${look.rise} dp a step is no more than the 7 dp dot's 1.4", look.rise <= 1.4f)
            assertDotsFit("49 notes", chromaticTwoOctaves, room)
        }
    }

    /** 372 dp leaves 29/48 dp between 7 dp dots, a little over the 0.6 least: it is the gap that gives, not the size. */
    @Test
    fun `the dots of a long round stay 7 dp while the gap gives, then the size gives`() {
        val roomy = ScaleStaffGeometry.dotsLook(49, 372f)
        assertEquals(7f, roomy.size, 0f)
        assertEquals(29f / 48f, roomy.gap, 0.001f)
        val tight = ScaleStaffGeometry.dotsLook(49, 320f)
        assertEquals("at the gap's least, then the size gives", 0.6f, tight.gap, 0f)
        assertTrue("a dot of ${tight.size} dp", tight.size in 4f..7f)
        // As the round grows in a 320 dp room: never bigger, never farther, and the size is not under 7 while the gap has room to give.
        val looks = (29..60).map { ScaleStaffGeometry.dotsLook(it, 320f) }
        looks.zipWithNext().forEach { (shorter, longer) ->
            assertTrue("$shorter, $longer", longer.size <= shorter.size && longer.gap <= shorter.gap)
            if (longer.gap > 0.6f) assertTrue("the size holds at 7 or over until the gap is at its least: $longer", longer.size >= 7f - 0.001f)
            if (longer.gap < 2f && longer.gap > 0.6f) assertEquals("and at 7 while the gap is between 0.6 and 2: $longer", 7f, longer.size, 0.001f)
        }
    }

    /**
     * A row that is exactly as wide as its room ([ScaleStaffGeometry.fullWidth]: 460 dp for 29 dots) is the edge of the first case: it
     * keeps the largest dots, with the full rise of 2.4 dp a step up to 22 of them (a longer hill's steps would pass the row's 40 dp). A hair
     * under it the gap gives and the size stays.
     */
    @Test
    fun `a round that fits its room exactly keeps the largest dots`() {
        assertEquals(12f, ScaleStaffGeometry.fullWidth(1), 0f)
        assertEquals(460f, ScaleStaffGeometry.fullWidth(29), 0f)
        assertEquals(780f, ScaleStaffGeometry.fullWidth(49), 0f)
        listOf(1, 15, 22).forEach { total ->
            val room = ScaleStaffGeometry.fullWidth(total)
            val look = ScaleStaffGeometry.dotsLook(total, room)
            assertEquals("size of $total in $room", 12f, look.size, 0f)
            assertEquals("gap of $total in $room", 4f, look.gap, 0f)
            assertEquals("rise of $total in $room", 2.4f, look.rise, 0f)
            assertEquals("width of $total in $room", room, ScaleStaffGeometry.dotsWidth(total, look), 0f)
        }
        listOf(29, 34).forEach { total ->
            val room = ScaleStaffGeometry.fullWidth(total)
            val look = ScaleStaffGeometry.dotsLook(total, room)
            assertEquals("size of $total in $room", 12f, look.size, 0f)
            assertEquals("gap of $total in $room", 4f, look.gap, 0f)
            assertTrue("a rise of ${look.rise} dp a step, under the 2.4 a longer hill's height leaves", look.rise < 2.4f)
        }
        val under = ScaleStaffGeometry.dotsLook(29, ScaleStaffGeometry.fullWidth(29) - 0.01f)
        assertEquals("the size stays", 12f, under.size, 0f)
        assertTrue("and the gap gives, a hair: ${under.gap}", under.gap < 4f && under.gap > 3.99f)
    }

    /**
     * No room at all is a row of dots with no size, never one of a negative size (a draw of it would throw) and never a throw of its own;
     * a round of none included, which has no dot to draw and is the same as the others.
     */
    @Test
    fun `a room of nothing or less gives dots of no size`() {
        listOf(0, 1, 15, 29, 49, 60).forEach { total ->
            listOf(0f, -1f, -50f).forEach { room ->
                val look = ScaleStaffGeometry.dotsLook(total, room)
                assertEquals("size of $total in $room", 0f, look.size, 0f)
                assertEquals("gap of $total in $room", ScaleStaffGeometry.DOT_GAP_LEAST, look.gap, 0f)
                assertEquals("rise of $total in $room: a rise in proportion to a dot of no size", 0f, look.rise, 0f)
                val gaps = maxOf(total - 1, 0) * ScaleStaffGeometry.DOT_GAP_LEAST
                assertEquals("width of $total in $room: the gaps alone", gaps, ScaleStaffGeometry.dotsWidth(total, look), 0.001f)
            }
        }
    }

    @Test
    fun `a round of one note is one dot, as large as the room lets it be`() {
        val one = ScaleStaffGeometry.dotsLook(1, 320f)
        assertEquals(12f, one.size, 0f)
        assertEquals(4f, one.gap, 0f)
        assertEquals(2.4f, one.rise, 0f)
        assertEquals("one dot is as wide as itself, with no gap", 12f, ScaleStaffGeometry.dotsWidth(1, one), 0f)
        val narrow = ScaleStaffGeometry.dotsLook(1, 9f)
        assertEquals("in a room narrower than 12 dp it is the room's width", 9f, narrow.size, 0f)
        assertEquals(9f, ScaleStaffGeometry.dotsWidth(1, narrow), 0f)
        val tight = ScaleStaffGeometry.dotsLook(1, 5f)
        assertEquals("and under 7 dp, as before", 5f, tight.size, 0f)
        assertEquals(5f, ScaleStaffGeometry.dotsWidth(1, tight), 0f)
        assertEquals(listOf(0), ScaleStaffGeometry.dotRises(listOf(Pitch(Letter.G, 0, 4))))
    }

    /** A round of none draws no dot: no rise and no width, where the row's width was a gap less than nothing. */
    @Test
    fun `a round of none is a row of no width`() {
        assertEquals(emptyList<Int>(), ScaleStaffGeometry.dotRises(emptyList()))
        listOf(320f, 0f, -50f).forEach { room ->
            val look = ScaleStaffGeometry.dotsLook(0, room)
            assertTrue("size in $room: ${look.size}", look.size >= 0f)
            assertEquals("width in $room", 0f, ScaleStaffGeometry.dotsWidth(0, look), 0f)
        }
    }

    @Test
    fun `the hill of an up-and-back round is a step a note up and a step a note down`() {
        // Two octaves of G major, and A melodic minor, which rises on F sharp and G sharp and falls on their naturals.
        val aMelodic = notesOf(Pitch(Letter.A, 0, 4), Mode.MELODIC_MINOR, Span.TWO_OCTAVES)
        listOf(gMajorTwoOctaves, aMelodic, notesOf(g4, Mode.MAJOR, Span.OCTAVE)).forEach { notes ->
            val total = notes.size
            assertEquals(List(total) { minOf(it, total - 1 - it) }, ScaleStaffGeometry.dotRises(notes))
        }
        val rise = ScaleStaffGeometry.dotRises(notesOf(g4, Mode.MAJOR, Span.OCTAVE))
        assertEquals(0, rise.first())
        assertEquals(0, rise.last())
        assertEquals(rise.max(), rise[7])
        assertTrue("strictly rising to the top: $rise", (0 until 7).all { rise[it + 1] > rise[it] })
        assertEquals("2.4 dp a step", 2.4f * 7, ScaleStaffGeometry.dotsLook(15, 320f).rise * rise[7], 0.001f)
    }

    @Test
    fun `a chromatic scale's hill is a step a semitone, and an arpeggio's a step a note`() {
        val rises = ScaleStaffGeometry.dotRises(chromaticTwoOctaves)
        assertEquals(24, rises.max())
        assertEquals(List(49) { minOf(it, 48 - it) }, rises)
        val arpeggio = notesOf(KeyArpeggio(ScaleKey.G_MAJOR), Span.OCTAVE)
        assertEquals(listOf(0, 1, 2, 3, 2, 1, 0), ScaleStaffGeometry.dotRises(arpeggio))
    }

    @Test
    fun `a dominant seventh's last dot stands one step up`() {
        // G dominant: D F-sharp A C over two octaves and back, then the tonic G it resolves to, a fourth over the D it began on.
        val notes = notesOf(SeventhChord.DOMINANT_IN_G, Span.TWO_OCTAVES)
        assertEquals(Pitch(Letter.G, 0, 4), notes.last())
        val rises = ScaleStaffGeometry.dotRises(notes)
        assertEquals(18, rises.size)
        assertEquals("it begins at the foot", 0, rises.first())
        assertEquals("the highest note is the top of the hill", 8, rises.max())
        assertEquals("the dominant it came back to is at the foot", 0, rises[rises.size - 2])
        assertEquals("the tonic is a step over it", 1, rises.last())
        val look = ScaleStaffGeometry.dotsLook(notes.size, 320f)
        assertEquals(
            "a rise's height over the foot dot",
            look.rise,
            ScaleStaffGeometry.dotCenterY(0, look) - ScaleStaffGeometry.dotCenterY(rises.last(), look),
            tolerance,
        )
        // The diminished seventh goes up and back to where it began.
        val diminished = ScaleStaffGeometry.dotRises(notesOf(SeventhChord.DIMINISHED_FROM_E_FLAT, Span.TWO_OCTAVES))
        assertEquals(List(17) { minOf(it, 16 - it) }, diminished)
    }

    @Test
    fun `a rise a step keeps the highest dot inside the row`() {
        // A twelfth of a chromatic scale (39 notes) in 426 dp is 8.97 dp dots 2 apart, and its 19 steps at the 1.79 dp that size's proportion
        // gives would be over the 40 dp: the row's height leaves 1.53.
        val twelfth = notesOf(ChromaticScale.FROM_G, Span.TWELFTH)
        assertEquals(39, twelfth.size)
        val look = ScaleStaffGeometry.dotsLook(39, 426f)
        assertEquals(8.97f, look.size, 0.01f)
        assertEquals(2f, look.gap, 0f)
        val inProportion = ScaleStaffGeometry.DOT_RISE * look.size / ScaleStaffGeometry.DOT_SIZE
        assertEquals(1.79f, inProportion, 0.01f)
        assertEquals("a rise of ${look.rise} dp a step, what the row's height leaves", 1.53f, look.rise, 0.01f)
        assertDotsFit("a chromatic twelfth", twelfth, 426f)
    }

    @Test
    fun `the hill stays inside its row and rises in proportion`() {
        assertEquals(2.4f, ScaleStaffGeometry.dotsLook(15, 371f).rise, 0f)           // a hill of seven steps: the full rise
        assertEquals(1.94f, ScaleStaffGeometry.dotsLook(29, 371f).rise, 0.01f)       // fourteen steps: what the row's height leaves (2.17 in proportion)
        assertEquals(1.29f, ScaleStaffGeometry.dotsLook(49, 371f).rise, 0.01f)       // twenty-four steps (1.40 in proportion)
        assertEquals(1.40f, ScaleStaffGeometry.dotsLook(9, 70f).rise, 0.01f)         // 7 dp dots, 0.875 apart, on a short hill: in proportion, as before
        listOf(15, 29, 49).forEach { total ->
            val look = ScaleStaffGeometry.dotsLook(total, 371f)
            val top = ScaleStaffGeometry.dotCenterY((total - 1) / 2, look) - look.size / 2
            assertTrue("$total: the highest dot inside the row", top >= -0.01f)
        }
    }

    /** Every thing the game asks, over every range it takes, in the rooms a phone gives the row: upright 320 and 372 dp, sideways 426 and more. */
    @Test
    fun `every round's dots fit the room and the row's height`() {
        ScaleItems.ALL.forEach { item ->
            item.spans.forEach { span ->
                listOf(320f, 372f, 426f).forEach { room -> assertDotsFit("${item.storedName} over $span", notesOf(item, span), room) }
            }
        }
    }

    @Suppress("KotlinMisorderedAssertEqualsArguments")
    @Test
    fun `the dots of two octaves fill a 320 dp row inside the card with room for their rise`() {
        val look = ScaleStaffGeometry.dotsLook(29, 320f)
        val width = ScaleStaffGeometry.dotsWidth(29, look)
        assertEquals("29 dots of 9.1 dp, 2 apart", 29 * (look.size + 2f) - 2f, width, 0.001f)
        assertEquals("the row is as wide as the room", 320f, width, 0.001f)
        assertDotsFit("two octaves of G major", gMajorTwoOctaves, 320f)
    }

    /**
     * A chromatic scale is signed as the round were one bar and under no key signature (2026-12-04, spec
     * `2026-12-04-scales-lighter-pick-design.md`, "The new kinds in a round"): a sharp on each black note going up, a flat on each
     * coming down, and a natural on a white note whose place had a sharp (up) or a flat (down) before it, as a book prints it. E and B,
     * which have no black note over them, never have a sign.
     */
    @Test
    fun `a chromatic scale from G - sharps up, flats down, a natural where the way up had a sharp`() {
        val scale = ChromaticScale.FROM_G.scale(Span.OCTAVE)
        val notes = ScaleNotes.of(scale)
        assertEquals(KeySignature.NONE, ScaleNotes.keyFor(scale))
        val up = listOf(
            // G  G♯    A   A♯    B   C     C♯     D   D♯    E   F     F♯     G
            null, SHARP, null, SHARP, null, null, SHARP, null, SHARP, null, null, SHARP, null,
        )
        val down = listOf(
            // G♭  F♮    E   E♭    D♮       D♭    C♮       B   B♭    A♮       A♭    G♮
            FLAT, NATURAL, null, FLAT, NATURAL, FLAT, NATURAL, null, FLAT, NATURAL, FLAT, NATURAL,
        )
        assertEquals(25, notes.size)
        assertEquals(up + down, Engraver.signsInOneBar(notes, ScaleNotes.keyFor(scale)))
        // The letters those signs are on: a sharp on the letter below the black note going up, a flat on the letter above coming down.
        assertEquals("G G A A B C C D D E F F G".split(" ") + "G F E E D D C B B A A G".split(" "), notes.map { it.letter.name })
    }

    // ---- where the row and the slot stand while a note slides in ----

    private val card = 365f
    // The first column of a staff counted at 365 dp (371 on a 411 dp phone: a few dp spare); the sums below are for a row of five and
    // hold at any width.
    private val twoSharps = KeySignature(2)
    private val firstX = ScaleStaffGeometry.firstColumnX(card, twoSharps)
    private val step = ScaleStaffGeometry.COLUMN_STEP

    private fun headAt(index: Int, count: Float) = ScaleStaffGeometry.headX(index, count, 5, firstX)

    private fun slotAt(played: Int) = ScaleStaffGeometry.slotX(played, 5, firstX)

    /**
     * Phase one: the row is filling. The heads stand where they are, a note's head stands where the slot stood, and the slot
     * is on the newest column at once, whatever the row's count is while a slide is on its way (a second note inside a
     * slide used to leave the slot behind the new head, over the older columns, for up to 250 ms).
     */
    @Test
    fun `while the row fills the heads stand and the slot is on the newest column at once`() {
        listOf(2f, 2.5f, 3f).forEach { count ->
            assertEquals("head 0 at $count", firstX, headAt(0, count), 0.001f)
            assertEquals("head 1 at $count", firstX + step, headAt(1, count), 0.001f)
            assertEquals("the new head at $count stands where the slot stood", firstX + 2 * step, headAt(2, count), 0.001f)
        }
        (0..5).forEach { played -> assertEquals("the slot with $played played", firstX + played * step, slotAt(played), 0.001f) }
        // Two notes 100 ms apart: played 3 then 4 while the count has only got from 2 to about 2.4. The slot is on column 4,
        // clear of the head of the note before it (column 3), not on 2.4.
        val slot = slotAt(4)
        assertEquals(firstX + 4 * step, slot, 0.001f)
        assertTrue("clear of the newest head", slot - headAt(3, 2.4f) >= step - 0.001f)
    }

    /** Phase two: the row is full. The slot stands at the right, the new head starts there and the row goes a column left. */
    @Test
    fun `once the row is full the slot stands and the heads go left a column`() {
        listOf(5, 6, 9, 10).forEach { played -> assertEquals("slot with $played played", firstX + 5 * step, slotAt(played), 0.001f) }
        assertEquals("the new head starts where the slot stands", firstX + 5 * step, headAt(8, 8f), 0.001f)
        assertEquals(firstX + 4.5f * step, headAt(8, 8.5f), 0.001f)
        assertEquals("and ends in the last column", firstX + 4 * step, headAt(8, 9f), 0.001f)
        assertEquals("the oldest stood in the first column", firstX, headAt(3, 8f), 0.001f)
        assertEquals("and has gone a column off to its left", firstX - step, headAt(3, 9f), 0.001f)
        // The notes between move together: a column apart at every moment.
        listOf(8f, 8.3f, 8.9f, 9f).forEach { count -> assertEquals(step, headAt(5, count) - headAt(4, count), 0.001f) }
    }

    /** Phase three: what count the row is drawn at (an animation's value), when the effect that starts a slide has not run yet and when two notes come at once. */
    @Test
    fun `a slide begins from where the row is, a double credit and a new round jump`() {
        val drawnCount = ScaleStaffGeometry::drawnCount
        assertEquals("a slide that has not begun reads as just begun", 8f, drawnCount(9, 8, 8f, false), 0f)
        assertEquals("a slide on its way", 8.4f, drawnCount(9, 9, 8.4f, false), 0f)
        assertEquals("arrived", 9f, drawnCount(9, 9, 9f, false), 0f)
        assertEquals("a second note inside the first slide goes on from where the row stands", 8.4f, drawnCount(10, 9, 8.4f, false), 0f)
        assertEquals("two notes at once (the phone did not hear one) jump", 10f, drawnCount(10, 8, 8f, false), 0f)
        assertEquals("a new round jumps", 0f, drawnCount(0, 12, 12f, false), 0f)
        assertEquals("with remove animations the row is where the notes are", 9f, drawnCount(9, 8, 8f, true), 0f)
        assertEquals(9f, drawnCount(9, 9, 8.4f, true), 0f)
    }

    /**
     * Everything stands inside the card at every width the phones have and every key signature the game has, read from where
     * things are drawn (the clef, each sign at its own glyph's width, the first note's head with the widest sign and its
     * pill, the slot): the first sign clear of the clef, each sign clear of the one before it, the first note's pill and head
     * with its sign right of the last sign, and the slot, shaken a full 6 dp to the right, inside the card.
     */
    @Test
    fun `everything stands inside the card at every width and every key signature`() {
        val gap = ScaleStaffGeometry.MAX_LINE_GAP
        for (width in 250..520) {
            for (fifths in -4..4) {
                val key = KeySignature(fifths)
                val says = "$fifths signs at $width dp"
                val columns = ScaleStaffGeometry.columns(width.toFloat(), key)
                val first = ScaleStaffGeometry.firstColumnX(width.toFloat(), key)
                val clefRight = ScaleStaffGeometry.clefX(gap) + ScaleStaffGeometry.clefWidth(gap)
                var edge = clefRight
                KeySignaturePlaces.of(key).forEachIndexed { index, placed ->
                    val x = ScaleStaffGeometry.keySignX(gap, index)
                    val half = ScaleStaffGeometry.signHalfWidth(placed.sign, gap)
                    assertTrue("$says: sign $index's left edge ${x - half} is right of $edge", x - half >= edge)
                    edge = x + half
                }
                // The first note at rest: its head with the widest sign it can carry, and its name's pill.
                val head = ScaleStaffGeometry.headX(0, 0f, columns, first)
                val pillLeft = head - ScaleStaffGeometry.PILL_WIDTH / 2
                val headLeft = head + ScaleStaffGeometry.signOffset(SHARP, gap) - ScaleStaffGeometry.signHalfWidth(SHARP, gap)
                assertTrue("$says: the first pill's left edge $pillLeft is right of the last sign's $edge", pillLeft > edge)
                assertTrue("$says: the first head's left edge with its sign $headLeft is right of the last sign's $edge", headLeft > edge)
                assertTrue("$says: and right of the clef's $clefRight", headLeft > clefRight)
                val slot = ScaleStaffGeometry.slotX(columns, columns, first)
                val slotRight = slot + ScaleStaffGeometry.slotHalfWidth(gap) + ScaleStaffGeometry.SLOT_STROKE / 2 + ScaleStaffGeometry.SHAKE_DP
                assertTrue("$says: the shaken slot's right edge $slotRight is inside the card", slotRight <= width)
                val pillRight = slot + ScaleStaffGeometry.PILL_WIDTH / 2 + ScaleStaffGeometry.SHAKE_DP
                assertTrue("$says: the shaken pill's right edge $pillRight is inside the card", pillRight <= width)
            }
        }
    }

    // ---- what the staff draws ----

    private fun drawn(round: ScaleState, key: KeySignature, columns: Int = 5, signs: List<Accidental?> = List(round.notes.size) { null }) =
        ScaleStaffGeometry.drawn(round, key, signs, columns)

    @Test
    fun `the tonic is given in the slot before the first note`() {
        val notes = notesOf(g4, Mode.MAJOR, Span.OCTAVE)
        val drawn = drawn(ScaleState(notes = notes), KeySignature(1))
        assertEquals(listOf(DrawnHead(g4, null, shown = true)), drawn.heads)
        assertEquals(false, drawn.slotAsks)
        assertEquals(listOf(KeySignaturePlaces.Placed(10, SHARP)), drawn.keySigns)
    }

    @Test
    fun `a played note stands with its sign and the slot asks for the next`() {
        val notes = notesOf(d4, Mode.MAJOR, Span.TWO_OCTAVES)
        val signs = List(notes.size) { if (it == 2) SHARP else null }
        val drawn = drawn(ScaleState(notes = notes, played = played(notes, 3)), KeySignature(2), signs = signs)
        assertEquals(notes.take(3), drawn.heads.map { it.pitch })
        assertEquals(listOf(null, null, SHARP), drawn.heads.map { it.sign })
        assertEquals(listOf(false, false, false), drawn.heads.map { it.shown })
        assertEquals(true, drawn.slotAsks)
    }

    @Test
    fun `older notes go off to the left and a sign stays with its note`() {
        val notes = notesOf(d4, Mode.MAJOR, Span.TWO_OCTAVES)
        val signs = List(notes.size) { if (it == 6) NATURAL else null }
        val drawn = drawn(ScaleState(notes = notes, played = played(notes, 9)), KeySignature(2), columns = 5, signs = signs)
        assertEquals(notes.subList(4, 9), drawn.heads.map { it.pitch })
        assertEquals(listOf(null, null, NATURAL, null, null), drawn.heads.map { it.sign })
    }

    @Test
    fun `a shown note stands in the slot with its sign and no question`() {
        val notes = notesOf(d4, Mode.MAJOR, Span.TWO_OCTAVES)
        val signs = List(notes.size) { if (it == 9) SHARP else null }
        val round = ScaleState(notes = notes, played = played(notes, 9), misses = 2)
        val drawn = drawn(round, KeySignature(2), signs = signs)
        assertEquals(notes.subList(4, 9) + notes[9], drawn.heads.map { it.pitch })
        assertEquals(DrawnHead(notes[9], SHARP, shown = true), drawn.heads.last())
        assertEquals(false, drawn.slotAsks)
    }

    @Test
    fun `a note missed once is not shown yet`() {
        val notes = notesOf(g4, Mode.MAJOR, Span.OCTAVE)
        val drawn = drawn(ScaleState(notes = notes, played = played(notes, 2), misses = 1), KeySignature(1))
        assertEquals(2, drawn.heads.size)
        assertEquals(true, drawn.slotAsks)
    }

    @Test
    fun `when the round is over there is no slot`() {
        val notes = notesOf(g4, Mode.MAJOR, Span.OCTAVE)
        val drawn = drawn(ScaleState(notes = notes, played = played(notes, notes.size)), KeySignature(1))
        assertEquals(false, drawn.slotAsks)
        assertEquals(5, drawn.heads.size)
        assertEquals(false, drawn.heads.any { it.shown })
    }
}
