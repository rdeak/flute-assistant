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

    private fun choiceOf(vararg items: ScaleItem, forms: Set<Mode> = setOf(Mode.NATURAL_MINOR), ranges: Map<ScaleItem, Span> = emptyMap()) =
        ScaleChoice(items.toSet(), forms, ranges)

    /** Every thing, every form, every thing at [span] where it can take it: the widest choice there is. */
    private fun everything(span: Span = Span.OCTAVE) = ScaleChoice(
        items = ScaleItems.ALL.toSet(),
        forms = ScaleChoice.FORMS.toSet(),
        ranges = ScaleItems.ALL.filter { span in it.spans && span != it.spans.first() }.associateWith { span },
    )

    private val gScale = KeyScale(ScaleKey.G_MAJOR)
    private val gArpeggio = KeyArpeggio(ScaleKey.G_MAJOR)
    private val eMinor = KeyScale(ScaleKey.E_MINOR)
    private val eMinorArpeggio = KeyArpeggio(ScaleKey.E_MINOR)

    /** The stored sets of a choice, as the store hands them to [ScaleChoice.decode]. */
    private fun stored(choice: ScaleChoice): Map<ScaleKind, Set<String>?> = ScaleKind.entries.associateWith { choice.encode(it) }

    @Test
    fun `a fresh install plays G major, one octave, as a scale`() {
        val g4 = pitch(Letter.G, 0, 4)

        assertEquals(listOf(ScaleTurn(gScale, Scale(g4, Mode.MAJOR, Span.OCTAVE, Shape.SCALE))), ScaleChoice.DEFAULT.turns())
        assertEquals(setOf(gScale), ScaleChoice.DEFAULT.items)
        assertEquals(setOf(Mode.NATURAL_MINOR), ScaleChoice.DEFAULT.forms)
        assertEquals("no range stored", emptyMap<ScaleItem, Span>(), ScaleChoice.DEFAULT.ranges)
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
    fun `C major over one octave starts on C5, over a twelfth or two octaves on C4, scale and arpeggio alike`() {
        assertEquals(pitch(Letter.C, 0, 5), ScaleKey.C_MAJOR.tonicFor(Span.OCTAVE))
        assertEquals(pitch(Letter.C, 0, 4), ScaleKey.C_MAJOR.tonicFor(Span.TWELFTH))
        assertEquals(pitch(Letter.C, 0, 4), ScaleKey.C_MAJOR.tonicFor(Span.TWO_OCTAVES))

        for (item in listOf(KeyScale(ScaleKey.C_MAJOR), KeyArpeggio(ScaleKey.C_MAJOR))) {
            val oneOctave = choiceOf(item)
            assertEquals(pitch(Letter.C, 0, 5), oneOctave.turns().single().scale.tonic)
            assertEquals(pitch(Letter.C, 0, 4), oneOctave.further(item).turns().single().scale.tonic)
            assertEquals(pitch(Letter.C, 0, 4), oneOctave.further(item).further(item).turns().single().scale.tonic)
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
    fun `a minor scale has a turn for each chosen form, everything else one`() {
        val choice = choiceOf(
            eMinor, eMinorArpeggio, gScale, gArpeggio, ChromaticScale.FROM_G, SeventhChord.DOMINANT_IN_G, SeventhChord.DIMINISHED_FROM_E_FLAT,
            forms = ScaleChoice.FORMS.toSet(),
        )

        assertEquals(listOf(Mode.NATURAL_MINOR, Mode.HARMONIC_MINOR, Mode.MELODIC_MINOR), choice.turnsOf(eMinor).map { it.scale.mode })
        assertTrue(choice.turnsOf(eMinor).all { it.item == eMinor && it.scale.shape == Shape.SCALE })
        assertEquals("a minor's arpeggio is one, the natural minor's", listOf(Mode.NATURAL_MINOR), choice.turnsOf(eMinorArpeggio).map { it.scale.mode })
        assertEquals("a major key ignores the forms", listOf(Mode.MAJOR), choice.turnsOf(gScale).map { it.scale.mode })
        assertEquals(listOf(Mode.MAJOR), choice.turnsOf(gArpeggio).map { it.scale.mode })
        assertEquals(listOf(Shape.CHROMATIC), choice.turnsOf(ChromaticScale.FROM_G).map { it.scale.shape })
        assertEquals(listOf(Shape.DOMINANT_SEVENTH), choice.turnsOf(SeventhChord.DOMINANT_IN_G).map { it.scale.shape })
        assertEquals(listOf(Shape.DIMINISHED_SEVENTH), choice.turnsOf(SeventhChord.DIMINISHED_FROM_E_FLAT).map { it.scale.shape })
        assertEquals(9, choice.turns().size)
    }

    @Test
    fun `a minor key's arpeggio is natural even when natural is not among the chosen forms`() {
        val choice = choiceOf(eMinorArpeggio, forms = setOf(Mode.MELODIC_MINOR))
        assertEquals(listOf(Mode.NATURAL_MINOR), choice.turns().map { it.scale.mode })

        val scalesOnly = choiceOf(eMinor, forms = setOf(Mode.MELODIC_MINOR))
        assertEquals(listOf(Mode.MELODIC_MINOR), scalesOnly.turns().map { it.scale.mode })
    }

    @Test
    fun `turns go in Pick's order whatever order the sets were built in`() {
        val dMinor = KeyScale(ScaleKey.D_MINOR)
        val aMinor = KeyScale(ScaleKey.A_MINOR)
        val forward = ScaleChoice(
            linkedSetOf(SeventhChord.DOMINANT_IN_A, aMinor, ChromaticScale.FROM_F, gArpeggio, gScale, dMinor, ChromaticScale.FROM_D),
            linkedSetOf(Mode.MELODIC_MINOR, Mode.HARMONIC_MINOR),
        )
        val backward = ScaleChoice(
            linkedSetOf(ChromaticScale.FROM_D, dMinor, gScale, gArpeggio, ChromaticScale.FROM_F, aMinor, SeventhChord.DOMINANT_IN_A),
            linkedSetOf(Mode.HARMONIC_MINOR, Mode.MELODIC_MINOR),
        )

        assertEquals(forward.turns(), backward.turns())
        assertEquals(
            "the scales (keys in ScaleKey's order, a minor's forms in the forms' order), the arpeggios, the chromatic scales, the sevenths",
            listOf(
                gScale to Mode.MAJOR, aMinor to Mode.HARMONIC_MINOR, aMinor to Mode.MELODIC_MINOR,
                dMinor to Mode.HARMONIC_MINOR, dMinor to Mode.MELODIC_MINOR, gArpeggio to Mode.MAJOR,
                ChromaticScale.FROM_D to Mode.MAJOR, ChromaticScale.FROM_F to Mode.MAJOR, SeventhChord.DOMINANT_IN_A to Mode.MAJOR,
            ),
            forward.turns().map { it.item to it.scale.mode },
        )
        assertEquals(listOf(gScale, aMinor, dMinor, gArpeggio, ChromaticScale.FROM_D, ChromaticScale.FROM_F, SeventhChord.DOMINANT_IN_A), forward.inOrder)
        assertEquals(forward.inOrder.flatMap { forward.turnsOf(it) }, forward.turns())
    }

    @Test
    fun `the chosen ones of a kind are in their page's order`() {
        val choice = choiceOf(SeventhChord.DIMINISHED_FROM_E_FLAT, KeyScale(ScaleKey.F_MINOR), gArpeggio, SeventhChord.DOMINANT_IN_G, gScale)

        assertEquals(listOf(gScale, KeyScale(ScaleKey.F_MINOR)), choice.of(ScaleKind.SCALE))
        assertEquals(listOf(gArpeggio), choice.of(ScaleKind.ARPEGGIO))
        assertEquals(emptyList<ScaleItem>(), choice.of(ScaleKind.CHROMATIC))
        assertEquals(listOf(SeventhChord.DOMINANT_IN_G, SeventhChord.DIMINISHED_FROM_E_FLAT), choice.of(ScaleKind.SEVENTH))
    }

    @Test
    fun `the last thing stays on, whatever its kind`() {
        val only = choiceOf(ChromaticScale.FROM_G)
        assertEquals(only, only.toggled(ChromaticScale.FROM_G))
        assertEquals(ScaleChoice.DEFAULT, ScaleChoice.DEFAULT.toggled(gScale))

        val two = only.toggled(SeventhChord.DIMINISHED_FROM_E_FLAT)
        assertEquals(setOf(ChromaticScale.FROM_G, SeventhChord.DIMINISHED_FROM_E_FLAT), two.items)
        assertEquals("with a second thing chosen it goes", setOf(SeventhChord.DIMINISHED_FROM_E_FLAT), two.toggled(ChromaticScale.FROM_G).items)
        assertEquals("and back on", two, two.toggled(ChromaticScale.FROM_G).toggled(ChromaticScale.FROM_G))
        assertEquals("a page may be empty", emptyList<ScaleItem>(), only.of(ScaleKind.SCALE))
        assertEquals(ScaleChoice.DEFAULT.items, ScaleChoice.DEFAULT.toggled(gArpeggio).toggled(gArpeggio).items)
        assertEquals("the scale goes, the arpeggio of its key stays", setOf(gArpeggio), ScaleChoice.DEFAULT.toggled(gArpeggio).toggled(gScale).items)
    }

    @Test
    fun `the last form stays on, and a mode that is no minor form is never switched on`() {
        assertEquals(ScaleChoice.DEFAULT, ScaleChoice.DEFAULT.toggledForm(Mode.NATURAL_MINOR))
        assertEquals(ScaleChoice.DEFAULT, ScaleChoice.DEFAULT.toggledForm(Mode.MAJOR))

        val two = ScaleChoice.DEFAULT.toggledForm(Mode.HARMONIC_MINOR)
        assertEquals(setOf(Mode.NATURAL_MINOR, Mode.HARMONIC_MINOR), two.forms)
        assertEquals(setOf(Mode.HARMONIC_MINOR), two.toggledForm(Mode.NATURAL_MINOR).forms)
        assertEquals(ScaleChoice.DEFAULT, two.toggledForm(Mode.HARMONIC_MINOR))
    }

    @Test
    fun `a thing goes one octave until she changes it`() {
        val choice = everything()
        ScaleItems.ALL.forEach { assertEquals(it.storedName, Span.OCTAVE, ScaleChoice.DEFAULT.rangeOf(it)) }
        assertTrue(choice.turns().all { it.scale.span == Span.OCTAVE })

        val further = choice.further(gScale)
        assertEquals(Span.TWELFTH, further.rangeOf(gScale))
        assertEquals("another key's scale keeps its own", Span.OCTAVE, further.rangeOf(KeyScale(ScaleKey.D_MAJOR)))
        assertEquals("the same key's arpeggio keeps its own", Span.OCTAVE, further.rangeOf(gArpeggio))
        assertEquals(listOf(Span.TWELFTH), further.turnsOf(gScale).map { it.scale.span })
        assertEquals("a minor scale has one range for all its forms", setOf(Span.TWELFTH), choice.further(eMinor).turnsOf(eMinor).map { it.scale.span }.toSet())
        assertEquals(3, choice.further(eMinor).turnsOf(eMinor).size)
    }

    @Test
    fun `further steps through its ranges and round again`() {
        var choice = ScaleChoice.DEFAULT
        val scales = (1..4).map { choice = choice.further(gScale); choice.rangeOf(gScale) }
        assertEquals(listOf(Span.TWELFTH, Span.TWO_OCTAVES, Span.OCTAVE, Span.TWELFTH), scales)

        choice = choiceOf(SeventhChord.DOMINANT_IN_G)
        val sevenths = (1..3).map { choice = choice.further(SeventhChord.DOMINANT_IN_G); choice.rangeOf(SeventhChord.DOMINANT_IN_G) }
        assertEquals("a seventh goes an octave or two", listOf(Span.TWO_OCTAVES, Span.OCTAVE, Span.TWO_OCTAVES), sevenths)

        val chromatic = choiceOf(ChromaticScale.FROM_F).further(ChromaticScale.FROM_F)
        assertEquals("a chromatic scale takes a twelfth as a scale does", Span.TWELFTH, chromatic.rangeOf(ChromaticScale.FROM_F))
    }

    @Test
    fun `round again to the first leaves no entry, so what means the same is equal`() {
        val round = ScaleChoice.DEFAULT.further(gScale).further(gScale).further(gScale)
        assertEquals(ScaleChoice.DEFAULT, round)
        assertEquals(choiceOf(SeventhChord.DOMINANT_IN_A), choiceOf(SeventhChord.DOMINANT_IN_A).further(SeventhChord.DOMINANT_IN_A).further(SeventhChord.DOMINANT_IN_A))
    }

    /**
     * The name button's round (2026-12-04, spec `2026-12-04-scales-lighter-pick-design.md`, "How far"): the same thing in the same form at
     * the range the choice now holds, never drawn, so a minor's harmonic round goes on as the harmonic.
     */
    @Test
    fun `again is the same thing in the same form at the range the choice now holds`() {
        val choice = choiceOf(eMinor, gArpeggio, forms = ScaleChoice.FORMS.toSet())
        val harmonic = choice.turnsOf(eMinor).single { it.scale.mode == Mode.HARMONIC_MINOR }
        val further = choice.further(eMinor)
        assertEquals(ScaleTurn(eMinor, eMinor.scale(Span.TWELFTH, Mode.HARMONIC_MINOR)), further.again(harmonic))

        val arpeggio = choice.turnsOf(gArpeggio).single()
        assertEquals(ScaleTurn(gArpeggio, gArpeggio.scale(Span.TWELFTH)), choice.further(gArpeggio).again(arpeggio))
        assertEquals("a minor's arpeggio is one turn", ScaleTurn(eMinorArpeggio, eMinorArpeggio.scale(Span.TWO_OCTAVES)),
            choiceOf(eMinorArpeggio, ranges = mapOf(eMinorArpeggio to Span.TWO_OCTAVES)).again(ScaleTurn(eMinorArpeggio, eMinorArpeggio.scale(Span.OCTAVE))))
        val seventh = SeventhChord.DIMINISHED_FROM_E_FLAT
        assertEquals(ScaleTurn(seventh, seventh.scale(Span.TWO_OCTAVES)), choiceOf(seventh).further(seventh).again(ScaleTurn(seventh, seventh.scale(Span.OCTAVE))))
    }

    /** A turn in a form the choice no longer holds (the form switched off meanwhile) gives the thing's first turn, never a throw. */
    @Test
    fun `again of a form no longer chosen is the thing's first turn`() {
        val harmonic = ScaleTurn(eMinor, eMinor.scale(Span.OCTAVE, Mode.HARMONIC_MINOR))
        val natural = choiceOf(eMinor, forms = setOf(Mode.NATURAL_MINOR, Mode.MELODIC_MINOR))
        assertEquals(natural.turnsOf(eMinor).first(), natural.again(harmonic))
        assertEquals(Mode.NATURAL_MINOR, natural.again(harmonic).scale.mode)
    }

    @Test
    fun `a thing switched off keeps its range for when it comes back`() {
        val far = ScaleChoice.DEFAULT.toggled(gArpeggio).further(gArpeggio).further(gArpeggio)
        val back = far.toggled(gArpeggio).toggled(gArpeggio)
        assertEquals(Span.TWO_OCTAVES, back.rangeOf(gArpeggio))
        assertEquals(listOf(Span.OCTAVE, Span.TWO_OCTAVES), back.turns().map { it.scale.span })
    }

    @Test
    fun `a range a thing cannot take reads as its first`() {
        val choice = choiceOf(SeventhChord.DOMINANT_IN_G, ranges = mapOf(SeventhChord.DOMINANT_IN_G to Span.TWELFTH))

        assertEquals(Span.OCTAVE, choice.rangeOf(SeventhChord.DOMINANT_IN_G))
        assertEquals(Span.OCTAVE, choice.turns().single().scale.span)
        assertEquals("further from there is the next after the first", Span.TWO_OCTAVES, choice.further(SeventhChord.DOMINANT_IN_G).rangeOf(SeventhChord.DOMINANT_IN_G))
        assertEquals("and it is never written", emptySet<String>(), choice.encodeRanges())
    }

    @Test
    fun `the next turn is never the one just played when there is a choice`() {
        val choice = choiceOf(gScale, KeyScale(ScaleKey.D_MAJOR), gArpeggio, eMinor, ChromaticScale.FROM_D, forms = ScaleChoice.FORMS.toSet())
        val turns = choice.turns()
        assertTrue(turns.size > 1)

        turns.forEach { previous ->
            (0..99).forEach { seed ->
                assertNotEquals("seed $seed after ${previous.item}", previous, choice.next(previous, Random(seed)))
            }
        }
    }

    @Test
    fun `with two turns the other one always comes`() {
        val choice = ScaleChoice.DEFAULT.toggled(gArpeggio)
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
        val choice = choiceOf(gScale, KeyScale(ScaleKey.D_MAJOR), eMinor, SeventhChord.DOMINANT_IN_B_FLAT)
        val drawn = (0..99).map { choice.next(null, Random(it)) }.toSet()
        assertEquals(choice.turns().toSet(), drawn)

        val fMinor = KeyScale(ScaleKey.F_MINOR)
        val stale = ScaleTurn(fMinor, fMinor.scale(Span.OCTAVE))
        val fromStale = (0..99).map { choice.next(stale, Random(it)) }.toSet()
        assertEquals(choice.turns().toSet(), fromStale)
    }

    @Test
    fun `the same seed draws the same turn`() {
        val choice = everything()

        assertEquals(choice.next(null, Random(7)), choice.next(null, Random(7)))
        assertEquals(
            (0..9).map { choice.next(null, Random(it)) },
            (0..9).map { choice.next(null, Random(it)) },
        )
    }

    @Test
    fun `nothing stored is the fresh install`() {
        val none = ScaleKind.entries.associateWith { null }
        assertEquals(ScaleChoice.DEFAULT, ScaleChoice.decode(none, null, null))
        assertEquals("a map without the kinds is the same", ScaleChoice.DEFAULT, ScaleChoice.decode(emptyMap(), null, null))
    }

    @Test
    fun `a page never stored is its default, a page stored is read as it is`() {
        val arpeggioOnly = ScaleChoice.decode(mapOf(ScaleKind.ARPEGGIO to setOf("D_MAJOR")), null, null)
        assertEquals("the scales were never stored: G major's scale, and the arpeggio", setOf(gScale, KeyArpeggio(ScaleKey.D_MAJOR)), arpeggioOnly.items)

        val noScale = ScaleChoice.decode(mapOf(ScaleKind.SCALE to emptySet(), ScaleKind.CHROMATIC to setOf("FROM_C_SHARP")), null, null)
        assertEquals("the scales stored empty stay empty", setOf(ChromaticScale.FROM_C_SHARP), noScale.items)

        val allEmpty = ScaleChoice.decode(ScaleKind.entries.associateWith { emptySet<String>() }, null, null)
        assertEquals("all four stored empty: the fresh install's", ScaleChoice.DEFAULT.items, allEmpty.items)
    }

    @Test
    fun `unknown names are dropped, and a page left with none of them is empty`() {
        val decoded = ScaleChoice.decode(
            mapOf(
                ScaleKind.SCALE to setOf("G_MAJOR", "H_MAJOR", "FROM_G"),
                ScaleKind.ARPEGGIO to setOf("nonsense"),
                ScaleKind.CHROMATIC to setOf("FROM_G", "G_MAJOR"),
                ScaleKind.SEVENTH to setOf("DOMINANT_IN_C", "DIMINISHED_FROM_E_FLAT"),
            ),
            setOf("MAJOR", "HARMONIC_MINOR", "LYDIAN"),
            null,
        )
        assertEquals(setOf(gScale, ChromaticScale.FROM_G, SeventhChord.DIMINISHED_FROM_E_FLAT), decoded.items)
        assertEquals("a form that is no minor form is dropped", setOf(Mode.HARMONIC_MINOR), decoded.forms)
        assertEquals("forms with nothing readable are the default's", ScaleChoice.DEFAULT.forms, ScaleChoice.decode(emptyMap(), setOf("MAJOR"), null).forms)
        assertEquals(ScaleChoice.DEFAULT.forms, ScaleChoice.decode(emptyMap(), emptySet(), null).forms)
        val unknownOnly = ScaleChoice.decode(mapOf(ScaleKind.SCALE to setOf("H_MAJOR")), null, null)
        assertEquals("the only page stored named nothing this build knows: the fresh install's", ScaleChoice.DEFAULT.items, unknownOnly.items)
    }

    @Test
    fun `a range entry is dropped when it does not parse, names no thing or names a range the thing cannot take`() {
        val decoded = ScaleChoice.decode(
            emptyMap(),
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
        assertEquals("a range at the thing's first means nothing stored", emptyMap<ScaleItem, Span>(), ScaleChoice.decode(emptyMap(), null, setOf("SCALE/G_MAJOR:OCTAVE")).ranges)
    }

    @Test
    fun `encode writes each kind's stored names, the forms and every range not the first`() {
        val choice = choiceOf(
            KeyScale(ScaleKey.B_FLAT_MAJOR), KeyScale(ScaleKey.F_SHARP_MINOR), KeyArpeggio(ScaleKey.C_MAJOR), SeventhChord.DOMINANT_IN_G,
            forms = setOf(Mode.HARMONIC_MINOR, Mode.MELODIC_MINOR),
        ).further(SeventhChord.DOMINANT_IN_G).further(KeyScale(ScaleKey.B_FLAT_MAJOR)).further(ChromaticScale.FROM_D).further(ChromaticScale.FROM_D)

        assertEquals(setOf("B_FLAT_MAJOR", "F_SHARP_MINOR"), choice.encode(ScaleKind.SCALE))
        assertEquals(setOf("C_MAJOR"), choice.encode(ScaleKind.ARPEGGIO))
        assertEquals(emptySet<String>(), choice.encode(ScaleKind.CHROMATIC))
        assertEquals(setOf("DOMINANT_IN_G"), choice.encode(ScaleKind.SEVENTH))
        assertEquals(setOf("HARMONIC_MINOR", "MELODIC_MINOR"), choice.encodeForms())
        assertEquals(
            "a thing not chosen keeps its range too",
            setOf("SEVENTH/DOMINANT_IN_G:TWO_OCTAVES", "SCALE/B_FLAT_MAJOR:TWELFTH", "CHROMATIC/FROM_D:TWO_OCTAVES"),
            choice.encodeRanges(),
        )
        assertEquals(emptySet<String>(), ScaleChoice.DEFAULT.encodeRanges())
    }

    @Test
    fun `encode then decode gives the choice back, ranges too`() {
        val choice = choiceOf(
            KeyScale(ScaleKey.B_FLAT_MAJOR), KeyScale(ScaleKey.F_SHARP_MINOR), KeyArpeggio(ScaleKey.C_MAJOR), ChromaticScale.FROM_C_SHARP,
            SeventhChord.DOMINANT_IN_G, SeventhChord.DIMINISHED_FROM_E_FLAT,
            forms = setOf(Mode.HARMONIC_MINOR, Mode.MELODIC_MINOR),
        ).further(SeventhChord.DOMINANT_IN_G).further(KeyArpeggio(ScaleKey.C_MAJOR)).further(KeyArpeggio(ScaleKey.C_MAJOR))
            .further(KeyScale(ScaleKey.A_MINOR))

        assertEquals(choice, ScaleChoice.decode(stored(choice), choice.encodeForms(), choice.encodeRanges()))
        assertEquals(ScaleChoice.DEFAULT, ScaleChoice.decode(stored(ScaleChoice.DEFAULT), ScaleChoice.DEFAULT.encodeForms(), ScaleChoice.DEFAULT.encodeRanges()))
        val noScale = choiceOf(ChromaticScale.FROM_F)
        assertEquals("a page saved empty reads back empty", noScale, ScaleChoice.decode(stored(noScale), noScale.encodeForms(), noScale.encodeRanges()))
    }

    @Test
    fun `the turns of a choice read back from storage come in the same order`() {
        val choice = everything(Span.TWO_OCTAVES)
        // SharedPreferences hands sets back in no order: a reversed copy stands for it.
        val decoded = ScaleChoice.decode(
            ScaleKind.entries.associateWith { choice.encode(it).reversed().toSet() },
            choice.encodeForms().reversed().toSet(),
            choice.encodeRanges().reversed().toSet(),
        )

        assertEquals(choice.turns(), decoded.turns())
    }

    @Test
    fun `every turn of every key at every span starts on its tonic and comes back to it`() {
        Span.entries.forEach { span ->
            val turns = everything(span).turns().filter { it.item is KeyScale || it.item is KeyArpeggio }
            assertEquals("a scale a form and an arpeggio a key", 9 + 8 * 3 + 17, turns.size)
            turns.forEach { turn ->
                val key = (turn.item as? KeyScale)?.key ?: (turn.item as KeyArpeggio).key
                val midis = ScaleNotes.of(turn.scale).map { it.midi }
                assertEquals("it starts on its tonic", key.tonicFor(span), turn.scale.tonic)
                assertEquals("it comes back to it", turn.scale.tonic.midi, midis.last())
                assertEquals(span, turn.scale.span)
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
    fun `the forms the picker offers, in its order`() {
        assertEquals(listOf(Mode.NATURAL_MINOR, Mode.HARMONIC_MINOR, Mode.MELODIC_MINOR), ScaleChoice.FORMS)
    }
}
