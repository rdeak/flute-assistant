// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.notes

import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.scales.ScaleNotes
import hr.bertlab.fluteassistant.domain.scales.Shape
import hr.bertlab.fluteassistant.domain.scales.Span
import hr.bertlab.fluteassistant.domain.score.Letter
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.tuner.FluteRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The forty-two things the scales game can ask (2026-12-04, spec `2026-12-04-scales-lighter-pick-design.md`, "What can be chosen"). */
class ScaleItemTest {

    private fun pitch(letter: Letter, alter: Int, octave: Int) = Pitch(letter, alter, octave)

    @Suppress("KotlinMisorderedAssertEqualsArguments")
    @Test
    fun `forty-two things in their pages' order`() {
        assertEquals(42, ScaleItems.ALL.size)
        assertEquals(listOf(17, 17, 4, 4), ScaleKind.entries.map { ScaleItems.of(it).size })
        assertEquals(ScaleKind.entries.flatMap { ScaleItems.of(it) }, ScaleItems.ALL)
        assertEquals(listOf(ScaleKind.SCALE, ScaleKind.ARPEGGIO, ScaleKind.CHROMATIC, ScaleKind.SEVENTH), ScaleKind.entries)
        assertEquals("the keys as ScaleKey lists them", ScaleKey.entries.map(::KeyScale), ScaleItems.of(ScaleKind.SCALE))
        assertEquals(ScaleKey.entries.map(::KeyArpeggio), ScaleItems.of(ScaleKind.ARPEGGIO))
        assertEquals(
            listOf(ChromaticScale.FROM_G, ChromaticScale.FROM_D, ChromaticScale.FROM_C_SHARP, ChromaticScale.FROM_F),
            ScaleItems.of(ScaleKind.CHROMATIC),
        )
        assertEquals(
            "the three dominants, then the diminished",
            listOf(SeventhChord.DOMINANT_IN_G, SeventhChord.DOMINANT_IN_A, SeventhChord.DOMINANT_IN_B_FLAT, SeventhChord.DIMINISHED_FROM_E_FLAT),
            ScaleItems.of(ScaleKind.SEVENTH),
        )
        ScaleKind.entries.forEach { kind -> assertTrue("$kind", ScaleItems.of(kind).all { it.kind == kind }) }
        assertEquals("no thing twice", 42, ScaleItems.ALL.toSet().size)
    }

    @Test
    fun `stored names never change`() {
        assertEquals(listOf("FROM_G", "FROM_D", "FROM_C_SHARP", "FROM_F"), ScaleItems.of(ScaleKind.CHROMATIC).map { it.storedName })
        assertEquals(
            listOf("DOMINANT_IN_G", "DOMINANT_IN_A", "DOMINANT_IN_B_FLAT", "DIMINISHED_FROM_E_FLAT"),
            ScaleItems.of(ScaleKind.SEVENTH).map { it.storedName },
        )
        assertEquals("a scale is stored by its key's name", ScaleKey.entries.map { it.name }, ScaleItems.of(ScaleKind.SCALE).map { it.storedName })
        assertEquals("and an arpeggio too", ScaleKey.entries.map { it.name }, ScaleItems.of(ScaleKind.ARPEGGIO).map { it.storedName })
        assertEquals(listOf("SCALE", "ARPEGGIO", "CHROMATIC", "SEVENTH"), ScaleKind.entries.map { it.name })
    }

