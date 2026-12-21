// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.data.musicxml

import hr.bertlab.fluteassistant.domain.flute.Opened
import hr.bertlab.fluteassistant.domain.flute.OpenedFile
import hr.bertlab.fluteassistant.domain.scales.Shape
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.bar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Test
import java.io.File

/**
 * The website's tune library (`site/public/musicxml`, its entries in `site/src/data/tunes.ts`) against the app's own check
 * (stage 2, spec "The library"): every tune the site may publish, an entry with a source line, opens in the app as a
 * tune. Tunes with no source are not published (the site's build refuses them), so they may be ones the app cannot write
 * yet. The site's workflow runs this before it builds (`.github/workflows/site.yml`, job `tunes`). The test runs in `app/`.
 */
class LibraryTunesTest {
    private val folder = File("../site/public/musicxml")
    private val list = File("../site/src/data/tunes.ts")
    private val fixtures = File("src/test/resources/musicxml/files")

    private fun tuneFiles(dir: File) = dir.listFiles()!!.map { it.name }.filter { !it.startsWith(".") && it.endsWith(".musicxml") }

    // The scales and arpeggios (spec `2026-12-02-library-scales-design.md`): written by `LibraryScales`, never by hand.
    private val scales = File("../site/public/scales")
    private val scaleList = File("../site/src/data/scales.json")

    /** Writes the published scales again; run by hand: `WRITE_SCALES=1 ./gradlew :app:testDebugUnitTest --tests '*LibraryTunesTest.write the scales'`. */
    @Test
    fun `write the scales`() {
        Assume.assumeTrue(System.getenv("WRITE_SCALES") == "1")
        LibraryScales.writeAll(scales, scaleList)
    }

    /** Every published file is named in the site's list, each once (a minor's arpeggio beside its major's: the review). */
    @Test
    fun `the list names every published file once`() {
        val named = Regex("\"(Grade [^\"]+\\.musicxml)\"").findAll(LibraryScales.manifest()).map { it.groupValues[1] }.toList()
        assertEquals(named.distinct(), named)
        assertEquals(tuneFiles(scales).toSet(), named.toSet())
    }

    @Test
    fun `the published scales are what the tool writes`() {
        val expected = LibraryScales.ITEMS.flatMap { item -> listOf(false, true).map { slurred -> item to slurred } }
        assertEquals(expected.map { (item, slurred) -> LibraryScales.fileName(item, slurred) }.toSet(), tuneFiles(scales).toSet())
        for ((item, slurred) in expected) {
            val name = LibraryScales.fileName(item, slurred)
            assertEquals(name, MusicXmlWriter.write(LibraryScales.score(item, slurred)), File(scales, name).readText())
        }
        assertEquals(LibraryScales.manifest(), scaleList.readText())
    }

    @Test
    fun `every published scale opens as written, at its speed, with full bars`() {
        for (item in LibraryScales.ITEMS) for (slurred in listOf(false, true)) {
            val name = LibraryScales.fileName(item, slurred)
            val opened = OpenedFile.check(File(scales, name).inputStream().use { MusicXmlFile.read(it) })
            assertTrue("$name: $opened", opened is Opened.Tune)
            val score = (opened as Opened.Tune).score
            assertEquals(name, LibraryScales.score(item, slurred).line.items, score.line.items)
            assertEquals(name, guideSpeed(item.grade, item.scale.shape), score.tempo)
            // The last note, the tonic, starts on a beat and lasts one (the review of 2026-12-03: a seventh's resolution and
            // a twelfth's arpeggio ended off the beat): a crotchet in 4/4, a dotted crotchet in 6/8.
            val beat = if (score.time == TimeSignature.SIX_EIGHT) Duration.EIGHTH * 3 else Duration.QUARTER
            val sounds = score.line.items.filterIsInstance<Sounding>()
            val lastStart = score.line.items.takeWhile { it !== sounds.last() }.map { it.duration }.fold(Duration.ZERO, Duration::plus)
            assertEquals(name, Duration.ZERO, lastStart % beat)
            assertEquals(name, beat, sounds.last().duration)
            assertTrue(name, score.measures.all { it.duration == score.time.bar })
        }
    }

    /**
     * The syllabus's guide speeds (2026 woodwind specification, p.15), written out here and not taken from the tool: a
     * scale's crotchets and a chromatic scale's, an arpeggio's quavers, the sevenths' crotchets (Grades 4 and 5).
     */
    private fun guideSpeed(grade: Int, shape: Shape): Int = when (shape) {
        Shape.SCALE, Shape.CHROMATIC -> listOf(50, 56, 63, 72, 84)[grade - 1]
        Shape.ARPEGGIO -> listOf(72, 84, 96, 108, 126)[grade - 1]
        Shape.DOMINANT_SEVENTH, Shape.DIMINISHED_SEVENTH -> mapOf(4 to 54, 5 to 63).getValue(grade)
    }

