// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.notes

import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.scales.Scale
import hr.bertlab.fluteassistant.domain.scales.ScaleNotes
import hr.bertlab.fluteassistant.domain.scales.Shape
import hr.bertlab.fluteassistant.domain.scales.Span
import hr.bertlab.fluteassistant.domain.score.Letter
import hr.bertlab.fluteassistant.domain.score.Pitch
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScaleChoiceTest {

    private fun pitch(letter: Letter, alter: Int, octave: Int) = Pitch(letter, alter, octave)

    /** Every key, both plays, every form, at [span]: the widest choice there is. */
    private fun everything(span: Span) = ScaleChoice(
        keys = ScaleKey.entries.toSet(),
        play = ScaleChoice.PLAYS.toSet(),
        forms = ScaleChoice.FORMS.toSet(),
        span = span,
    )

    @Test
    fun `a fresh install plays G major, one octave, as a scale`() {
        val g4 = pitch(Letter.G, 0, 4)

        assertEquals(
            listOf(ScaleTurn(ScaleKey.G_MAJOR, Scale(g4, Mode.MAJOR, Span.OCTAVE, Shape.SCALE))),
            ScaleChoice.DEFAULT.turns(),
        )
    }

    @Test
    fun `each tonic stands at its lowest on the flute`() {
        ScaleKey.entries.forEach { assertTrue("${it.name} at ${it.tonic.midi}", it.tonic.midi in 60..71) }

        assertEquals(pitch(Letter.B, -1, 4), ScaleKey.B_FLAT_MAJOR.tonic)
        assertEquals(pitch(Letter.F, 1, 4), ScaleKey.F_SHARP_MINOR.tonic)
        assertEquals(
            listOf(
                pitch(Letter.C, 0, 4), pitch(Letter.G, 0, 4), pitch(Letter.D, 0, 4), pitch(Letter.A, 0, 4),
                pitch(Letter.E, 0, 4), pitch(Letter.F, 0, 4), pitch(Letter.B, -1, 4), pitch(Letter.E, -1, 4),
                pitch(Letter.A, -1, 4), pitch(Letter.A, 0, 4), pitch(Letter.E, 0, 4), pitch(Letter.B, 0, 4),
                pitch(Letter.F, 1, 4), pitch(Letter.D, 0, 4), pitch(Letter.G, 0, 4), pitch(Letter.C, 0, 4),
                pitch(Letter.F, 0, 4),
            ),
            ScaleKey.entries.map { it.tonic },
        )
    }

    @Test
    fun `each key knows if it is a minor, and the keys are told apart as majors and minors`() {
        assertEquals(
            listOf(
                ScaleKey.C_MAJOR, ScaleKey.G_MAJOR, ScaleKey.D_MAJOR, ScaleKey.A_MAJOR, ScaleKey.E_MAJOR, ScaleKey.F_MAJOR,
                ScaleKey.B_FLAT_MAJOR, ScaleKey.E_FLAT_MAJOR, ScaleKey.A_FLAT_MAJOR,
            ),
            ScaleKey.MAJORS,
        )
        assertEquals(
            listOf(
                ScaleKey.A_MINOR, ScaleKey.E_MINOR, ScaleKey.B_MINOR, ScaleKey.F_SHARP_MINOR,
                ScaleKey.D_MINOR, ScaleKey.G_MINOR, ScaleKey.C_MINOR, ScaleKey.F_MINOR,
            ),
            ScaleKey.MINORS,
        )
        assertTrue(ScaleKey.MAJORS.none { it.minor })
        assertTrue(ScaleKey.MINORS.all { it.minor })
    }

    @Test
    fun `C major over one octave starts on C5, over a twelfth or two octaves on C4`() {
        assertEquals(pitch(Letter.C, 0, 5), ScaleKey.C_MAJOR.tonicFor(Span.OCTAVE))
        assertEquals(pitch(Letter.C, 0, 4), ScaleKey.C_MAJOR.tonicFor(Span.TWELFTH))
        assertEquals(pitch(Letter.C, 0, 4), ScaleKey.C_MAJOR.tonicFor(Span.TWO_OCTAVES))

        val oneOctave = ScaleChoice(setOf(ScaleKey.C_MAJOR), setOf(Shape.SCALE), setOf(Mode.NATURAL_MINOR), Span.OCTAVE)
        assertEquals(pitch(Letter.C, 0, 5), oneOctave.turns().single().scale.tonic)
        assertEquals(pitch(Letter.C, 0, 4), oneOctave.withSpan(Span.TWELFTH).turns().single().scale.tonic)
        assertEquals(pitch(Letter.C, 0, 4), oneOctave.withSpan(Span.TWO_OCTAVES).turns().single().scale.tonic)
    }

    @Test
    fun `c minor starts on C4 at every span, and no other key moves with the span`() {
        Span.entries.forEach { span ->
            assertEquals(pitch(Letter.C, 0, 4), ScaleKey.C_MINOR.tonicFor(span))
            ScaleKey.entries.filter { it != ScaleKey.C_MAJOR }.forEach { assertEquals(it.tonic, it.tonicFor(span)) }
        }
    }

    @Test
    fun `a minor key takes each chosen form as a scale and one arpeggio whatever the forms`() {
        val choice = ScaleChoice(
            setOf(ScaleKey.E_MINOR), setOf(Shape.SCALE, Shape.ARPEGGIO),
            setOf(Mode.NATURAL_MINOR, Mode.HARMONIC_MINOR, Mode.MELODIC_MINOR), Span.OCTAVE,
        )

        val turns = choice.turns()
        val scales = turns.filter { it.scale.shape == Shape.SCALE }
        val arpeggios = turns.filter { it.scale.shape == Shape.ARPEGGIO }

        assertEquals(4, turns.size)
        assertEquals(setOf(Mode.NATURAL_MINOR, Mode.HARMONIC_MINOR, Mode.MELODIC_MINOR), scales.map { it.scale.mode }.toSet())
        assertEquals(3, scales.size)
        assertEquals(1, arpeggios.size)
        assertEquals(Mode.NATURAL_MINOR, arpeggios.single().scale.mode)
    }

    @Test
    fun `a minor key's arpeggio is natural even when natural is not among the chosen forms`() {
        val choice = ScaleChoice(setOf(ScaleKey.E_MINOR), setOf(Shape.ARPEGGIO), setOf(Mode.MELODIC_MINOR), Span.OCTAVE)

        assertEquals(listOf(Mode.NATURAL_MINOR), choice.turns().map { it.scale.mode })

        val scalesOnly = choice.copy(play = setOf(Shape.SCALE))
        assertEquals(listOf(Mode.MELODIC_MINOR), scalesOnly.turns().map { it.scale.mode })
    }

    @Test
    fun `a major key ignores the forms`() {
        val choice = ScaleChoice(
            setOf(ScaleKey.G_MAJOR), setOf(Shape.SCALE, Shape.ARPEGGIO),
            setOf(Mode.NATURAL_MINOR, Mode.HARMONIC_MINOR, Mode.MELODIC_MINOR), Span.OCTAVE,
        )

        val turns = choice.turns()

        assertEquals(2, turns.size)
        assertTrue(turns.all { it.scale.mode == Mode.MAJOR })
        assertEquals(setOf(Shape.SCALE, Shape.ARPEGGIO), turns.map { it.scale.shape }.toSet())
    }

    @Test
    fun `the turns come in a fixed order whatever order the sets were built in`() {
        val forward = ScaleChoice(
            linkedSetOf(ScaleKey.A_MINOR, ScaleKey.G_MAJOR, ScaleKey.D_MINOR), linkedSetOf(Shape.ARPEGGIO, Shape.SCALE),
            linkedSetOf(Mode.MELODIC_MINOR, Mode.HARMONIC_MINOR), Span.TWELFTH,
        )
        val backward = ScaleChoice(
            linkedSetOf(ScaleKey.D_MINOR, ScaleKey.G_MAJOR, ScaleKey.A_MINOR), linkedSetOf(Shape.SCALE, Shape.ARPEGGIO),
            linkedSetOf(Mode.HARMONIC_MINOR, Mode.MELODIC_MINOR), Span.TWELFTH,
        )

        assertEquals(forward.turns(), backward.turns())
        assertEquals(
            "keys in the order of the keys, each key's scales (forms in the order of the forms) before its arpeggio",
            listOf(
                ScaleKey.G_MAJOR to Shape.SCALE, ScaleKey.G_MAJOR to Shape.ARPEGGIO,
                ScaleKey.A_MINOR to Shape.SCALE, ScaleKey.A_MINOR to Shape.SCALE, ScaleKey.A_MINOR to Shape.ARPEGGIO,
                ScaleKey.D_MINOR to Shape.SCALE, ScaleKey.D_MINOR to Shape.SCALE, ScaleKey.D_MINOR to Shape.ARPEGGIO,
            ),
            forward.turns().map { it.key to it.scale.shape },
        )
        assertEquals(
            listOf(Mode.HARMONIC_MINOR, Mode.MELODIC_MINOR),
            forward.turns().filter { it.key == ScaleKey.A_MINOR && it.scale.shape == Shape.SCALE }.map { it.scale.mode },
        )
    }

    @Test
    fun `the last key, the last play and the last form cannot be switched off`() {
        val only = ScaleChoice.DEFAULT

        assertEquals(only, only.toggledKey(ScaleKey.G_MAJOR))
        assertEquals(only, only.toggledPlay(Shape.SCALE))
        assertEquals(only, only.toggledForm(Mode.NATURAL_MINOR))
    }

    @Test
    fun `a switch not at its last goes off and on again`() {
        val two = ScaleChoice.DEFAULT.toggledKey(ScaleKey.D_MINOR).toggledPlay(Shape.ARPEGGIO).toggledForm(Mode.HARMONIC_MINOR)

        assertEquals(setOf(ScaleKey.G_MAJOR, ScaleKey.D_MINOR), two.keys)
        assertEquals(setOf(Shape.SCALE, Shape.ARPEGGIO), two.play)
        assertEquals(setOf(Mode.NATURAL_MINOR, Mode.HARMONIC_MINOR), two.forms)

        val back = two.toggledKey(ScaleKey.D_MINOR).toggledPlay(Shape.ARPEGGIO).toggledForm(Mode.HARMONIC_MINOR)
        assertEquals(ScaleChoice.DEFAULT, back)

        assertEquals(setOf(ScaleKey.D_MINOR), two.toggledKey(ScaleKey.G_MAJOR).keys)
        assertEquals(setOf(Shape.ARPEGGIO), two.toggledPlay(Shape.SCALE).play)
        assertEquals(setOf(Mode.HARMONIC_MINOR), two.toggledForm(Mode.NATURAL_MINOR).forms)
    }

    @Test
    fun `a play or a form of the wrong kind is never switched on`() {
        assertEquals(ScaleChoice.DEFAULT, ScaleChoice.DEFAULT.toggledPlay(Shape.CHROMATIC))
        assertEquals(ScaleChoice.DEFAULT, ScaleChoice.DEFAULT.toggledPlay(Shape.DOMINANT_SEVENTH))
        assertEquals(ScaleChoice.DEFAULT, ScaleChoice.DEFAULT.toggledForm(Mode.MAJOR))
    }

    @Test
    fun `the range changes alone`() {
        assertEquals(Span.TWO_OCTAVES, ScaleChoice.DEFAULT.withSpan(Span.TWO_OCTAVES).span)
        assertEquals(ScaleChoice.DEFAULT, ScaleChoice.DEFAULT.withSpan(Span.TWO_OCTAVES).withSpan(Span.OCTAVE))
    }

    @Test
    fun `the next turn is never the one just played when there is a choice`() {
        val choice = ScaleChoice.DEFAULT.toggledKey(ScaleKey.D_MAJOR).toggledPlay(Shape.ARPEGGIO)
        val turns = choice.turns()
        assertTrue(turns.size > 1)

        turns.forEach { previous ->
            (0..99).forEach { seed ->
                assertNotEquals("seed $seed after ${previous.key}", previous, choice.next(previous, Random(seed)))
            }
        }
    }

    @Test
    fun `with two turns the other one always comes`() {
        val choice = ScaleChoice.DEFAULT.toggledPlay(Shape.ARPEGGIO)
        val (scale, arpeggio) = choice.turns()

        (0..20).forEach { seed ->
            assertEquals(arpeggio, choice.next(scale, Random(seed)))
            assertEquals(scale, choice.next(arpeggio, Random(seed)))
        }
    }

    @Test
    fun `with one turn the same turn comes again`() {
        val only = ScaleChoice.DEFAULT.turns().single()

        (0..20).forEach { seed -> assertEquals(only, ScaleChoice.DEFAULT.next(only, Random(seed))) }
    }

    @Test
    fun `the first turn can be any, and a turn from before a change of choice does not count`() {
        val choice = ScaleChoice.DEFAULT.toggledKey(ScaleKey.D_MAJOR).toggledKey(ScaleKey.E_MINOR)
        val drawn = (0..99).map { choice.next(null, Random(it)) }.toSet()
        assertEquals(choice.turns().toSet(), drawn)

        val stale = ScaleTurn(ScaleKey.F_MINOR, Scale(ScaleKey.F_MINOR.tonic, Mode.NATURAL_MINOR, Span.OCTAVE, Shape.SCALE))
        val fromStale = (0..99).map { choice.next(stale, Random(it)) }.toSet()
        assertEquals(choice.turns().toSet(), fromStale)
    }

    @Test
    fun `the same seed draws the same turn`() {
        val choice = everything(Span.OCTAVE)

        assertEquals(choice.next(null, Random(7)), choice.next(null, Random(7)))
        assertEquals(
            (0..9).map { choice.next(null, Random(it)) },
            (0..9).map { choice.next(null, Random(it)) },
        )
    }

    @Test
    fun `stored names read back, unknown names and wrong kinds are dropped, an empty part is its default`() {
        assertEquals(
            ScaleChoice(setOf(ScaleKey.G_MAJOR), setOf(Shape.SCALE), setOf(Mode.HARMONIC_MINOR), Span.OCTAVE),
            ScaleChoice.decode(
                setOf("G_MAJOR", "H_MAJOR"), setOf("SCALE", "CHROMATIC"), setOf("MAJOR", "HARMONIC_MINOR"), "FOUR_OCTAVES",
            ),
        )
        assertEquals(ScaleChoice.DEFAULT, ScaleChoice.decode(null, null, null, null))
        assertEquals(ScaleChoice.DEFAULT, ScaleChoice.decode(emptySet(), emptySet(), emptySet(), ""))
    }

    @Test
    fun `a part with nothing readable in it is its default, the others are kept`() {
        val decoded = ScaleChoice.decode(setOf("nonsense"), setOf("ARPEGGIO"), setOf("MAJOR"), "TWELFTH")

        assertEquals(setOf(ScaleKey.G_MAJOR), decoded.keys)
        assertEquals(setOf(Shape.ARPEGGIO), decoded.play)
        assertEquals(setOf(Mode.NATURAL_MINOR), decoded.forms)
        assertEquals(Span.TWELFTH, decoded.span)
    }

    @Test
    fun `encode reads back every part`() {
        val choice = ScaleChoice(
            setOf(ScaleKey.B_FLAT_MAJOR, ScaleKey.F_SHARP_MINOR, ScaleKey.C_MAJOR),
            setOf(Shape.SCALE, Shape.ARPEGGIO),
            setOf(Mode.HARMONIC_MINOR, Mode.MELODIC_MINOR),
            Span.TWO_OCTAVES,
        )

        assertEquals(setOf("B_FLAT_MAJOR", "F_SHARP_MINOR", "C_MAJOR"), choice.encodeKeys())
        assertEquals(setOf("SCALE", "ARPEGGIO"), choice.encodePlay())
        assertEquals(setOf("HARMONIC_MINOR", "MELODIC_MINOR"), choice.encodeForms())
        assertEquals("TWO_OCTAVES", choice.encodeSpan())
        assertEquals(
            choice,
            ScaleChoice.decode(choice.encodeKeys(), choice.encodePlay(), choice.encodeForms(), choice.encodeSpan()),
        )
        assertEquals(
            ScaleChoice.DEFAULT,
            ScaleChoice.decode(
                ScaleChoice.DEFAULT.encodeKeys(), ScaleChoice.DEFAULT.encodePlay(),
                ScaleChoice.DEFAULT.encodeForms(), ScaleChoice.DEFAULT.encodeSpan(),
            ),
        )
    }

    @Test
    fun `the turns of a choice read back from storage come in the same order`() {
        val choice = everything(Span.TWELFTH)
        // SharedPreferences hands sets back in no order: a reversed copy stands for it.
        val decoded = ScaleChoice.decode(
            choice.encodeKeys().reversed().toSet(), choice.encodePlay().reversed().toSet(),
            choice.encodeForms().reversed().toSet(), choice.encodeSpan(),
        )

        assertEquals(choice.turns(), decoded.turns())
    }

    @Test
    fun `every turn of every key at every span stays between C4 and C7`() {
        Span.entries.forEach { span ->
            val turns = everything(span).turns()
            assertTrue(turns.isNotEmpty())
            turns.forEach { turn ->
                val midis = ScaleNotes.of(turn.scale).map { it.midi }
                assertTrue(
                    "${turn.key} ${turn.scale.shape} ${turn.scale.mode} over $span: ${midis.min()}..${midis.max()}",
                    midis.all { it in 60..96 },
                )
                assertEquals("it starts on its tonic", turn.key.tonicFor(span), turn.scale.tonic)
                assertEquals("it comes back to it", turn.scale.tonic.midi, midis.last())
            }
        }
    }

    @Test
    fun `the stored names of the keys never change`() {
        assertEquals(
            listOf(
                "C_MAJOR", "G_MAJOR", "D_MAJOR", "A_MAJOR", "E_MAJOR", "F_MAJOR", "B_FLAT_MAJOR", "E_FLAT_MAJOR", "A_FLAT_MAJOR",
                "A_MINOR", "E_MINOR", "B_MINOR", "F_SHARP_MINOR", "D_MINOR", "G_MINOR", "C_MINOR", "F_MINOR",
            ),
            ScaleKey.entries.map { it.name },
        )
    }

    @Test
    fun `the plays and forms the picker offers, in its order`() {
        assertEquals(listOf(Shape.SCALE, Shape.ARPEGGIO), ScaleChoice.PLAYS)
        assertEquals(listOf(Mode.NATURAL_MINOR, Mode.HARMONIC_MINOR, Mode.MELODIC_MINOR), ScaleChoice.FORMS)
    }
}
