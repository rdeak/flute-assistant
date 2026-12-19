// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.scales

import hr.bertlab.fluteassistant.domain.scales.Mode.HARMONIC_MINOR
import hr.bertlab.fluteassistant.domain.scales.Mode.MAJOR
import hr.bertlab.fluteassistant.domain.scales.Mode.MELODIC_MINOR
import hr.bertlab.fluteassistant.domain.scales.Mode.NATURAL_MINOR
import hr.bertlab.fluteassistant.domain.scales.Shape.ARPEGGIO
import hr.bertlab.fluteassistant.domain.scales.Shape.CHROMATIC
import hr.bertlab.fluteassistant.domain.scales.Shape.DIMINISHED_SEVENTH
import hr.bertlab.fluteassistant.domain.scales.Shape.DOMINANT_SEVENTH
import hr.bertlab.fluteassistant.domain.scales.Shape.SCALE
import hr.bertlab.fluteassistant.domain.scales.Span.OCTAVE
import hr.bertlab.fluteassistant.domain.scales.Span.TWELFTH
import hr.bertlab.fluteassistant.domain.scales.Span.TWO_OCTAVES
import hr.bertlab.fluteassistant.domain.score.Letter.A
import hr.bertlab.fluteassistant.domain.score.Letter.B
import hr.bertlab.fluteassistant.domain.score.Letter.C
import hr.bertlab.fluteassistant.domain.score.Letter.D
import hr.bertlab.fluteassistant.domain.score.Letter.E
import hr.bertlab.fluteassistant.domain.score.Letter.F
import hr.bertlab.fluteassistant.domain.score.Letter.G
import hr.bertlab.fluteassistant.domain.score.Letter
import hr.bertlab.fluteassistant.domain.score.Pitch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ScaleNotesTest {
    private fun p(letter: Letter, alter: Int, octave: Int) = Pitch(letter, alter, octave)

    @Test
    fun `G major over an octave goes up and down once, top note once`() = assertEquals(
        listOf(
            p(G, 0, 4), p(A, 0, 4), p(B, 0, 4), p(C, 0, 5), p(D, 0, 5), p(E, 0, 5), p(F, 1, 5), p(G, 0, 5),
            p(F, 1, 5), p(E, 0, 5), p(D, 0, 5), p(C, 0, 5), p(B, 0, 4), p(A, 0, 4), p(G, 0, 4),
        ),
        ScaleNotes.of(Scale(p(G, 0, 4), MAJOR, OCTAVE, SCALE)),
    )

    @Test
    fun `F major to a twelfth is 23 notes from F4 to C6 with B flat`() {
        val notes = ScaleNotes.of(Scale(p(F, 0, 4), MAJOR, TWELFTH, SCALE))
        assertEquals(23, notes.size)
        assertEquals(p(C, 0, 6), notes[11])
        assertEquals(p(F, 0, 4), notes.last())
        assertTrue(p(B, -1, 4) in notes && p(B, -1, 5) in notes)
    }

    @Test
    fun `A minor harmonic has G sharp both ways`() {
        val notes = ScaleNotes.of(Scale(p(A, 0, 4), HARMONIC_MINOR, OCTAVE, SCALE))
        assertEquals(p(G, 1, 5), notes[6])
        assertEquals(p(G, 1, 5), notes[8])
        assertEquals(p(F, 0, 5), notes[5])
    }

    @Test
    fun `A minor melodic raises six and seven going up and lowers them coming down`() {
        val notes = ScaleNotes.of(Scale(p(A, 0, 4), MELODIC_MINOR, OCTAVE, SCALE))
        assertEquals(p(F, 1, 5), notes[5])
        assertEquals(p(G, 1, 5), notes[6])
        assertEquals(p(A, 0, 5), notes[7])
        assertEquals(p(G, 0, 5), notes[8])
        assertEquals(p(F, 0, 5), notes[9])
    }

    @Test
    fun `E minor natural has only F sharp`() {
        val notes = ScaleNotes.of(Scale(p(E, 0, 4), NATURAL_MINOR, OCTAVE, SCALE))
        assertTrue(notes.all { if (it.letter == F) it.alter == 1 else it.alter == 0 })
    }

    @Test
    fun `E minor harmonic is spelled with D sharp, not E flat`() =
        assertEquals(p(D, 1, 5), ScaleNotes.of(Scale(p(E, 0, 4), HARMONIC_MINOR, OCTAVE, SCALE))[6])

    @Test
    fun `E minor arpeggio to a twelfth`() = assertEquals(
        listOf(p(E, 0, 4), p(G, 0, 4), p(B, 0, 4), p(E, 0, 5), p(G, 0, 5), p(B, 0, 5), p(G, 0, 5), p(E, 0, 5), p(B, 0, 4), p(G, 0, 4), p(E, 0, 4)),
        ScaleNotes.of(Scale(p(E, 0, 4), NATURAL_MINOR, TWELFTH, ARPEGGIO)),
    )

    @Test
    fun `two octaves of C major arpeggio`() = assertEquals(
        listOf(p(C, 0, 4), p(E, 0, 4), p(G, 0, 4), p(C, 0, 5), p(E, 0, 5), p(G, 0, 5), p(C, 0, 6), p(G, 0, 5), p(E, 0, 5), p(C, 0, 5), p(G, 0, 4), p(E, 0, 4), p(C, 0, 4)),
        ScaleNotes.of(Scale(p(C, 0, 4), MAJOR, TWO_OCTAVES, ARPEGGIO)),
    )

    @Test
    fun `a scale from C5 starts there`() =
        assertEquals(listOf(p(C, 0, 5), p(C, 0, 6), p(C, 0, 5)), ScaleNotes.of(Scale(p(C, 0, 5), MAJOR, OCTAVE, SCALE)).let { listOf(it.first(), it[7], it.last()) })

    @Test
    fun `E flat major and B minor harmonic keep their own spelling`() {
        assertTrue(p(A, -1, 4) in ScaleNotes.of(Scale(p(E, -1, 4), MAJOR, OCTAVE, SCALE)))
        assertTrue(p(A, 1, 5) in ScaleNotes.of(Scale(p(B, 0, 4), HARMONIC_MINOR, OCTAVE, SCALE)))
    }

    // Grades 3-5 (2026-12-03, spec `2026-12-02-library-scales-grades-3-5-design.md`).

    @Test
    fun `chromatic on G goes up in sharps and down in flats`() = assertEquals(
        listOf(
            p(G, 0, 4), p(G, 1, 4), p(A, 0, 4), p(A, 1, 4), p(B, 0, 4), p(C, 0, 5), p(C, 1, 5), p(D, 0, 5), p(D, 1, 5), p(E, 0, 5), p(F, 0, 5), p(F, 1, 5),
            p(G, 0, 5),
            p(G, -1, 5), p(F, 0, 5), p(E, 0, 5), p(E, -1, 5), p(D, 0, 5), p(D, -1, 5), p(C, 0, 5), p(B, 0, 4), p(B, -1, 4), p(A, 0, 4), p(A, -1, 4), p(G, 0, 4),
        ),
        ScaleNotes.of(Scale(p(G, 0, 4), MAJOR, OCTAVE, CHROMATIC)),
    )

    @Test
    fun `chromatic on C sharp starts and ends on C sharp`() {
        val notes = ScaleNotes.of(Scale(p(C, 1, 4), MAJOR, TWO_OCTAVES, CHROMATIC))
        assertEquals(49, notes.size)
        assertEquals(p(C, 1, 4), notes.first())
        assertEquals(p(C, 1, 6), notes[24])
        assertEquals(p(C, 1, 4), notes.last())
        assertEquals(p(C, 1, 5), notes[12]) // up in sharps
        assertEquals(p(C, 1, 5), notes[36]) // the tonic keeps its name at every octave, down too
        assertEquals(p(E, -1, 5), notes[34]) // down in flats
        assertEquals((61..85).toList() + (84 downTo 61).toList(), notes.map { it.midi })
    }

    @Test
    fun `dominant seventh in G, from D, resolving to G`() = assertEquals(
        listOf(
            p(D, 0, 4), p(F, 1, 4), p(A, 0, 4), p(C, 0, 5), p(D, 0, 5), p(F, 1, 5), p(A, 0, 5), p(C, 0, 6), p(D, 0, 6),
            p(C, 0, 6), p(A, 0, 5), p(F, 1, 5), p(D, 0, 5), p(C, 0, 5), p(A, 0, 4), p(F, 1, 4), p(D, 0, 4),
            p(G, 0, 4),
        ),
        ScaleNotes.of(Scale(p(G, 0, 4), MAJOR, TWO_OCTAVES, DOMINANT_SEVENTH)),
    )

    @Test
    fun `dominant seventh in B flat, from F, resolving to B flat`() {
        val notes = ScaleNotes.of(Scale(p(B, -1, 4), MAJOR, TWO_OCTAVES, DOMINANT_SEVENTH))
        assertEquals(listOf(p(F, 0, 4), p(A, 0, 4), p(C, 0, 5), p(E, -1, 5), p(F, 0, 5)), notes.take(5))
        assertEquals(p(F, 0, 6), notes[8])
        assertEquals(listOf(p(F, 0, 4), p(B, -1, 4)), notes.takeLast(2))
    }

    @Test
    fun `diminished seventh on E flat`() = assertEquals(
        listOf(
            p(E, -1, 4), p(G, -1, 4), p(A, 0, 4), p(C, 0, 5), p(E, -1, 5), p(G, -1, 5), p(A, 0, 5), p(C, 0, 6), p(E, -1, 6),
            p(C, 0, 6), p(A, 0, 5), p(G, -1, 5), p(E, -1, 5), p(C, 0, 5), p(A, 0, 4), p(G, -1, 4), p(E, -1, 4),
        ),
        ScaleNotes.of(Scale(p(E, -1, 4), MAJOR, TWO_OCTAVES, DIMINISHED_SEVENTH)),
    )

    // Spellings the files rest on, checked here as well as by the files themselves (the review of 2026-12-03).

    @Test
    fun `F sharp minor harmonic has E sharp`() =
        assertEquals(p(E, 1, 5), ScaleNotes.of(Scale(p(F, 1, 4), HARMONIC_MINOR, TWO_OCTAVES, SCALE))[6])

    @Test
    fun `A flat major has D flat`() = assertTrue(p(D, -1, 5) in ScaleNotes.of(Scale(p(A, -1, 4), MAJOR, TWO_OCTAVES, SCALE)))

    @Test
    fun `F minor melodic has D and E natural going up and E flat and D flat coming down`() {
        val notes = ScaleNotes.of(Scale(p(F, 0, 4), MELODIC_MINOR, OCTAVE, SCALE))
        assertEquals(listOf(p(D, 0, 5), p(E, 0, 5)), notes.subList(5, 7))
        assertEquals(listOf(p(E, -1, 5), p(D, -1, 5)), notes.subList(8, 10))
    }

    @Test
    fun `the dominant seventh in A has G sharp`() =
        assertTrue(p(G, 1, 4) in ScaleNotes.of(Scale(p(A, 0, 4), MAJOR, TWO_OCTAVES, DOMINANT_SEVENTH)))

    /** The diminished seventh's letters suit E♭ (the syllabus's one); a root they would spell with a double sign is refused. */
    @Test
    fun `a diminished seventh that would need a double sign is refused`() {
        assertThrows(IllegalArgumentException::class.java) { ScaleNotes.of(Scale(p(C, 1, 4), MAJOR, TWO_OCTAVES, DIMINISHED_SEVENTH)) }
    }

    @Test
    fun `the sevenths go an octave or two, never a twelfth`() {
        assertThrows(IllegalArgumentException::class.java) { ScaleNotes.of(Scale(p(G, 0, 4), MAJOR, TWELFTH, DOMINANT_SEVENTH)) }
        assertThrows(IllegalArgumentException::class.java) { ScaleNotes.of(Scale(p(E, -1, 4), MAJOR, TWELFTH, DIMINISHED_SEVENTH)) }
    }

    @Test
    fun `the key a file is written under`() {
        assertEquals(0, ScaleNotes.keyFor(Scale(p(G, 0, 4), MAJOR, OCTAVE, CHROMATIC)).fifths)
        assertEquals(0, ScaleNotes.keyFor(Scale(p(E, -1, 4), MAJOR, TWO_OCTAVES, DIMINISHED_SEVENTH)).fifths)
        assertEquals(3, ScaleNotes.keyFor(Scale(p(A, 0, 4), MAJOR, TWO_OCTAVES, DOMINANT_SEVENTH)).fifths)
        assertEquals(-2, ScaleNotes.keyFor(Scale(p(B, -1, 4), MAJOR, TWO_OCTAVES, DOMINANT_SEVENTH)).fifths)
        assertEquals(-4, ScaleNotes.keyFor(Scale(p(F, 0, 4), HARMONIC_MINOR, TWO_OCTAVES, SCALE)).fifths)
        assertEquals(-4, ScaleNotes.keyFor(Scale(p(A, -1, 4), MAJOR, TWO_OCTAVES, ARPEGGIO)).fifths)
    }

    @Test
    fun `key signatures`() {
        assertEquals(1, ScaleNotes.keyOf(p(G, 0, 4), MAJOR).fifths)
        assertEquals(-1, ScaleNotes.keyOf(p(F, 0, 4), MAJOR).fifths)
        assertEquals(0, ScaleNotes.keyOf(p(C, 0, 5), MAJOR).fifths)
        assertEquals(1, ScaleNotes.keyOf(p(E, 0, 4), NATURAL_MINOR).fifths)
        assertEquals(1, ScaleNotes.keyOf(p(E, 0, 4), HARMONIC_MINOR).fifths)
        assertEquals(0, ScaleNotes.keyOf(p(A, 0, 4), MELODIC_MINOR).fifths)
        assertEquals(-1, ScaleNotes.keyOf(p(D, 0, 4), NATURAL_MINOR).fifths)
        assertEquals(-3, ScaleNotes.keyOf(p(E, -1, 4), MAJOR).fifths)
        assertEquals(2, ScaleNotes.keyOf(p(B, 0, 4), NATURAL_MINOR).fifths)
        assertEquals(3, ScaleNotes.keyOf(p(F, 1, 4), NATURAL_MINOR).fifths)
    }
}
