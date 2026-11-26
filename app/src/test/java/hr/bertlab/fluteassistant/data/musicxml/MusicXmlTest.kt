// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.data.musicxml

import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.metronome.TempoBand
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.randomScore
import hr.bertlab.fluteassistant.domain.score.score
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.bootstrap.DOMImplementationRegistry
import org.w3c.dom.ls.DOMImplementationLS
import org.w3c.dom.ls.LSResourceResolver
import java.io.StringReader
import javax.xml.XMLConstants
import javax.xml.transform.stream.StreamSource
import javax.xml.validation.Schema
import javax.xml.validation.SchemaFactory
import kotlin.random.Random

/** The MusicXML text a score is written as and read back from (spec 2026-11-26, "The file"), on the JVM. */
class MusicXmlTest {

    private fun resource(path: String): String = checkNotNull(javaClass.classLoader?.getResource(path)) { path }.readText()

    /**
     * The official MusicXML 4.0 schema (test resources only, never in the app), its two imports resolved from the same
     * folder: nothing is fetched from the network.
     */
    private val schema: Schema by lazy {
        val factory = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI)
        val ls = DOMImplementationRegistry.newInstance().getDOMImplementation("LS") as DOMImplementationLS
        factory.resourceResolver = LSResourceResolver { _, _, _, systemId, _ ->
            val local = javaClass.classLoader?.getResource("musicxml/schema/" + systemId.substringAfterLast('/'))
            local?.let { url -> ls.createLSInput().apply { this.systemId = url.toString(); byteStream = url.openStream() } }
        }
        factory.newSchema(javaClass.classLoader?.getResource("musicxml/schema/musicxml.xsd"))
    }

    private fun validate(text: String) = schema.newValidator().validate(StreamSource(StringReader(text)))

    @Test
    fun `a score is written as the golden file`() =
        assertEquals(resource("musicxml/plain.musicxml"), MusicXmlWriter.write(score(n(67, 4), n(69, 4), n(71, 12), n(72, 2), n(74, 2), n(76, 8))))

    @Test
    fun `every score comes back as it was`() {
        val random = Random(1)
        for (time in TimeSignature.entries) {
            repeat(2_000) {
                val score = randomScore(random, time)
                assertEquals(score, MusicXmlReader.read(MusicXmlWriter.write(score)))
            }
        }
    }

    @Test
    fun `what is written is valid MusicXML 4`() {
        val random = Random(1)
        validate(MusicXmlWriter.write(Score()))
        for (time in TimeSignature.entries) repeat(20) { validate(MusicXmlWriter.write(randomScore(random, time))) }
    }

    @Test
    fun `speed is the click's in the mark and the quarter's in the sound`() {
        val text = MusicXmlWriter.write(score(n(67, 2), time = TimeSignature.SIX_EIGHT, tempo = 120))
        assertTrue("<beat-unit>eighth</beat-unit><per-minute>120</per-minute>" in text)
        assertTrue("<sound tempo=\"60\"/>" in text)
        assertEquals(120, MusicXmlReader.read(text).tempo)
    }

    @Test
    fun `an empty score is a part with one empty measure and reads back empty`() =
        assertEquals(Score(TimeSignature.THREE_FOUR, 88), MusicXmlReader.read(MusicXmlWriter.write(Score(TimeSignature.THREE_FOUR, 88))))

    @Test
    fun `a file from elsewhere reads to a regular score`() {
        val text = resource("musicxml/plain.musicxml")
            .replace(
                "<score-partwise",
                "<!DOCTYPE score-partwise PUBLIC \"-//Recordare//DTD MusicXML 4.0 Partwise//EN\" \"http://www.musicxml.org/dtds/partwise.dtd\">\n<score-partwise",
            )
            .replace(
                "<voice>1</voice><type>half</type></note>",
                "<voice>1</voice><type>half</type><lyric><text>la</text></lyric></note>\n" +
                    "<note><chord/><pitch><step>G</step><octave>5</octave></pitch><duration>8</duration><type>half</type></note>",
            )
        assertEquals(score(n(67, 4), n(69, 4), n(71, 12), n(72, 2), n(74, 2), n(76, 8)), MusicXmlReader.read(text))
    }

    @Test
    fun `an over full bar and a tie to nothing come back regular`() {
        val text = MusicXmlWriter.write(score(n(67, 8), time = TimeSignature.TWO_FOUR))
            .replace("<duration>8</duration>", "<duration>16</duration>")
            .replace("<type>half</type>", "<type>whole</type><tie type=\"start\"/>")
        assertEquals(score(n(67, 16), time = TimeSignature.TWO_FOUR), MusicXmlReader.read(text))
    }

    /** A number that is not a number (the final review of 2026-11-26: `NaN` crashed every start) is read as none. */
    @Test
    fun `a number that is not finite is read as none`() {
        val plain = resource("musicxml/plain.musicxml")
        val notes = score(n(67, 4), n(69, 4), n(71, 12), n(72, 2), n(74, 2), n(76, 8))
        val noTempo = plain.replace("<per-minute>100</per-minute>", "<per-minute>NaN</per-minute>").replace("<sound tempo=\"100\"/>", "<sound tempo=\"NaN\"/>")
        assertEquals(notes.copy(tempo = MetronomeConfig.DEFAULT_BPM), MusicXmlReader.read(noTempo))
        assertEquals(notes.copy(tempo = 90), MusicXmlReader.read(plain.replace("<per-minute>100</per-minute>", "<per-minute>Infinity</per-minute>").replace("tempo=\"100\"", "tempo=\"90\"")))
        val sharp = MusicXmlWriter.write(score(n(66, 4))).replace("<alter>1</alter>", "<alter>NaN</alter>").replace(Regex("<accidental>[^<]*</accidental>"), "")
        assertEquals(score(n(65, 4)), MusicXmlReader.read(sharp))
    }

    /** A speed off the speed knob's ring, from a file from elsewhere, is brought onto it, as opening a book does. */
    @Test
    fun `a speed off the ring is brought onto it`() {
        val plain = resource("musicxml/plain.musicxml")
        assertEquals(TempoBand.MIN_BPM, MusicXmlReader.read(plain.replace("<per-minute>100</per-minute>", "<per-minute>-5</per-minute>")).tempo)
        assertEquals(TempoBand.MAX_BPM, MusicXmlReader.read(plain.replace("<per-minute>100</per-minute>", "<per-minute>999</per-minute>")).tempo)
    }

    /** Whatever the parser trips on in a file is a [MusicXmlException], never a crash: a character it cannot hold. */
    @Test
    fun `what the reader trips on is refused, not thrown`() {
        val text = resource("musicxml/plain.musicxml").replace("<part-name>Flute</part-name>", "<part-name>&#99999999999;</part-name>")
        assertThrows(MusicXmlException::class.java) { MusicXmlReader.read(text) }
    }

    @Test
    fun `what is not MusicXML is refused`() {
        assertThrows(MusicXmlException::class.java) { MusicXmlReader.read("60:2,r:2") }
        assertThrows(MusicXmlException::class.java) { MusicXmlReader.read("<score-partwise version=\"4.0\"></score-partwise>") }
    }
}