    /**
     * What is published is the syllabus's flute list for Grades 1 to 5 (spec `2026-12-02-library-scales-grades-3-5-design.md`),
     * written out here: grade, shape, tonic, mode (each minor in its three forms, its arpeggio once), span.
     */
    @Test
    fun `the published scales are the syllabus's`() {
        fun majors(grade: Int, span: String, vararg tonics: String) = tonics.flatMap { listOf("$grade SCALE $it MAJOR $span", "$grade ARPEGGIO $it MAJOR $span") }
        fun minors(grade: Int, span: String, vararg tonics: String) = tonics.flatMap { t ->
            listOf("NATURAL_MINOR", "HARMONIC_MINOR", "MELODIC_MINOR").map { "$grade SCALE $t $it $span" } + "$grade ARPEGGIO $t NATURAL_MINOR $span"
        }
        val expected = majors(1, "OCTAVE", "F4", "G4") + minors(1, "OCTAVE", "E4") +
            majors(2, "OCTAVE", "C5") + minors(2, "OCTAVE", "A4") + majors(2, "TWELFTH", "F4", "G4") + minors(2, "TWELFTH", "E4") +
            majors(3, "TWELFTH", "G4", "Bb4") + minors(3, "TWELFTH", "E4", "G4") + majors(3, "TWO_OCTAVES", "D4", "F4") +
            minors(3, "TWO_OCTAVES", "D4") + "3 CHROMATIC G4 MAJOR OCTAVE" +
            majors(4, "TWELFTH", "A4", "Bb4") + minors(4, "TWELFTH", "A4", "B4") + majors(4, "TWO_OCTAVES", "C4", "Eb4", "G4") +
            minors(4, "TWO_OCTAVES", "C4", "G4") + "4 CHROMATIC D4 MAJOR TWO_OCTAVES" + "4 DOMINANT_SEVENTH G4 MAJOR TWO_OCTAVES" +
            majors(5, "TWO_OCTAVES", "C4", "D4", "E4", "Ab4", "A4") + minors(5, "TWO_OCTAVES", "C4", "E4", "F4", "F#4", "A4") +
            listOf(
                "5 CHROMATIC C#4 MAJOR TWO_OCTAVES", "5 CHROMATIC F4 MAJOR TWO_OCTAVES", "5 DOMINANT_SEVENTH A4 MAJOR TWO_OCTAVES",
                "5 DOMINANT_SEVENTH Bb4 MAJOR TWO_OCTAVES", "5 DIMINISHED_SEVENTH Eb4 MAJOR TWO_OCTAVES",
            )
        fun named(pitch: Pitch) = pitch.letter.name + mapOf(1 to "#", -1 to "b", 0 to "")[pitch.alter] + pitch.octave
        val published = LibraryScales.ITEMS.map { "${it.grade} ${it.scale.shape} ${named(it.scale.tonic)} ${it.scale.mode} ${it.scale.span}" }
        assertEquals(expected.sorted(), published.sorted())
    }

    /** Said from the file, not from the tool: a slurred file joins every note to the one before, a tongued one none. */
    @Test
    fun `a slurred scale is slurred from its second note and a tongued one not at all`() {
        for (item in LibraryScales.ITEMS) for (slurred in listOf(false, true)) {
            val name = LibraryScales.fileName(item, slurred)
            val opened = OpenedFile.check(File(scales, name).inputStream().use { MusicXmlFile.read(it) }) as Opened.Tune
            val joins = opened.score.line.items.filterIsInstance<Sounding>().map { it.slurred }
            assertEquals(name, listOf(false) + List(joins.size - 1) { slurred }, joins)
        }
    }

    @Test
    fun `the library has tunes`() {
        assertTrue("no folder ${folder.path}", folder.isDirectory)
        assertTrue("no tune in ${folder.path}", tuneFiles(folder).isNotEmpty())
    }

    @Test
    fun `every tune in the folder has its entry read`() {
        val read = LibraryGate.entries(list.readText()).map { LibraryGate.same(it.file) }.toSet()
        assertEquals(tuneFiles(folder).map(LibraryGate::same).toSet(), read)
    }

    @Test
    fun `every tune the site may publish opens`() {
        assertEquals("sourced tunes the app refuses", emptyList<String>(), LibraryGate.refused(folder, LibraryGate.entries(list.readText())))
    }

    @Test
    fun `a sourced tune the app refuses is caught and an unsourced one is let be`() {
        val entries = LibraryGate.entries(
            """
            export const entries: TuneEntry[] = [
              { file: "musescore-style.musicxml", source: 'Set by us. Public domain.' },
              { file: "six-four.musicxml", source: "Set by us." },
              { file: "triplet.musicxml", source: '' },
            ];
            """,
        )
        assertEquals(listOf("six-four.musicxml (NOT_WRITTEN_YET)"), LibraryGate.refused(fixtures, entries))
    }

    @Suppress("KotlinMisorderedAssertEqualsArguments")
    @Test
    fun `the entries are read as the site writes them`() {
        val text = """
            import type { Lang } from '../i18n';
            export interface TuneEntry { file: string; source: string; title?: Partial<Record<Lang, string>>; level?: Level }
            export const entries: TuneEntry[] = [
              // Don't publish a tune you cannot vouch for: { file: 'not-an-entry.musicxml', source: 'x' }
              { file: "Andrew's Song.musicxml", source: '' }, /* a block's 'quote' */
              { file: 'Frère Jacques.musicxml', source: 'French round, 18th century. Public domain.' },
              {
                file: "Twinkle, Twinkle.musicxml",
                source: `Melody "Ah! vous dirai-je, maman", 1761. Public domain.`,
                title: { en: 'Twinkle, Twinkle, Little Star', hr: 'Blistaj, blistaj, zvijezdo mala {mala}' },
                level: 1,
              },
              { file: 'It\'s Here.musicxml', source: "A \"quoted\" line" },
            ];
        """
        assertEquals(
            listOf(
                LibraryGate.Entry("Andrew's Song.musicxml", ""),
                LibraryGate.Entry("Frère Jacques.musicxml", "French round, 18th century. Public domain."),
                LibraryGate.Entry("Twinkle, Twinkle.musicxml", "Melody \"Ah! vous dirai-je, maman\", 1761. Public domain."),
                LibraryGate.Entry("It's Here.musicxml", "A \"quoted\" line"),
            ),
            LibraryGate.entries(text),
        )
    }
}
