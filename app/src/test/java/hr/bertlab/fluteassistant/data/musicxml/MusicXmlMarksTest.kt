// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.data.musicxml

import hr.bertlab.fluteassistant.domain.engrave.Engraver
import hr.bertlab.fluteassistant.domain.engrave.EngraverMarksTest
import hr.bertlab.fluteassistant.domain.flute.FileReading
import hr.bertlab.fluteassistant.domain.flute.Opened
import hr.bertlab.fluteassistant.domain.flute.OpenedFile
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.Articulation.ACCENT
import hr.bertlab.fluteassistant.domain.score.Articulation.STACCATO
import hr.bertlab.fluteassistant.domain.score.Articulation.TENUTO
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Hairpin.CRESCENDO
import hr.bertlab.fluteassistant.domain.score.Hairpin.DIMINUENDO
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Loudness
import hr.bertlab.fluteassistant.domain.score.Marks
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.randomKey
import hr.bertlab.fluteassistant.domain.score.randomPickup
import hr.bertlab.fluteassistant.domain.score.s
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.domain.tuner.FluteRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.bootstrap.DOMImplementationRegistry
import org.w3c.dom.ls.DOMImplementationLS
import org.w3c.dom.ls.LSResourceResolver
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.StringReader
import javax.xml.XMLConstants
import javax.xml.transform.stream.StreamSource
import javax.xml.validation.Schema
import javax.xml.validation.SchemaFactory
import kotlin.random.Random

/**
 * Marks and loud and soft in the file, both ways (spec `2026-12-09-flute-marks-and-dynamics-design.md`, "The file"): the
 * writer's notations and directions, and the readers' lenient reading of what other programs write. A mark is never a
 * reason to refuse a file.
 */
class MusicXmlMarksTest {
    private fun marks(vararg articulations: hr.bertlab.fluteassistant.domain.score.Articulation, fermata: Boolean = false, loud: Loudness? = null, hairpin: hr.bertlab.fluteassistant.domain.score.Hairpin? = null) =
        Marks(articulations.toSet(), fermata, loud, hairpin)

    private fun resourceStream(path: String): InputStream = checkNotNull(javaClass.classLoader?.getResourceAsStream(path)) { path }

    private fun fixture(name: String): FileReading = MusicXmlFile.read(resourceStream("musicxml/files/$name.musicxml"))

    private fun tune(name: String): Score = (OpenedFile.check(fixture(name)) as Opened.Tune).score

    private fun stream(text: String): InputStream = ByteArrayInputStream(text.toByteArray(Charsets.UTF_8))

