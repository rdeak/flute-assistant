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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScaleChoiceTest {

    private fun pitch(letter: Letter, alter: Int, octave: Int) = Pitch(letter, alter, octave)

    private val gScale = KeyScale(ScaleKey.G_MAJOR)
    private val gArpeggio = KeyArpeggio(ScaleKey.G_MAJOR)
    private val eMinor = KeyScale(ScaleKey.E_MINOR)
    private val eMinorArpeggio = KeyArpeggio(ScaleKey.E_MINOR)

    @Test
    fun `a fresh install has the natural minor and every thing over one octave`() {
        assertEquals(Mode.NATURAL_MINOR, ScaleChoice.DEFAULT.form)
        assertEquals("no range stored", emptyMap<ScaleItem, Span>(), ScaleChoice.DEFAULT.ranges)
        assertEquals(ScaleTurn(gScale, Scale(pitch(Letter.G, 0, 4), Mode.MAJOR, Span.OCTAVE, Shape.SCALE)), ScaleChoice.DEFAULT.turnOf(gScale))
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
            ScaleKey.entries.filter { !it.minor },
        )
        assertEquals(
            listOf(
                ScaleKey.A_MINOR, ScaleKey.E_MINOR, ScaleKey.B_MINOR, ScaleKey.F_SHARP_MINOR,
                ScaleKey.D_MINOR, ScaleKey.G_MINOR, ScaleKey.C_MINOR, ScaleKey.F_MINOR,
            ),
            ScaleKey.entries.filter { it.minor },
        )
    }

    @Test
    fun `C major over one octave starts on C5, over a twelfth or two octaves on C4, scale and arpeggio alike`() {
        assertEquals(pitch(Letter.C, 0, 5), ScaleKey.C_MAJOR.tonicFor(Span.OCTAVE))
        assertEquals(pitch(Letter.C, 0, 4), ScaleKey.C_MAJOR.tonicFor(Span.TWELFTH))
        assertEquals(pitch(Letter.C, 0, 4), ScaleKey.C_MAJOR.tonicFor(Span.TWO_OCTAVES))

        for (item in listOf(KeyScale(ScaleKey.C_MAJOR), KeyArpeggio(ScaleKey.C_MAJOR))) {
            val oneOctave = ScaleChoice.DEFAULT
            assertEquals(pitch(Letter.C, 0, 5), oneOctave.turnOf(item).scale.tonic)
            assertEquals(pitch(Letter.C, 0, 4), oneOctave.further(item).turnOf(item).scale.tonic)
            assertEquals(pitch(Letter.C, 0, 4), oneOctave.further(item).further(item).turnOf(item).scale.tonic)
        }
    }

    @Test
    fun `c minor starts on C4 at every span, and no other key moves with the span`() {
        Span.entries.forEach { span ->
            assertEquals(pitch(Letter.C, 0, 4), ScaleKey.C_MINOR.tonicFor(span))
            ScaleKey.entries.filter { it != ScaleKey.C_MAJOR }.forEach { assertEquals(it.tonic, it.tonicFor(span)) }
        }
    }

    @Test
    fun `a tapped thing is its scale in the chosen form over its own range`() {
        val choice = ScaleChoice.DEFAULT.withForm(Mode.HARMONIC_MINOR).further(eMinor)
        assertEquals(ScaleTurn(eMinor, eMinor.scale(Span.TWELFTH, Mode.HARMONIC_MINOR)), choice.turnOf(eMinor))
        assertEquals("another minor has the one form too, and its own range", Mode.HARMONIC_MINOR to Span.OCTAVE,
            choice.turnOf(KeyScale(ScaleKey.A_MINOR)).scale.let { it.mode to it.span })
        assertEquals("a major takes no form", Mode.MAJOR, choice.turnOf(gScale).scale.mode)
        assertEquals("a minor's arpeggio is the natural minor's, whatever the form", Mode.NATURAL_MINOR, choice.turnOf(eMinorArpeggio).scale.mode)
        assertEquals(Mode.MAJOR, choice.turnOf(gArpeggio).scale.mode)
        assertEquals(Shape.CHROMATIC, choice.turnOf(ChromaticScale.FROM_G).scale.shape)
        assertEquals(Shape.DOMINANT_SEVENTH, choice.turnOf(SeventhChord.DOMINANT_IN_G).scale.shape)
        assertEquals(Shape.DIMINISHED_SEVENTH, choice.turnOf(SeventhChord.DIMINISHED_FROM_E_FLAT).scale.shape)
    }

    @Test
    fun `one form is chosen, and a mode that is no minor form changes nothing`() {
        val harmonic = ScaleChoice.DEFAULT.withForm(Mode.HARMONIC_MINOR)
        assertEquals(Mode.HARMONIC_MINOR, harmonic.form)
        assertEquals(harmonic, harmonic.withForm(Mode.HARMONIC_MINOR))
        assertEquals(harmonic, harmonic.withForm(Mode.MAJOR))
        assertEquals(ScaleChoice.DEFAULT, harmonic.withForm(Mode.NATURAL_MINOR))
        assertEquals("the ranges stay", ScaleChoice.DEFAULT.further(gScale).ranges, harmonic.further(gScale).withForm(Mode.MELODIC_MINOR).ranges)
    }

    @Test
    fun `a thing goes one octave until she changes it`() {
        ScaleItems.ALL.forEach { assertEquals(it.storedName, Span.OCTAVE, ScaleChoice.DEFAULT.turnOf(it).scale.span) }

        val further = ScaleChoice.DEFAULT.further(gScale)
        assertEquals(Span.TWELFTH, further.rangeOf(gScale))
        assertEquals("another key's scale keeps its own", Span.OCTAVE, further.rangeOf(KeyScale(ScaleKey.D_MAJOR)))
        assertEquals("the same key's arpeggio keeps its own", Span.OCTAVE, further.rangeOf(gArpeggio))
        assertEquals("a minor scale has one range for all its forms", setOf(Span.TWELFTH),
            ScaleChoice.FORMS.map { ScaleChoice.DEFAULT.further(eMinor).turnOf(eMinor, it).scale.span }.toSet())
    }

    @Test
    fun `further steps through its ranges and round again`() {
        var choice = ScaleChoice.DEFAULT
        val scales = (1..4).map { choice = choice.further(gScale); choice.rangeOf(gScale) }
        assertEquals(listOf(Span.TWELFTH, Span.TWO_OCTAVES, Span.OCTAVE, Span.TWELFTH), scales)

        choice = ScaleChoice.DEFAULT
        val sevenths = (1..3).map { choice = choice.further(SeventhChord.DOMINANT_IN_G); choice.rangeOf(SeventhChord.DOMINANT_IN_G) }
        assertEquals("a seventh goes an octave or two", listOf(Span.TWO_OCTAVES, Span.OCTAVE, Span.TWO_OCTAVES), sevenths)

        val chromatic = ScaleChoice.DEFAULT.further(ChromaticScale.FROM_F)
        assertEquals("a chromatic scale takes a twelfth as a scale does", Span.TWELFTH, chromatic.rangeOf(ChromaticScale.FROM_F))
    }

    @Test
    fun `round again to the first leaves no entry, so what means the same is equal`() {
        val round = ScaleChoice.DEFAULT.further(gScale).further(gScale).further(gScale)
        assertEquals(ScaleChoice.DEFAULT, round)
        assertEquals(ScaleChoice.DEFAULT, ScaleChoice.DEFAULT.further(SeventhChord.DOMINANT_IN_A).further(SeventhChord.DOMINANT_IN_A))
    }

    /** The name button's round: the same thing in the round's own form, whichever is chosen by now, at the range the choice holds. */
    @Test
    fun `a turn can be asked in the round's own form`() {
        val choice = ScaleChoice.DEFAULT.further(eMinor)
        assertEquals(ScaleTurn(eMinor, eMinor.scale(Span.TWELFTH, Mode.HARMONIC_MINOR)), choice.turnOf(eMinor, Mode.HARMONIC_MINOR))
        assertEquals("a major round's own mode is no form", ScaleTurn(gScale, gScale.scale(Span.OCTAVE)), choice.turnOf(gScale, Mode.MAJOR))
    }

    @Test
    fun `a range a thing cannot take reads as its first`() {
        val choice = ScaleChoice(Mode.NATURAL_MINOR, mapOf(SeventhChord.DOMINANT_IN_G to Span.TWELFTH))

        assertEquals(Span.OCTAVE, choice.rangeOf(SeventhChord.DOMINANT_IN_G))
        assertEquals(Span.OCTAVE, choice.turnOf(SeventhChord.DOMINANT_IN_G).scale.span)
        assertEquals("further from there is the next after the first", Span.TWO_OCTAVES, choice.further(SeventhChord.DOMINANT_IN_G).rangeOf(SeventhChord.DOMINANT_IN_G))
        assertEquals("and it is never written", emptySet<String>(), choice.encodeRanges())
    }

    @Test
    fun `nothing stored is the fresh install`() {
        assertEquals(ScaleChoice.DEFAULT, ScaleChoice.decode(null, null))
    }

    /** Until 2026-12-22 any of the forms could be on together (2.2.0 and 2.2.1 store such sets): the first in the chips' order is the one. */
    @Test
    fun `several stored forms read as the first in the chips' order, none readable as the natural`() {
        fun form(vararg stored: String) = ScaleChoice.decode(stored.toSet(), null).form
        assertEquals(Mode.NATURAL_MINOR, form("MELODIC_MINOR", "HARMONIC_MINOR", "NATURAL_MINOR"))
        assertEquals(Mode.HARMONIC_MINOR, form("MELODIC_MINOR", "HARMONIC_MINOR"))
        assertEquals("a name that is no minor form is dropped", Mode.MELODIC_MINOR, form("MAJOR", "LYDIAN", "MELODIC_MINOR"))
        assertEquals(Mode.NATURAL_MINOR, form("MAJOR"))
        assertEquals(Mode.NATURAL_MINOR, form())
    }

    @Test
    fun `a range entry is dropped when it does not parse, names no thing or names a range the thing cannot take`() {
        val decoded = ScaleChoice.decode(
            null,
            setOf(
                "SCALE/G_MAJOR:TWELFTH",
                "ARPEGGIO/E_MINOR:TWO_OCTAVES",
                "SEVENTH/DOMINANT_IN_G:TWELFTH",
                "SEVENTH/DOMINANT_IN_A:TWO_OCTAVES",
                "CHROMATIC/FROM_X:TWELFTH",
                "SCALE/FROM_G:TWELFTH",
                "SCALES/G_MAJOR:TWELFTH",
                "SCALE/D_MAJOR:THREE_OCTAVES",
                "SCALE/D_MAJOR",
                "D_MAJOR:TWELFTH",
                "SCALE/A_MAJOR:TWELFTH:TWO_OCTAVES",
                "SCALE/C_MAJOR/X:TWELFTH",
                "",
            ),
        )
        assertEquals(
            mapOf(gScale to Span.TWELFTH, eMinorArpeggio to Span.TWO_OCTAVES, SeventhChord.DOMINANT_IN_A to Span.TWO_OCTAVES),
            decoded.ranges,
        )
        assertEquals("a range at the thing's first means nothing stored", emptyMap<ScaleItem, Span>(), ScaleChoice.decode(null, setOf("SCALE/G_MAJOR:OCTAVE")).ranges)
    }

    @Test
    fun `encode writes the one form and every range not the first`() {
        val choice = ScaleChoice.DEFAULT.withForm(Mode.MELODIC_MINOR)
            .further(SeventhChord.DOMINANT_IN_G).further(KeyScale(ScaleKey.B_FLAT_MAJOR)).further(ChromaticScale.FROM_D).further(ChromaticScale.FROM_D)

        assertEquals(setOf("MELODIC_MINOR"), choice.encodeForms())
        assertEquals(setOf("SEVENTH/DOMINANT_IN_G:TWO_OCTAVES", "SCALE/B_FLAT_MAJOR:TWELFTH", "CHROMATIC/FROM_D:TWO_OCTAVES"), choice.encodeRanges())
        assertEquals(emptySet<String>(), ScaleChoice.DEFAULT.encodeRanges())
    }

    @Test
    fun `encode then decode gives the choice back, ranges too`() {
        val choice = ScaleChoice.DEFAULT.withForm(Mode.HARMONIC_MINOR)
            .further(SeventhChord.DOMINANT_IN_G).further(KeyArpeggio(ScaleKey.C_MAJOR)).further(KeyArpeggio(ScaleKey.C_MAJOR)).further(KeyScale(ScaleKey.A_MINOR))
        for (each in listOf(choice, ScaleChoice.DEFAULT)) assertEquals(each, ScaleChoice.decode(each.encodeForms(), each.encodeRanges()))
    }

    @Test
    fun `every turn of every key at every span starts on its tonic and comes back to it`() {
        for (span in Span.entries) for (form in ScaleChoice.FORMS) for (key in ScaleKey.entries) for (item in listOf(KeyScale(key), KeyArpeggio(key))) {
            val turn = ScaleChoice(form, mapOf(item to span)).turnOf(item)
            val midis = ScaleNotes.of(turn.scale).map { it.midi }
            assertEquals("it starts on its tonic", key.tonicFor(span), turn.scale.tonic)
            assertEquals("it comes back to it", turn.scale.tonic.midi, midis.last())
            assertEquals(span, turn.scale.span)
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
    fun `the forms the chips offer, in their order`() {
        assertEquals(listOf(Mode.NATURAL_MINOR, Mode.HARMONIC_MINOR, Mode.MELODIC_MINOR), ScaleChoice.FORMS)
    }
}
