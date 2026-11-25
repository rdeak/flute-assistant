// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

import hr.bertlab.fluteassistant.domain.flute.BeamValue.BACKWARD_HOOK
import hr.bertlab.fluteassistant.domain.flute.BeamValue.BEGIN
import hr.bertlab.fluteassistant.domain.flute.BeamValue.CONTINUE
import hr.bertlab.fluteassistant.domain.flute.BeamValue.END
import hr.bertlab.fluteassistant.domain.flute.BeamValue.FORWARD_HOOK
import hr.bertlab.fluteassistant.domain.flute.LineMark.BarLine
import hr.bertlab.fluteassistant.domain.flute.LineMark.Breath
import hr.bertlab.fluteassistant.domain.flute.LineMark.Step
import hr.bertlab.fluteassistant.domain.flute.NoteLength.DOTTED_HALF
import hr.bertlab.fluteassistant.domain.flute.NoteLength.EIGHTH
import hr.bertlab.fluteassistant.domain.flute.NoteLength.HALF
import hr.bertlab.fluteassistant.domain.flute.NoteLength.QUARTER
import hr.bertlab.fluteassistant.domain.flute.NoteLength.SIXTEENTH
import hr.bertlab.fluteassistant.domain.flute.NoteLength.WHOLE
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.tuner.Accidental
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BarsTest {

    /** The pieces a step is written in: a [NoteLength] as the drawn value of its name, a [DrawnLength] as itself. */
    private fun lengths(vararg pieces: Any): List<StepPart> =
        pieces.map {
            when (it) {
                is NoteLength -> StepPart.Length(DrawnLength.valueOf(it.name))
                is DrawnLength -> StepPart.Length(it)
                else -> it as StepPart
            }
        }

    @Test
    fun `a hold makes the six lengths`() = assertEquals(listOf(1, 2, 4, 8, 12, 16), NoteLength.entries.map { it.sixteenths })

    @Test
    fun `a bar holds the signature's beats counted in quarter notes`() {
        assertEquals(8, Bars.sixteenthsPerBar(TimeSignature.TWO_FOUR))
        assertEquals(12, Bars.sixteenthsPerBar(TimeSignature.THREE_FOUR))
        assertEquals(16, Bars.sixteenthsPerBar(TimeSignature.FOUR_FOUR))
        assertEquals(20, Bars.sixteenthsPerBar(TimeSignature.FIVE_FOUR))
        assertEquals(12, Bars.sixteenthsPerBar(TimeSignature.SIX_EIGHT))
        assertEquals(6, Bars.sixteenthsPerBar(TimeSignature.THREE_EIGHT))
        assertEquals(16, Bars.sixteenthsPerBar(TimeSignature.TWO_TWO))
    }

    @Test
    fun `a bar line follows every full bar, the last one too`() {
        val tune = listOf(TuneNote(60, QUARTER), TuneNote(62, QUARTER), TuneNote(64, HALF), TuneNote(65, QUARTER), TuneNote(67, DOTTED_HALF))
        assertEquals(
            listOf(
                Step(0, lengths(QUARTER)), Step(1, lengths(QUARTER)), Step(2, lengths(HALF)), BarLine,
                Step(3, lengths(QUARTER)), Step(4, lengths(DOTTED_HALF)), BarLine,
            ),
            Bars.write(tune, TimeSignature.FOUR_FOUR),
        )
    }

    @Test
    fun `a note held into the next bar is split there and tied`() {
        val tune = listOf(TuneNote(60, DOTTED_HALF), TuneNote(69, HALF), TuneNote(67, QUARTER))
        assertEquals(
            listOf(Step(0, lengths(DOTTED_HALF)), Step(1, lengths(QUARTER, BarLine, QUARTER)), Step(2, lengths(QUARTER))),
            Bars.write(tune, TimeSignature.FOUR_FOUR),
        )
    }

    @Test
    fun `a rest is split at the bar line the same way`() {
        val tune = listOf(TuneNote(60, QUARTER), TuneRest(WHOLE))
        assertEquals(
            listOf(Step(0, lengths(QUARTER)), Step(1, lengths(HALF, BarLine, HALF))), // two beats into the second bar
            Bars.write(tune, TimeSignature.THREE_FOUR),
        )
    }

    @Test
    fun `a breath takes no time and stays where it was put`() {
        val tune = listOf(TuneNote(60, HALF), TuneNote(62, HALF), TuneBreath, TuneNote(64, HALF), TuneBreath)
        assertEquals(
            listOf(Step(0, lengths(HALF)), Step(1, lengths(HALF)), BarLine, Breath(2), Step(3, lengths(HALF)), Breath(4)),
            Bars.write(tune, TimeSignature.FOUR_FOUR),
        )
    }

    @Test
    fun `a piece with no single symbol is written as tied lengths`() {
        // 3/8: a bar is a quarter and an eighth, so a half note after a quarter is an eighth and, over the bar line, a
        // dotted quarter filling the next bar (a quarter and an eighth until the book's split, 2026-11-25).
        val tune = listOf(TuneNote(60, QUARTER), TuneNote(62, HALF))
        assertEquals(
            listOf(Step(0, lengths(QUARTER)), Step(1, lengths(EIGHTH, BarLine, DrawnLength.DOTTED_QUARTER)), BarLine),
            Bars.write(tune, TimeSignature.THREE_EIGHT),
        )
        // 2/4: a whole note fills two bars.
        assertEquals(
            listOf(Step(0, lengths(HALF, BarLine, HALF)), BarLine),
            Bars.write(listOf(TuneNote(60, WHOLE)), TimeSignature.TWO_FOUR),
        )
    }

    @Test
    fun `six eight bars hold three quarter notes`() {
        val tune = listOf(TuneNote(60, QUARTER), TuneNote(62, HALF), TuneNote(64, QUARTER))
        assertEquals(
            // The half after a quarter shows the bar's second beat: an eighth tied to a dotted quarter (a half until 2026-11-25).
            listOf(Step(0, lengths(QUARTER)), Step(1, lengths(EIGHTH, DrawnLength.DOTTED_QUARTER)), BarLine, Step(2, lengths(QUARTER))),
            Bars.write(tune, TimeSignature.SIX_EIGHT),
        )
    }

    @Test
    fun `every piece of a step adds up to its length`() {
        val lengthsAll = NoteLength.entries
        for (signature in TimeSignature.entries) {
            val tune = List(40) { i -> if (i % 3 == 0) TuneRest(lengthsAll[i % 5]) else TuneNote(60, lengthsAll[(i * 2) % 5]) }
            val marks = Bars.write(tune, signature)
            val steps = marks.filterIsInstance<Step>()
            assertEquals(signature.name, tune.indices.toList(), steps.map { it.index })
            for (step in steps) {
                val total = step.parts.filterIsInstance<StepPart.Length>().sumOf { it.length.sixteenths }
                val expected = when (val item = tune[step.index]) {
                    is TuneNote -> item.length.sixteenths
                    is TuneRest -> item.length.sixteenths
                    TuneBreath -> 0
                }
                assertEquals("${signature.name} step ${step.index}", expected, total)
            }
            // Bar lines fall exactly on bar boundaries.
            var position = 0
            for (mark in marks) {
                val parts = if (mark is Step) mark.parts else listOf(mark)
                for (part in parts) {
                    when (part) {
                        is StepPart.Length -> position += part.length.sixteenths
                        BarLine -> assertTrue(signature.name, position > 0 && position % Bars.sixteenthsPerBar(signature) == 0)
                        else -> Unit
                    }
                }
            }
        }
    }

    @Test
    fun `nothing to write for an empty tune`() {
        assertTrue(Bars.write(emptyList(), TimeSignature.FOUR_FOUR).isEmpty())
    }

    @Test
    fun `the staff keeps the note before the lit step in view, so the lit step comes second`() {
        val tune = listOf(TuneNote(60, QUARTER), TuneNote(62, QUARTER), TuneNote(64, QUARTER), TuneNote(65, QUARTER), TuneNote(67, QUARTER))
        val marks = Bars.write(tune, TimeSignature.FOUR_FOUR) // S0 S1 S2 S3 | S4 |
        assertEquals(3, Bars.anchor(marks, tune, litIndex = 4)) // the bar line between them stays in view too
        assertEquals(1, Bars.anchor(marks, tune, litIndex = 2))
    }

    @Test
    fun `the first step lit, or no note before it, anchors the staff on itself`() {
        val tune = listOf(TuneRest(QUARTER), TuneNote(60, QUARTER), TuneNote(62, QUARTER))
        val marks = Bars.write(tune, TimeSignature.FOUR_FOUR)
        assertEquals(0, Bars.anchor(marks, tune, litIndex = 0))
        assertEquals(1, Bars.anchor(marks, tune, litIndex = 1)) // only a rest before it: no note to keep
    }

    @Test
    fun `rests and breaths between the last note and the lit step stay in view with it`() {
        val tune = listOf(TuneNote(60, QUARTER), TuneRest(QUARTER), TuneBreath, TuneNote(62, QUARTER))
        val marks = Bars.write(tune, TimeSignature.FOUR_FOUR) // S0 S1(rest) B2 S3
        assertEquals(0, Bars.anchor(marks, tune, litIndex = 3)) // the note the child last played, not the rest
        assertEquals(0, Bars.anchor(marks, tune, litIndex = 1)) // a lit rest, in Play, keeps the note before it too
    }

    @Test
    fun `nothing lit anchors the staff on its end`() {
        val tune = listOf(TuneNote(60, QUARTER), TuneNote(62, QUARTER))
        val marks = Bars.write(tune, TimeSignature.FOUR_FOUR)
        assertEquals(marks.lastIndex, Bars.anchor(marks, tune, litIndex = null))
        assertEquals(marks.lastIndex, Bars.anchor(marks, tune, litIndex = 7)) // an index past the tune: the end
    }

    // ---- Every written step knows its sign (2026-11-16, sharps and flats): the black note's own, or a natural ----

    private fun n(midi: Int, length: NoteLength = QUARTER) = TuneNote(midi, length)

    /** The signs of the steps [tune] is written in, in order, at 4/4. */
    private fun signs(vararg tune: TuneItem): List<Accidental?> =
        Bars.write(tune.toList(), TimeSignature.FOUR_FOUR).filterIsInstance<Step>().map { it.sign }

    @Test
    fun `a black note carries its own sign`() =
        assertEquals(listOf(Accidental.SHARP, null, Accidental.FLAT), signs(n(66), n(67), n(70)))

    @Test
    fun `a white note after its own sharp in the bar gets a natural`() {
        assertEquals(listOf(Accidental.SHARP, Accidental.NATURAL), signs(n(66), n(65)))
        assertEquals(listOf(Accidental.FLAT, Accidental.NATURAL), signs(n(70), n(71)))
    }

    @Test
    fun `another note between does not cancel the sharp`() =
        assertEquals(listOf(Accidental.SHARP, null, Accidental.NATURAL), signs(n(66), n(67), n(65)))

    @Test
    fun `a sign above c3 is written and cancelled as below it`() =
        assertEquals(listOf(Accidental.SHARP, Accidental.NATURAL), signs(n(90), n(89))) // F♯6 then F6

    @Test
    fun `a natural holds, so the next one needs none`() {
        assertEquals(listOf(Accidental.SHARP, Accidental.NATURAL, null), signs(n(66), n(65), n(65)))
        assertEquals(listOf(Accidental.SHARP, Accidental.NATURAL, Accidental.SHARP, Accidental.NATURAL), signs(n(66), n(65), n(66), n(65)))
    }

    @Test
    fun `the next bar starts clean`() =
        assertEquals(listOf(Accidental.SHARP, null, null, null, null), signs(n(66), n(67), n(69), n(71), n(65)))

    @Test
    fun `another octave is another place`() =
        assertEquals(listOf(Accidental.SHARP, null), signs(n(66), n(77)))

    @Test
    fun `a rest or a breath between changes nothing`() {
        assertEquals(listOf(Accidental.SHARP, null, Accidental.NATURAL), signs(n(66), TuneRest(QUARTER), n(65)))
        assertEquals(listOf(Accidental.SHARP, Accidental.NATURAL), signs(n(66), TuneBreath, n(65)))
    }

    @Test
    fun `a sharp whose note crosses into the next bar does not reach it`() =
        // The F♯ begins on beat 4 and runs three beats into bar 2; the F after it is in bar 2, which began clean.
        assertEquals(listOf(null, null, null, Accidental.SHARP, null), signs(n(60), n(62), n(64), n(66, WHOLE), n(65)))

    @Test
    fun `white notes alone carry nothing`() =
        assertEquals(listOf(null, null), signs(n(65), n(67)))

    // ---- The book's split (2026-11-25, spec 2026-11-25-held-note-over-bar-design.md): pieces follow the beat ----

    @Test
    fun `a beat group starts on every beat in x4 and 2-2 and on every accent in x8`() {
        assertEquals(listOf(0, 4, 8, 12), Bars.beatStarts(TimeSignature.FOUR_FOUR))
        assertEquals(listOf(0, 4, 8, 12, 16), Bars.beatStarts(TimeSignature.FIVE_FOUR))
        assertEquals(listOf(0, 8), Bars.beatStarts(TimeSignature.TWO_TWO))
        assertEquals(listOf(0), Bars.beatStarts(TimeSignature.THREE_EIGHT))
        assertEquals(listOf(0, 6), Bars.beatStarts(TimeSignature.SIX_EIGHT))
        assertEquals(listOf(0, 4, 8), Bars.beatStarts(TimeSignature.SEVEN_EIGHT))
        assertEquals(listOf(0, 6, 12), Bars.beatStarts(TimeSignature.NINE_EIGHT))
        assertEquals(listOf(0, 6, 12, 18), Bars.beatStarts(TimeSignature.TWELVE_EIGHT))
    }

    /** One row of the spec's table: in [signature], after [before], [step] is written as [written]. */
    private class Row(val signature: TimeSignature, val before: List<TuneItem>, val step: TuneNote, vararg val written: Any)

    private fun c(length: NoteLength) = TuneNote(60, length)

    @Test
    fun `a held note is written as a book writes it`() {
        val dq = DrawnLength.DOTTED_QUARTER
        val rows = listOf(
            // The user's bar: f¹ g¹ a¹ as quick taps, then h¹ held three beats.
            Row(TimeSignature.FOUR_FOUR, listOf(TuneNote(65, EIGHTH), TuneNote(67, EIGHTH), TuneNote(69, EIGHTH)), TuneNote(71, DOTTED_HALF), EIGHTH, HALF, BarLine, EIGHTH),
            Row(TimeSignature.FOUR_FOUR, listOf(c(HALF), c(EIGHTH)), c(HALF), EIGHTH, QUARTER, BarLine, EIGHTH),
            // A hold makes no 1½ or 2½ beats: the dotted quarter, and a half and an eighth, come at a bar's start.
            Row(TimeSignature.FOUR_FOUR, listOf(c(QUARTER), c(QUARTER), c(QUARTER), c(EIGHTH)), c(HALF), EIGHTH, BarLine, dq),
            Row(TimeSignature.FOUR_FOUR, listOf(c(QUARTER)), c(HALF), HALF), // a half on beat 2, as books allow
            Row(TimeSignature.FOUR_FOUR, listOf(c(HALF), c(EIGHTH)), c(WHOLE), EIGHTH, QUARTER, BarLine, HALF, EIGHTH),
            Row(TimeSignature.THREE_FOUR, listOf(c(HALF)), c(HALF), QUARTER, BarLine, QUARTER),
            Row(TimeSignature.SIX_EIGHT, emptyList(), c(HALF), dq, EIGHTH),
            Row(TimeSignature.SIX_EIGHT, emptyList(), c(DOTTED_HALF), DOTTED_HALF), // the bar's end counts as a group's start
            Row(TimeSignature.SIX_EIGHT, listOf(c(EIGHTH)), c(QUARTER), QUARTER), // ends on the group's start
            Row(TimeSignature.SIX_EIGHT, listOf(c(QUARTER)), c(QUARTER), EIGHTH, EIGHTH),
            Row(TimeSignature.THREE_EIGHT, listOf(c(QUARTER)), c(HALF), EIGHTH, BarLine, dq),
            Row(TimeSignature.TWO_TWO, listOf(c(QUARTER)), c(HALF), QUARTER, QUARTER),
            Row(TimeSignature.FIVE_FOUR, listOf(c(EIGHTH)), c(WHOLE), EIGHTH, DOTTED_HALF, EIGHTH),
            Row(TimeSignature.SEVEN_EIGHT, emptyList(), c(WHOLE), HALF, dq, BarLine, EIGHTH),
            Row(TimeSignature.NINE_EIGHT, emptyList(), c(WHOLE), DOTTED_HALF, QUARTER),
            Row(TimeSignature.TWELVE_EIGHT, listOf(c(QUARTER)), c(WHOLE), EIGHTH, DOTTED_HALF, EIGHTH),
        )
        for (row in rows) {
            val tune = row.before + row.step
            val step = Bars.write(tune, row.signature).filterIsInstance<Step>().single { it.index == tune.lastIndex }
            assertEquals("${row.signature.label} after ${row.before.map { it.length }}", lengths(*row.written), step.parts)
        }
    }

    /** The tunes the properties run over in [signature]'s bars: the 40 steps of the sum check, and a seeded random 200. */
    private fun propertyTunes(): List<List<TuneItem>> {
        val all = NoteLength.entries
        val mixed = List(40) { i -> if (i % 3 == 0) TuneRest(all[i % 5]) else TuneNote(60, all[(i * 2) % 5]) }
        val random = kotlin.random.Random(7)
        val wild = List(200) {
            when (random.nextInt(8)) {
                0 -> TuneBreath
                1 -> TuneRest(all.random(random))
                else -> TuneNote(60 + random.nextInt(25), all.random(random))
            }
        }
        return listOf(mixed, wild)
    }

    @Test
    fun `no piece hides a beat`() {
        for (signature in TimeSignature.entries) {
            val bar = Bars.sixteenthsPerBar(signature)
            val starts = Bars.beatStarts(signature)
            for (tune in propertyTunes()) {
                var position = 0
                for (mark in Bars.write(tune, signature)) {
                    val parts = if (mark is Step) mark.parts else listOf(mark)
                    for (part in parts) {
                        if (part !is StepPart.Length) continue
                        val p = position % bar
                        val end = p + part.length.sixteenths
                        val next = starts.firstOrNull { it > p } ?: bar
                        val what = "${signature.label}: ${part.length} at $p"
                        when {
                            p !in starts -> assertTrue(what, end <= next)
                            signature.noteValue == 8 -> assertTrue(what, end <= next || end in starts || end == bar)
                        }
                        // Off the eighth grid a piece keeps the book's inner pulse (2026-11-25).
                        val pulse = if (signature.noteValue == 8) 2 else 4
                        if (p % 2 == 1) assertTrue("$what: off the eighths", end <= (p / pulse + 1) * pulse)
                        position += part.length.sixteenths
                    }
                }
            }
        }
    }

    // ---- Beams (2026-11-25): the eighth pieces of notes in one beat group are joined ----

    private fun beamsOf(tune: List<TuneItem>, signature: TimeSignature): List<List<Pair<Int, Int>>> =
        Bars.beams(tune, Bars.write(tune, signature), signature).map { beam -> beam.pieces.map { it.step to it.piece } }

    private fun eighths(count: Int) = List(count) { TuneNote(60 + it, EIGHTH) }

    @Test
    fun `eighths are beamed by the beat`() {
        // The user's bar: f¹ g¹ on beat 1, a¹ and h¹'s first piece on beat 2; h¹'s eighth after the bar line keeps its flag.
        val tune = listOf(TuneNote(65, EIGHTH), TuneNote(67, EIGHTH), TuneNote(69, EIGHTH), TuneNote(71, DOTTED_HALF))
        assertEquals(listOf(listOf(0 to 0, 1 to 0), listOf(2 to 0, 3 to 0)), beamsOf(tune, TimeSignature.FOUR_FOUR))
    }

    @Test
    fun `two-two beams up to four eighths a beat`() =
        assertEquals(listOf((0..3).map { it to 0 }, (4..7).map { it to 0 }), beamsOf(eighths(8), TimeSignature.TWO_TWO))

    @Test
    fun `x8 beams its own groups`() {
        assertEquals(listOf(listOf(0, 1, 2), listOf(3, 4, 5)), beamsOf(eighths(6), TimeSignature.SIX_EIGHT).map { b -> b.map { it.first } })
        assertEquals(listOf(listOf(0, 1), listOf(2, 3), listOf(4, 5, 6)), beamsOf(eighths(7), TimeSignature.SEVEN_EIGHT).map { b -> b.map { it.first } })
        assertEquals(listOf(listOf(0, 1, 2)), beamsOf(eighths(3), TimeSignature.THREE_EIGHT).map { b -> b.map { it.first } })
    }

    @Test
    fun `a rest or a breath ends a beam`() {
        val tune = listOf(TuneNote(60, EIGHTH), TuneRest(EIGHTH), TuneNote(62, EIGHTH), TuneBreath, TuneNote(64, EIGHTH))
        assertEquals(emptyList<List<Pair<Int, Int>>>(), beamsOf(tune, TimeSignature.FOUR_FOUR))
    }

    @Test
    fun `a tied note's eighth is beamed with its neighbour, and a lone one keeps its flag`() {
        // The quarter on the second half of beat 2 is written eighth ⌒ eighth: its first piece joins the eighth before
        // it, its second stands alone on beat 3.
        val tune = listOf(TuneNote(60, QUARTER), TuneNote(62, EIGHTH), TuneNote(64, QUARTER))
        assertEquals(listOf(listOf(1 to 0, 2 to 0)), beamsOf(tune, TimeSignature.FOUR_FOUR))
    }

    @Test
    fun `a quarter between eighths ends the beam`() {
        val tune = listOf(TuneNote(60, EIGHTH), TuneNote(62, QUARTER), TuneNote(64, EIGHTH))
        assertEquals(emptyList<List<Pair<Int, Int>>>(), beamsOf(tune, TimeSignature.TWO_TWO))
    }

    /**
     * Every written thing of [marks] in order, with where each piece starts in the tune's time: (step, piece) for a
     * piece, null for anything else (a breath, a bar line), so "one after another" means neighbours in [written].
     */
    private class Written(marks: List<LineMark>) {
        val written = mutableListOf<Pair<Int, Int>?>()
        val startOf = mutableMapOf<Pair<Int, Int>, Int>()
        val lengthOf = mutableMapOf<Pair<Int, Int>, DrawnLength>()

        init {
            var time = 0
            for (mark in marks) {
                if (mark !is Step) {
                    written += null
                    continue
                }
                var piece = 0
                for (part in mark.parts) {
                    if (part !is StepPart.Length) {
                        written += null
                        continue
                    }
                    val at = mark.index to piece++
                    written += at
                    startOf[at] = time
                    lengthOf[at] = part.length
                    time += part.length.sixteenths
                }
            }
        }
    }

    @Test
    fun `every beam joins notes shorter than a quarter in one beat group, one after another`() {
        val run = List(60) { TuneNote(60 + it % 12, NoteLength.entries[it % 5]) }
        for (signature in TimeSignature.entries) {
            val bar = Bars.sixteenthsPerBar(signature)
            val starts = Bars.beatStarts(signature)
            for (tune in propertyTunes() + listOf(run)) {
                val marks = Bars.write(tune, signature)
                val (written, startOf) = Written(marks).let { it.written to it.startOf }
                fun lengthOf(at: Pair<Int, Int>) = Written(marks).lengthOf.getValue(at)
                for (beam in Bars.beams(tune, marks, signature)) {
                    val pieces = beam.pieces.map { it.step to it.piece }
                    val what = "${signature.label}: $pieces"
                    assertTrue(what, pieces.size >= 2)
                    for (at in pieces) {
                        assertTrue(what, tune[at.first] is TuneNote)
                        assertTrue(what, lengthOf(at).sixteenths < DrawnLength.QUARTER.sixteenths)
                    }
                    // The second beam, worked out afresh from the timeline: sixteenths side by side in one span (a quarter
                    // beat in x/4 and 2/2, the group in x/8) are joined; a lone one hooks inwards at the beam's ends, and
                    // between them forward on an eighth, backward off it.
                    assertEquals(what, pieces.size, beam.second.size)
                    fun span(k: Int): Pair<Int, Int> {
                        val t = startOf.getValue(pieces[k])
                        return t / bar to if (signature.noteValue == 8) starts.last { it <= t % bar } else t % bar / 4
                    }
                    fun six(k: Int) = k in pieces.indices && lengthOf(pieces[k]) == DrawnLength.SIXTEENTH
                    pieces.indices.forEach { k ->
                        val before = six(k - 1) && span(k - 1) == span(k)
                        val after = six(k + 1) && span(k + 1) == span(k)
                        val expected = when {
                            !six(k) -> null
                            before && after -> CONTINUE
                            before -> END
                            after -> BEGIN
                            k == 0 -> FORWARD_HOOK
                            k == pieces.lastIndex -> BACKWARD_HOOK
                            startOf.getValue(pieces[k]) % bar % 2 == 0 -> FORWARD_HOOK
                            else -> BACKWARD_HOOK
                        }
                        assertEquals("$what, piece $k", expected, beam.second[k])
                    }
                    val first = startOf.getValue(pieces.first())
                    val group = first / bar to starts.last { it <= first % bar }
                    for (at in pieces) {
                        val t = startOf.getValue(at)
                        assertEquals(what, group, t / bar to starts.last { it <= t % bar })
                    }
                    for ((a, b) in pieces.zipWithNext()) assertEquals(what, written.indexOf(a) + 1, written.indexOf(b))
                }
            }
        }
    }

    @Test
    fun `no two neighbouring note pieces shorter than a quarter in one beat group keep their flags`() {
        val run = List(60) { TuneNote(60 + it % 12, NoteLength.entries[it % 5]) }
        var checked = 0
        for (signature in TimeSignature.entries) {
            val bar = Bars.sixteenthsPerBar(signature)
            val starts = Bars.beatStarts(signature)
            fun groupOf(time: Int) = time / bar to starts.last { it <= time % bar }
            for (tune in propertyTunes() + listOf(run)) {
                val marks = Bars.write(tune, signature)
                val w = Written(marks)
                val beamOf = Bars.beams(tune, marks, signature).flatMapIndexed { k, beam -> beam.pieces.map { (it.step to it.piece) to k } }.toMap()
                fun noteEighth(at: Pair<Int, Int>) = tune[at.first] is TuneNote && w.lengthOf.getValue(at).sixteenths < DrawnLength.QUARTER.sixteenths
                for ((a, b) in w.written.zipWithNext()) {
                    if (a == null || b == null || !noteEighth(a) || !noteEighth(b)) continue
                    if (groupOf(w.startOf.getValue(a)) != groupOf(w.startOf.getValue(b))) continue
                    val what = "${signature.label}: $a and $b"
                    assertTrue(what, beamOf[a] != null && beamOf[a] == beamOf[b])
                    checked++
                }
            }
        }
        assertTrue("pairs checked: $checked", checked > 50)
    }

    @Test
    fun `a rest is written with a dotted quarter where the beat asks for one`() {
        // 6/8: a quarter and an eighth fill the first group; the half rest fills the second with a dotted quarter rest and
        // runs an eighth into the next bar.
        val tune = listOf(TuneNote(60, QUARTER), TuneNote(62, EIGHTH), TuneRest(HALF))
        val rest = Bars.write(tune, TimeSignature.SIX_EIGHT).filterIsInstance<Step>().single { it.index == 2 }
        assertEquals(lengths(DrawnLength.DOTTED_QUARTER, BarLine, EIGHTH), rest.parts)
    }

    // ---- Sixteenths (2026-11-25, the teacher's ask): the split keeps the book's inner pulse, the second beam ----

    private val s = TuneNote(60, SIXTEENTH)
    private val e = TuneNote(60, EIGHTH)
    private val q = TuneNote(62, QUARTER)
    private val h = TuneNote(62, HALF)

    /** The parts of the step written for [index] of [tune] in [signature]'s bars. */
    private fun partsOf(tune: List<TuneItem>, signature: TimeSignature, index: Int): List<StepPart> =
        Bars.write(tune, signature).filterIsInstance<Step>().single { it.index == index }.parts

    private fun secondsOf(tune: List<TuneItem>, signature: TimeSignature): List<List<BeamValue?>> =
        Bars.beams(tune, Bars.write(tune, signature), signature).map { it.second }

    @Test
    fun `a quarter a sixteenth after the beat is a dotted eighth tied to a sixteenth`() =
        assertEquals(lengths(DrawnLength.DOTTED_EIGHTH, SIXTEENTH), partsOf(listOf(s, q), TimeSignature.FOUR_FOUR, 1))

    @Test
    fun `six eight keeps the eighth pulse`() =
        // A half from sixteenth 1: to the eighth (1 to 2), today's fill to the group (2 to 6), then on the group (6 to 9).
        // Longest first would give a quarter across the eighth pulse: quarter, sixteenth, dotted eighth.
        assertEquals(lengths(SIXTEENTH, QUARTER, DrawnLength.DOTTED_EIGHTH), partsOf(listOf(s, h), TimeSignature.SIX_EIGHT, 1))

    @Test
    fun `two two keeps the quarter pulse`() =
        // Longest first would give a dotted quarter across the quarter beat: dotted quarter, sixteenth, sixteenth.
        assertEquals(lengths(DrawnLength.DOTTED_EIGHTH, QUARTER, SIXTEENTH), partsOf(listOf(s, h), TimeSignature.TWO_TWO, 1))

    @Test
    fun `an eighth then a half in two two is still an eighth, then a dotted quarter tied to an eighth`() =
        assertEquals(lengths(DrawnLength.DOTTED_QUARTER, EIGHTH), partsOf(listOf(e, h), TimeSignature.TWO_TWO, 1))

    @Test
    fun `four sixteenths are one beam with a second beam over all four`() {
        val tune = List(4) { TuneNote(60 + it, SIXTEENTH) }
        assertEquals(listOf((0..3).map { it to 0 }), beamsOf(tune, TimeSignature.FOUR_FOUR))
        assertEquals(listOf(listOf(BEGIN, CONTINUE, CONTINUE, END)), secondsOf(tune, TimeSignature.FOUR_FOUR))
    }

    @Test
    fun `an eighth and two sixteenths share one beam, the second over the sixteenths`() {
        val tune = listOf(TuneNote(60, EIGHTH), TuneNote(62, SIXTEENTH), TuneNote(64, SIXTEENTH))
        assertEquals(listOf(listOf(0 to 0, 1 to 0, 2 to 0)), beamsOf(tune, TimeSignature.FOUR_FOUR))
        assertEquals(listOf(listOf(null, BEGIN, END)), secondsOf(tune, TimeSignature.FOUR_FOUR))
    }

    @Test
    fun `a sixteenth before a dotted eighth hooks forward, after one hooks backward`() {
        // 16, then a quarter from the second sixteenth: dotted eighth tied to a sixteenth on the next beat, alone there.
        val snap = listOf(TuneNote(60, SIXTEENTH), TuneNote(62, QUARTER))
        assertEquals(listOf(listOf(0 to 0, 1 to 0)), beamsOf(snap, TimeSignature.FOUR_FOUR))
        assertEquals(listOf(listOf(FORWARD_HOOK, null)), secondsOf(snap, TimeSignature.FOUR_FOUR))
        // 62 runs from sixteenth 15 over the bar line, its tail a dotted eighth on beat 1, beamed with 64 after it.
        val dotted = listOf(
            TuneNote(60, HALF), TuneNote(60, QUARTER), TuneNote(60, EIGHTH), TuneNote(60, SIXTEENTH), TuneNote(62, QUARTER),
            TuneNote(64, SIXTEENTH),
        )
        assertEquals(lengths(SIXTEENTH, BarLine, DrawnLength.DOTTED_EIGHTH), partsOf(dotted, TimeSignature.FOUR_FOUR, 4))
        assertEquals(listOf(listOf(2 to 0, 3 to 0, 4 to 0), listOf(4 to 1, 5 to 0)), beamsOf(dotted, TimeSignature.FOUR_FOUR))
        assertEquals(listOf(listOf(null, BEGIN, END), listOf(null, BACKWARD_HOOK)), secondsOf(dotted, TimeSignature.FOUR_FOUR))
    }

    @Test
    fun `a lone sixteenth keeps its flags`() =
        assertEquals(emptyList<List<Pair<Int, Int>>>(), beamsOf(listOf(s, TuneRest(SIXTEENTH), TuneNote(62, EIGHTH)), TimeSignature.FOUR_FOUR))

    @Test
    fun `two two beams eight sixteenths a half and breaks the second beam at the quarter`() {
        val tune = List(8) { TuneNote(60 + it, SIXTEENTH) }
        assertEquals(listOf((0..7).map { it to 0 }), beamsOf(tune, TimeSignature.TWO_TWO))
        assertEquals(listOf(listOf(BEGIN, CONTINUE, CONTINUE, END, BEGIN, CONTINUE, CONTINUE, END)), secondsOf(tune, TimeSignature.TWO_TWO))
    }

    @Test
    fun `six eight's second beam runs through the group`() =
        assertEquals(
            listOf(listOf(BEGIN, CONTINUE, CONTINUE, CONTINUE, CONTINUE, END)),
            secondsOf(List(6) { TuneNote(60 + it, SIXTEENTH) }, TimeSignature.SIX_EIGHT),
        )

    @Test
    fun `eighths alone carry no second beam`() =
        assertTrue(secondsOf(eighths(8), TimeSignature.FOUR_FOUR).flatten().all { it == null })

    // ---- Part 3 (2026-11-25, "follow book approach for every note"): a tie between presses is written as one note ----

    /** Notes of [midi] joined one after another by the ⌒ key: a tie run. */
    private fun tie(vararg lengths: NoteLength, midi: Int = 60) = lengths.mapIndexed { i, l -> TuneNote(midi, l, joined = i > 0) }

    /** The one Step written for the tie run that starts at [index] of [tune]. */
    private fun runOf(tune: List<TuneItem>, signature: TimeSignature, index: Int): Step =
        Bars.write(tune, signature).filterIsInstance<Step>().single { it.index == index }

    @Test
    fun `a tie is written as the one note a book writes for its whole length`() {
        val rows = listOf(
            // 4/4, from the bar's start unless a lead comes first.
            TieRow(TimeSignature.FOUR_FOUR, emptyList(), tie(EIGHTH, SIXTEENTH), DrawnLength.DOTTED_EIGHTH),
            TieRow(TimeSignature.FOUR_FOUR, emptyList(), tie(QUARTER, EIGHTH), DrawnLength.DOTTED_QUARTER),
            TieRow(TimeSignature.FOUR_FOUR, emptyList(), tie(QUARTER, QUARTER), HALF),
            TieRow(TimeSignature.FOUR_FOUR, emptyList(), tie(HALF, HALF), WHOLE),
            TieRow(TimeSignature.FOUR_FOUR, listOf(TuneNote(62, QUARTER)), tie(QUARTER, HALF), DOTTED_HALF),
            TieRow(TimeSignature.FOUR_FOUR, emptyList(), tie(QUARTER, EIGHTH, EIGHTH), HALF),
            TieRow(TimeSignature.FOUR_FOUR, listOf(TuneNote(62, HALF), TuneNote(62, QUARTER)), tie(QUARTER, QUARTER), QUARTER, BarLine, QUARTER),
        )
        for (row in rows) {
            val tune = row.before + row.run
            val step = runOf(tune, row.signature, row.before.size)
            val what = "${row.signature.label} after ${row.before.map { it.length }}: ${row.run.map { it.length }}"
            assertEquals(what, row.before.size + row.run.size - 1, step.last)
            assertEquals(what, lengths(*row.written), step.parts)
            assertEquals("$what: one step for the run", 1, Bars.write(tune, row.signature).count { it is Step && it.index >= row.before.size })
        }
    }

    /** One row of part 3: in [signature], after [before], the tie run [run] is written as [written]. */
    private class TieRow(val signature: TimeSignature, val before: List<TuneItem>, val run: List<TuneNote>, vararg val written: Any)

    @Test
    fun `a slur to another note or another octave is not merged`() {
        for (tune in listOf(listOf(TuneNote(60, QUARTER), TuneNote(62, QUARTER, joined = true)), listOf(TuneNote(60, QUARTER), TuneNote(72, QUARTER, joined = true)))) {
            val steps = Bars.write(tune, TimeSignature.FOUR_FOUR).filterIsInstance<Step>()
            assertEquals(listOf(0 to 0, 1 to 1), steps.map { it.index to it.last })
        }
    }

    @Test
    fun `a tied black note over a bar line draws its sign once and the next bar starts clean`() {
        // d¹ half, d¹ quarter, then c♯¹ tied over the bar line, then c♯¹ again in the new bar.
        val tune = listOf(TuneNote(62, HALF), TuneNote(62, QUARTER), TuneNote(61, QUARTER), TuneNote(61, QUARTER, joined = true), TuneNote(61, QUARTER))
        val steps = Bars.write(tune, TimeSignature.FOUR_FOUR).filterIsInstance<Step>()
        val run = steps.single { it.index == 2 }
        assertEquals(3, run.last)
        assertEquals(Accidental.SHARP, run.sign)
        assertEquals(lengths(QUARTER, BarLine, QUARTER), run.parts)
        assertEquals(Accidental.SHARP, steps.single { it.index == 4 }.sign)
    }

    @Test
    fun `a tie run's short pieces are beamed under its first index`() {
        // An eighth tied to a sixteenth (a dotted eighth) and a sixteenth: one beam, the run's piece keyed by its first step.
        val tune = tie(EIGHTH, SIXTEENTH) + TuneNote(62, SIXTEENTH)
        assertEquals(listOf(listOf(0 to 0, 2 to 0)), beamsOf(tune, TimeSignature.FOUR_FOUR))
        assertEquals(listOf(listOf(null, BACKWARD_HOOK)), secondsOf(tune, TimeSignature.FOUR_FOUR))
    }

    @Test
    fun `the staff anchors on the mark that covers the lit step`() {
        val tune = listOf(TuneNote(64, QUARTER)) + tie(QUARTER, EIGHTH)
        val marks = Bars.write(tune, TimeSignature.FOUR_FOUR)
        // The second press of the tie is lit: the run's mark is the lit one, and the note before it is the anchor.
        assertEquals(marks.indexOfFirst { it is Step && it.index == 0 }, Bars.anchor(marks, tune, 2))
        assertTrue((marks.first { it is Step && it.index == 1 } as Step).covers(2))
    }
}