    private val schema: Schema by lazy {
        val factory = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI)
        val ls = DOMImplementationRegistry.newInstance().getDOMImplementation("LS") as DOMImplementationLS
        factory.resourceResolver = LSResourceResolver { _, _, _, systemId, _ ->
            val local = javaClass.classLoader?.getResource("musicxml/schema/" + systemId.substringAfterLast('/'))
            local?.let { url -> ls.createLSInput().apply { this.systemId = url.toString(); byteStream = url.openStream() } }
        }
        factory.newSchema(javaClass.classLoader?.getResource("musicxml/schema/musicxml.xsd"))
    }

    // The writer.

    @Test
    fun `articulations are written in notations before the breath mark`() {
        val text = MusicXmlWriter.write(score(n(67, 4).copy(marks = marks(TENUTO, STACCATO, ACCENT)), Breath, n(69, 4).copy(marks = marks(ACCENT))))
        assertTrue(text, "<notations><articulations><staccato/><accent/><tenuto/><breath-mark/></articulations></notations>" in text)
        assertTrue(text, "<notations><articulations><accent/></articulations></notations>" in text)
    }

    @Test
    fun `a fermata is written upright after the articulations`() {
        val text = MusicXmlWriter.write(score(n(67, 4).copy(marks = marks(STACCATO, fermata = true)), s(4).copy(marks = marks(fermata = true))))
        assertTrue(text, "<notations><articulations><staccato/></articulations><fermata type=\"upright\"/></notations>" in text)
        assertTrue(text, "<note><rest/><duration>4</duration><voice>1</voice><type>quarter</type><notations><fermata type=\"upright\"/></notations></note>" in text)
    }

    @Test
    fun `loudness and a hairpin start are one direction below before their note`() {
        val text = MusicXmlWriter.write(
            score(n(67, 4).copy(marks = marks(loud = Loudness.MF, hairpin = CRESCENDO)), n(69, 4), n(71, 4).copy(marks = marks(loud = Loudness.F)), n(72, 4).copy(marks = marks(hairpin = DIMINUENDO))),
        )
        val lines = text.lines().map { it.trim() }
        val start = """<direction placement="below"><direction-type><dynamics><mf/></dynamics></direction-type><direction-type><wedge type="crescendo"/></direction-type></direction>"""
        val stop = """<direction placement="below"><direction-type><wedge type="stop"/></direction-type></direction>"""
        val at = lines.indexOf(start)
        assertTrue(text, at > 0 && lines[at + 1].startsWith("<note><pitch><step>G</step>"))
        // The crescendo stops before the B, where the f is: the stop first, then the f.
        val b = lines.indexOfFirst { it.startsWith("<note><pitch><step>B</step>") }
        assertEquals(listOf(stop, """<direction placement="below"><direction-type><dynamics><f/></dynamics></direction-type></direction>"""), lines.subList(b - 2, b))
        // The diminuendo runs to the end: its stop is after the last note of the last measure.
        val c = lines.indexOfFirst { it.startsWith("<note><pitch><step>C</step>") }
        assertEquals("""<direction placement="below"><direction-type><wedge type="diminuendo"/></direction-type></direction>""", lines[c - 1])
        assertEquals(listOf(stop, "</measure>"), lines.subList(c + 1, c + 3))
    }

    @Test
    fun `a marked score is valid against the schema`() {
        val random = Random(31)
        for (time in TimeSignature.entries) {
            repeat(20) { schema.newValidator().validate(StreamSource(StringReader(MusicXmlWriter.write(markedScore(random, time))))) }
        }
    }

    @Test
    fun `every marked score reads back as written`() {
        val random = Random(32)
        var taken = 0
        repeat(500) { round ->
            val time = TimeSignature.entries[round % TimeSignature.entries.size]
            val score = markedScore(random, time)
            val text = MusicXmlWriter.write(score)
            assertEquals(text, score, MusicXmlReader.read(text))
            if (score.line.items.any { it is Sounding }) {
                assertEquals(text, Opened.Tune(score), OpenedFile.check(MusicXmlFile.read(stream(text))))
                taken++
            }
        }
        assertTrue(taken > 300)
    }

    // The reader, a fixture each.

    @Test
    fun `staccatissimo strong-accent and detached-legato are read as the app's marks, and every fermata shape is a fermata`() {
        assertEquals(
            listOf(
                n(72, 4).copy(marks = marks(STACCATO)), n(74, 4).copy(marks = marks(ACCENT)), n(76, 4).copy(marks = marks(STACCATO, TENUTO)),
                n(77, 4).copy(marks = marks(STACCATO, ACCENT, TENUTO, fermata = true)),
                n(67, 4).copy(marks = marks(fermata = true)), n(69, 4).copy(marks = marks(fermata = true)), n(71, 4).copy(marks = marks(fermata = true)),
                // A rest keeps its fermata; its staccato and accent are not a rest's.
                s(4).copy(marks = marks(fermata = true)),
            ),
            tune("marks-notations").line.items,
        )
    }

    @Test
    fun `ppp and softer are pp, fff and louder ff, sf and its kind an accent, fp is f, and n pf and other dynamics are dropped`() {
        assertEquals(
            listOf(
                n(72, 4).copy(marks = marks(loud = Loudness.PP)), n(74, 4).copy(marks = marks(loud = Loudness.FF)), n(76, 4).copy(marks = marks(ACCENT)),
                s(4), // sfz on a rest: nothing
                n(72, 4).copy(marks = marks(loud = Loudness.F)), n(74, 4), n(76, 4), n(77, 4),
                n(72, 4).copy(marks = marks(loud = Loudness.PP)), n(74, 4).copy(marks = marks(loud = Loudness.FF)),
                n(76, 4).copy(marks = marks(loud = Loudness.MP)), n(77, 4).copy(marks = marks(loud = Loudness.MF)),
                n(67, 4).copy(marks = marks(ACCENT)), n(69, 4).copy(marks = marks(ACCENT)), n(71, 4).copy(marks = marks(ACCENT)), n(72, 4).copy(marks = marks(ACCENT)),
            ),
            tune("marks-dynamics").line.items,
        )
    }

    private val placement: List<LineItem> by lazy { tune("marks-placement").line.items }

    @Test
    fun `a direction stands at the note that begins at its offset, counting backup and forward`() {
        assertEquals(n(74, 4).copy(marks = marks(loud = Loudness.F)), placement[1]) // offset 4 after a backup to the bar's start
        assertEquals(s(4).copy(marks = marks(loud = Loudness.MP)), placement[7]) // where a forward's silence begins
    }

    @Test
    fun `with no note there it stands at the next note after it, and past the last on the measure's last line note`() {
        assertEquals(n(69, 8).copy(marks = marks(loud = Loudness.P, hairpin = CRESCENDO)), placement[4])
    }

    // The final review of 2026-12-09: a `sound`'s own `offset` is when it plays, not where the direction stands; and
    // dynamics written in a note's notations (Finale's sf and fp) are read as a direction's are.
    @Test
    fun `a direction stands by its own offset, never its sound's, and a note's own dynamics are read`() {
        assertEquals(
            listOf(
                n(72, 4), n(74, 4).copy(marks = marks(loud = Loudness.F)), n(76, 4), n(77, 4),
                n(72, 4).copy(marks = marks(loud = Loudness.P)), n(74, 4).copy(marks = marks(ACCENT)),
                s(4).copy(marks = marks(loud = Loudness.MP)), n(77, 4).copy(marks = marks(STACCATO, loud = Loudness.F)),
            ),
            tune("marks-in-notes").line.items,
        )
    }

    @Test
    fun `a direction on another staff is read past`() {
        assertEquals(listOf(n(72, 4), n(74, 4).copy(marks = marks(loud = Loudness.F)), n(76, 8)), placement.subList(0, 3))
    }

    @Test
    fun `a wedge stop is not kept, and other words keep nothing`() {
        assertEquals(n(71, 16).copy(marks = marks(hairpin = DIMINUENDO)), placement[5])
        assertEquals(n(77, 4), placement[14]) // "crescendo poco a poco" is not one of the five words
    }

    @Test
    fun `words cresc crescendo decresc decrescendo and dim are hairpins in any case`() {
        assertEquals(
            listOf(n(72, 4).copy(marks = marks(hairpin = CRESCENDO)), n(74, 4).copy(marks = marks(hairpin = DIMINUENDO)), n(76, 4).copy(marks = marks(hairpin = DIMINUENDO))),
            placement.subList(11, 14),
        )
    }

    @Test
    fun `a hairpin started inside a long note starts at the next note`() {
        assertEquals(listOf(n(76, 12).copy(marks = marks(hairpin = CRESCENDO)), n(77, 4).copy(marks = marks(hairpin = DIMINUENDO))), placement.subList(9, 11))
        assertEquals(n(67, 8), placement[3]) // "cresc." two sixteenths into the G went on to the A
        assertEquals(15, placement.size)
    }

    @Test
    fun `a direction in the piano's part is read past`() {
        assertTrue(tune("marks-piano-and-flute").line.items.all { it.marks == Marks.NONE })
        // A piano-only file: the right hand's direction is the flute's, the left hand's is read past.
        assertEquals(listOf(n(72, 8), n(74, 8).copy(marks = marks(loud = Loudness.MF)), n(76, 16)), tune("marks-piano-only").line.items)
    }

    @Test
    fun `a repeated bar keeps its marks in every pass, and a hairpin across the seam ends at the next mark`() {
        val first = listOf(n(72, 4).copy(marks = marks(loud = Loudness.P, hairpin = CRESCENDO)), n(74, 4).copy(marks = marks(STACCATO)), n(76, 8))
        val score = tune("marks-repeat")
        assertEquals(first + first + n(77, 16).copy(marks = marks(loud = Loudness.F)), score.line.items)
        // The crescendo of the first pass ends where the second begins with its p: the book's file says so.
        val lines = MusicXmlWriter.write(score).lines().map { it.trim() }
        val secondC = lines.withIndex().filter { it.value.startsWith("<note><pitch><step>C</step>") }[1].index
        assertEquals("""<direction placement="below"><direction-type><wedge type="stop"/></direction-type></direction>""", lines[secondC - 2])
        assertEquals(score, MusicXmlReader.read(MusicXmlWriter.write(score)))
    }

    @Test
    fun `every marks fixture is taken`() {
        for (name in listOf("marks-notations", "marks-dynamics", "marks-placement", "marks-repeat", "marks-piano-and-flute", "marks-piano-only", "marks-in-notes")) {
            assertTrue(name, OpenedFile.check(fixture(name)) is Opened.Tune)
        }
    }

    /**
     * Random files with marks at random, and the same files without them: none is unreadable, and each is taken or
     * refused alike, its tune the same but for its marks.
     */
    @Test(timeout = 60_000)
    fun `marks never refuse a file`() {
        val random = Random(33)
        repeat(3_000) { round ->
            val (plain, marked) = randomFiles(random)
            val reading = MusicXmlFile.read(stream(marked))
            assertTrue("file $round: $marked", reading is FileReading.Read)
            val withMarks = OpenedFile.check(reading)
            val without = OpenedFile.check(MusicXmlFile.read(stream(plain)))
            when (without) {
                is Opened.Tune -> assertEquals(marked, without.score.line.items, (withMarks as Opened.Tune).score.line.items.map(::plain))
                is Opened.Refused -> assertEquals(marked, without.reason, (withMarks as Opened.Refused).reason)
            }
        }
    }

    private fun plain(item: LineItem): LineItem = when (item) {
        is Sounding -> item.copy(marks = Marks.NONE)
        is Silence -> item.copy(marks = Marks.NONE)
        Breath -> Breath
    }

    /** A random score as the keys could write it, with marks at random. */
    private fun markedScore(random: Random, time: TimeSignature): Score {
        val items = List(random.nextInt(25)) {
            when (random.nextInt(8)) {
                0 -> Breath
                1 -> s(1 + random.nextInt(20)).copy(marks = EngraverMarksTest.randomMarks(random, rest = true))
                else -> n(FluteRange.midiRange.random(random), 1 + random.nextInt(20), slurred = random.nextBoolean())
                    .copy(marks = EngraverMarksTest.randomMarks(random, rest = false))
            }
        }
        return Engraver.write(items, time, 40 + random.nextInt(161), randomKey(random), randomPickup(random, time))
    }

    /**
     * One random file twice, without marks and with them (`MusicXmlFileTest`'s random files, and marks: notations on notes
     * and rests, directions of any kind on either staff with any offset).
     */
    private fun randomFiles(random: Random): Pair<String, String> {
        val time = TimeSignature.entries.random(random)
        val values = listOf("16th" to 1, "eighth" to 2, "quarter" to 4, "half" to 8)
        fun pitch() = "<pitch><step>${"CDEFGAB".random(random)}</step><octave>${random.nextInt(4, 6)}</octave></pitch>"
        fun notations(): String {
            val inside = listOf("<articulations><staccato/></articulations>", "<articulations><accent/><tenuto/></articulations>",
                "<articulations><staccatissimo/><strong-accent/><detached-legato/></articulations>", "<fermata>angled</fermata>",
                "<fermata type=\"inverted\"/>", "<dynamics><f/></dynamics>").random(random)
            return "<notations>$inside</notations>"
        }
        fun direction(): String {
            val type = listOf("<dynamics><${listOf("ppp", "pp", "p", "mp", "mf", "f", "ff", "ffff", "sf", "sfz", "fp", "n", "pf", "sfp").random(random)}/></dynamics>",
                "<dynamics><other-dynamics>zz</other-dynamics></dynamics>", "<wedge type=\"crescendo\"/>", "<wedge type=\"diminuendo\"/>",
                "<wedge type=\"stop\"/>", "<words>cresc.</words>", "<words>dim.</words>", "<words>dolce</words>").random(random)
            val offset = if (random.nextInt(3) == 0) "<offset>${random.nextInt(-8, 17)}</offset>" else ""
            val staff = if (random.nextInt(4) == 0) "<staff>${random.nextInt(1, 3)}</staff>" else ""
            return "<direction placement=\"below\"><direction-type>$type</direction-type>$offset$staff</direction>"
        }
        fun element(): Pair<String, String> {
            val (type, duration) = values.random(random)
            val tail = "<voice>1</voice><type>$type</type>"
            val plain = when (random.nextInt(12)) {
                0, 1 -> "<forward><duration>${random.nextInt(1, 9)}</duration><voice>1</voice></forward>"
                2 -> "<note><rest measure=\"yes\"/><duration>${random.nextInt(1, 21)}</duration><voice>1</voice></note>"
                3 -> "<note>${pitch()}<duration>$duration</duration>$tail<time-modification><actual-notes>3</actual-notes><normal-notes>2</normal-notes></time-modification></note>"
                4 -> "<note>${pitch()}<duration>${random.nextInt(1, 9)}</duration>$tail</note>"
                5 -> "<note><rest/><duration>$duration</duration>$tail</note>"
                6 -> "<note><cue/>${pitch()}<duration>$duration</duration>$tail</note>"
                7 -> if (random.nextInt(4) == 0) "<backup><duration>${random.nextInt(1, 5)}</duration></backup>" else ""
                else -> "<note>${pitch()}<duration>$duration</duration>$tail</note>"
            }
            val marked = when {
                random.nextInt(3) == 0 -> direction() + plain
                plain.startsWith("<note>") && random.nextBoolean() -> plain.replace("</note>", "${notations()}</note>")
                else -> plain
            }
            return plain to marked
        }
        val bars = (0 until random.nextInt(1, 6)).map { m ->
            val implicit = if (m == 0 && random.nextBoolean()) " implicit=\"yes\"" else ""
            val attributes = if (m > 0) "" else
                "<attributes><divisions>4</divisions><time><beats>${time.beatsPerBar}</beats><beat-type>${time.noteValue}</beat-type></time></attributes>"
            val repeat = if (random.nextInt(6) == 0) "<barline location=\"right\"><repeat direction=\"backward\"/></barline>" else ""
            val content = (0 until random.nextInt(0, 7)).map { element() }
            val after = if (random.nextInt(4) == 0) direction() else ""
            fun bar(text: String) = "<measure number=\"$m\"$implicit>$attributes$text$repeat</measure>"
            bar(content.joinToString("") { it.first }) to bar(content.joinToString("") { it.second } + after)
        }
        fun file(measures: String) = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><score-partwise version=\"4.0\"><part-list><score-part id=\"P1\">" +
            "<part-name>Flute</part-name></score-part></part-list><part id=\"P1\">$measures</part></score-partwise>"
        return file(bars.joinToString("") { it.first }) to file(bars.joinToString("") { it.second })
    }
}