    @Suppress("KotlinMisorderedAssertEqualsArguments")
    @Test
    fun `a stored name is looked up in its kind's page`() {
        assertEquals(KeyScale(ScaleKey.G_MAJOR), ScaleItems.named(ScaleKind.SCALE, "G_MAJOR"))
        assertEquals(KeyArpeggio(ScaleKey.G_MAJOR), ScaleItems.named(ScaleKind.ARPEGGIO, "G_MAJOR"))
        assertEquals(ChromaticScale.FROM_C_SHARP, ScaleItems.named(ScaleKind.CHROMATIC, "FROM_C_SHARP"))
        assertEquals(SeventhChord.DIMINISHED_FROM_E_FLAT, ScaleItems.named(ScaleKind.SEVENTH, "DIMINISHED_FROM_E_FLAT"))
        assertNull("a name of another kind", ScaleItems.named(ScaleKind.SCALE, "FROM_G"))
        assertNull("a name no build knows", ScaleItems.named(ScaleKind.SEVENTH, "H_MAJOR"))
        assertNull(ScaleItems.named(ScaleKind.SCALE, "g_major"))
    }

    @Test
    fun `each thing's note, whether it is a minor's, and the ranges it can take`() {
        assertEquals(
            listOf(pitch(Letter.G, 0, 4), pitch(Letter.D, 0, 4), pitch(Letter.C, 1, 4), pitch(Letter.F, 0, 4)),
            ChromaticScale.entries.map { it.note },
        )
        assertEquals(
            listOf(pitch(Letter.G, 0, 4), pitch(Letter.A, 0, 4), pitch(Letter.B, -1, 4), pitch(Letter.E, -1, 4)),
            SeventhChord.entries.map { it.note },
        )
        assertEquals(ScaleKey.F_SHARP_MINOR.tonic, KeyScale(ScaleKey.F_SHARP_MINOR).note)
        assertEquals(ScaleKey.F_SHARP_MINOR.tonic, KeyArpeggio(ScaleKey.F_SHARP_MINOR).note)
        assertTrue(KeyScale(ScaleKey.E_MINOR).minor)
        assertTrue(KeyArpeggio(ScaleKey.E_MINOR).minor)
        assertFalse(KeyScale(ScaleKey.E_MAJOR).minor)
        assertTrue((ChromaticScale.entries + SeventhChord.entries).none { it.minor })

        val all = listOf(Span.OCTAVE, Span.TWELFTH, Span.TWO_OCTAVES)
        assertTrue(ScaleItems.ALL.filter { it.kind != ScaleKind.SEVENTH }.all { it.spans == all })
        assertTrue("a seventh goes an octave or two", SeventhChord.entries.all { it.spans == listOf(Span.OCTAVE, Span.TWO_OCTAVES) })
    }

    @Test
    fun `every thing over every range it can take is a scale on the flute`() {
        ScaleItems.ALL.forEach { item ->
            item.spans.forEach { span ->
                ScaleChoice.FORMS.forEach { form ->
                    val notes = ScaleNotes.of(item.scale(span, form)).map { it.midi }
                    assertTrue(
                        "${item.storedName} (${item.kind}) over $span in $form: ${notes.min()}..${notes.max()}",
                        notes.all { it in FluteRange.midiRange },
                    )
                }
            }
        }
    }

    @Test
    fun `what a round of each kind is`() {
        val chromatic = ChromaticScale.FROM_C_SHARP.scale(Span.OCTAVE)
        assertEquals(pitch(Letter.C, 1, 4), chromatic.tonic)
        assertEquals(Shape.CHROMATIC, chromatic.shape)
        assertEquals(pitch(Letter.C, 1, 4), ScaleNotes.of(chromatic).first())

        val dominant = ScaleNotes.of(SeventhChord.DOMINANT_IN_G.scale(Span.TWO_OCTAVES))
        assertEquals("from the dominant, a fourth under G", pitch(Letter.D, 0, 4), dominant.first())
        assertEquals("resolving to G", pitch(Letter.G, 0, 4), dominant.last())
        assertEquals(Shape.DOMINANT_SEVENTH, SeventhChord.DOMINANT_IN_G.scale(Span.OCTAVE).shape)
        assertEquals(Shape.DIMINISHED_SEVENTH, SeventhChord.DIMINISHED_FROM_E_FLAT.scale(Span.OCTAVE).shape)
        assertEquals(pitch(Letter.E, -1, 4), ScaleNotes.of(SeventhChord.DIMINISHED_FROM_E_FLAT.scale(Span.OCTAVE)).first())

        assertEquals("a minor's arpeggio is the natural minor's", Mode.NATURAL_MINOR, KeyArpeggio(ScaleKey.E_MINOR).scale(Span.OCTAVE, Mode.HARMONIC_MINOR).mode)
        assertEquals(Shape.ARPEGGIO, KeyArpeggio(ScaleKey.E_MINOR).scale(Span.OCTAVE).shape)
        assertEquals("a minor's scale takes its form", Mode.HARMONIC_MINOR, KeyScale(ScaleKey.E_MINOR).scale(Span.OCTAVE, Mode.HARMONIC_MINOR).mode)
        assertEquals("a major's ignores it", Mode.MAJOR, KeyScale(ScaleKey.G_MAJOR).scale(Span.OCTAVE, Mode.HARMONIC_MINOR).mode)
        assertEquals(Mode.MAJOR, KeyArpeggio(ScaleKey.G_MAJOR).scale(Span.OCTAVE, Mode.HARMONIC_MINOR).mode)

        assertEquals(pitch(Letter.C, 0, 5), KeyScale(ScaleKey.C_MAJOR).scale(Span.OCTAVE).tonic)
        assertEquals(pitch(Letter.C, 0, 4), KeyScale(ScaleKey.C_MAJOR).scale(Span.TWELFTH).tonic)
        assertEquals(pitch(Letter.C, 0, 4), KeyScale(ScaleKey.C_MAJOR).scale(Span.TWO_OCTAVES).tonic)
        assertEquals("an arpeggio alike", pitch(Letter.C, 0, 5), KeyArpeggio(ScaleKey.C_MAJOR).scale(Span.OCTAVE).tonic)
        assertEquals(pitch(Letter.C, 0, 4), KeyArpeggio(ScaleKey.C_MAJOR).scale(Span.TWO_OCTAVES).tonic)
        assertEquals(Span.TWELFTH, KeyScale(ScaleKey.D_MAJOR).scale(Span.TWELFTH).span)
    }

    /**
     * A mode that is no form of the minor (the major's) does not make a minor key's scale a major scale under a minor's name
     * (2026-12-04, spec `2026-12-04-scales-lighter-pick-design.md`: the major's mode is what a caller that hands no form gets): it
     * falls back to the natural minor, the form a minor's arpeggio is too.
     */
    @Test
    fun `a minor key's scale asked in a mode that is no form of the minor is the natural minor`() {
        val eMinor = KeyScale(ScaleKey.E_MINOR).scale(Span.OCTAVE, Mode.MAJOR)
        assertEquals(Mode.NATURAL_MINOR, eMinor.mode)
        assertEquals(KeyScale(ScaleKey.E_MINOR).scale(Span.OCTAVE, Mode.NATURAL_MINOR), eMinor)
        ScaleChoice.FORMS.forEach { form ->
            assertEquals("a form is kept: $form", form, KeyScale(ScaleKey.F_SHARP_MINOR).scale(Span.TWELFTH, form).mode)
        }
        assertEquals("a major's stays the major's", Mode.MAJOR, KeyScale(ScaleKey.G_MAJOR).scale(Span.OCTAVE, Mode.MAJOR).mode)
    }

    @Test
    fun `a chromatic scale and a seventh are written as the website's files are, in the major's mode`() {
        // The mode they do not read is the one `LibraryScales` writes for them, so `notes.scale mode=` says MAJOR as the files do.
        (ChromaticScale.entries + SeventhChord.entries).forEach { item ->
            assertEquals(item.storedName, Mode.MAJOR, item.scale(Span.OCTAVE, Mode.MELODIC_MINOR).mode)
            assertEquals(item.storedName, item.note, item.scale(Span.OCTAVE).tonic)
        }
    }
}
