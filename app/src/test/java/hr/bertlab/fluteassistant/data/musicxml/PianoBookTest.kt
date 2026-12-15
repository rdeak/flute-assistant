// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.data.musicxml

import hr.bertlab.fluteassistant.domain.edit.PianoKeys
import hr.bertlab.fluteassistant.domain.edit.PianoWriter
import hr.bertlab.fluteassistant.domain.edit.ScoreWriter
import hr.bertlab.fluteassistant.domain.flute.FileReading
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.randomKey
import hr.bertlab.fluteassistant.domain.score.randomPickup
import hr.bertlab.fluteassistant.domain.score.randomScore
import hr.bertlab.fluteassistant.domain.score.score
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

/** A book's piano (spec `2026-12-08-flute-piano-design.md`, "In a book"): the file's second part, written and read back as it was. */
class PianoBookTest {

    /** The MusicXML 4.0 schema from the test resources, as `MusicXmlTest` reads it: nothing is fetched. */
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

    /**
     * A random piano for a tune [length] long: both hands, any tick (triplets and finer), notes from a tick to four
     * whole notes (ties over many bar lines), sometimes a silent end past the last note, sometimes past the flute.
     */
    private fun randomPiano(random: Random, length: PianoTime): PianoPart {
        val span = maxOf(length.ticks, PianoTime.PER_QUARTER) + random.nextInt(4) * PianoTime.PER_QUARTER
        val notes = List(1 + random.nextInt(40)) {
            val pitch = Pitch.of(PianoPart.LOWEST + random.nextInt(PianoPart.HIGHEST - PianoPart.LOWEST + 1))
            val start = random.nextInt(span)
            val long = if (random.nextInt(6) == 0) 16 * PianoTime.PER_QUARTER else 2 * PianoTime.PER_QUARTER
            PianoNote(pitch, PianoTime(start), PianoTime(1 + random.nextInt(long)), Hand.entries.random(random))
        }
        val end = if (random.nextBoolean()) PianoTime(span + random.nextInt(3 * PianoTime.PER_QUARTER)) else PianoTime.ZERO
        return PianoPart.of(notes, end)
    }

    private fun lengthOf(score: Score) = PianoTime.of(Duration(score.line.items.sumOf { it.duration.divisions }))

    private val piano = PianoPart.of(
        listOf(
            PianoNote(Pitch.of(64), PianoTime.ZERO, PianoTime(96), Hand.UPPER),
            PianoNote(Pitch.of(67), PianoTime.ZERO, PianoTime(96), Hand.UPPER),
            PianoNote(Pitch.of(48), PianoTime.ZERO, PianoTime(400), Hand.LOWER), // over the bar line, into the silent end
            PianoNote(Pitch.of(72), PianoTime(96), PianoTime(16), Hand.UPPER), // a triplet eighth
        ),
        PianoTime(480),
    )

    @Test
    fun `500 random pianos read back as they were`() {
        val random = Random(20261209)
        repeat(500) {
            val time = TimeSignature.entries.random(random)
            val flute = if (random.nextInt(8) == 0) Score(time = time) else randomScore(random, time, randomKey(random), randomPickup(random, time))
            val score = flute.copy(piano = randomPiano(random, lengthOf(flute)))
            val back = MusicXmlReader.read(MusicXmlWriter.write(score))
            assertEquals("piano $it", score.piano, back.piano)
            assertEquals("tune $it", score, back)
        }
    }

    @Test
    fun `a book with a piano is valid MusicXML`() {
        val random = Random(8)
        validate(MusicXmlWriter.write(score(n(67, 4), n(69, 12), pickup = Duration.QUARTER, key = KeySignature(-2)).copy(piano = piano)))
        validate(MusicXmlWriter.write(Score(piano = piano)))
        repeat(40) {
            val time = TimeSignature.entries.random(random)
            val flute = randomScore(random, time, randomKey(random), randomPickup(random, time))
            validate(MusicXmlWriter.write(flute.copy(piano = randomPiano(random, lengthOf(flute)))))
        }
    }

    @Test
    fun `a piano the keys write near the time limit reads back as written, and ends by the latest end`() {
        val random = Random(20261210)
        val limit = PianoPart.LIMIT.ticks
        repeat(300) { run ->
            // A book's piano ending a little before the limit or past it, as the book is read, in any time, beside a flute
            // or none (a pickup moves the bar lines, and a note over one comes back as a tie).
            val time = TimeSignature.entries.random(random)
            val flute = if (random.nextBoolean()) Score(time = time) else randomScore(random, time, randomKey(random), randomPickup(random, time))
            val end = limit + random.nextInt(-16 * 48, 4 * 48)
            val notes = List(1 + random.nextInt(4)) {
                val start = end - 1 - random.nextInt(8 * 48)
                PianoNote(Pitch.of(48 + random.nextInt(36)), PianoTime(start), PianoTime(1 + random.nextInt(4 * 48)), Hand.entries.random(random))
            }
            val writer = ScoreWriter(MusicXmlReader.read(MusicXmlWriter.write(flute.copy(piano = PianoPart.of(notes, PianoTime(end))))))
            val piano = PianoWriter(writer)
            var now = 0L
            repeat(1 + random.nextInt(30)) {
                when (random.nextInt(8)) {
                    0 -> piano.chooseOctave(PianoKeys.OCTAVES.random(random))
                    1 -> random.nextInt(piano.part.steps.size + 1).let { index ->
                        repeat(2) { if (piano.selected != index) piano.tapStep(index) } // chosen, as a child's second tap does
                    }
                    2 -> piano.erase()
                    else -> {
                        piano.press(if (random.nextInt(4) == 0) null else random.nextInt(7), now)
                        now += 30 + random.nextInt(2_000)
                        piano.release(now)
                    }
                }
                now += 30 + random.nextInt(1_000)
            }
            val back = MusicXmlReader.read(MusicXmlWriter.write(writer.score)).piano
            assertEquals("run $run", writer.score.piano, back)
            assertTrue("run $run ends at ${back.end}", back.end <= PianoPart.LATEST_END)
        }
    }

    @Test
    fun `a piano written in the middle by the keys reads back from the book as written`() {
        val random = Random(20261215)
        val limit = PianoPart.LIMIT.ticks
        var inserted = 0
        var replaced = 0
        var refused = 0
        repeat(300) { run ->
            // A book's piano with a chord, a silence and a long C2 under four notes at its start, its last strike near the
            // limit, and its end at its last note, a little after it or at the latest end (where a book's reader ends a part).
            val time = TimeSignature.entries.random(random)
            val flute = if (random.nextBoolean()) Score(time = time) else randomScore(random, time, randomKey(random), randomPickup(random, time))
            val last = limit - 1 - random.nextInt(12 * 48)
            val notes = listOf(
                PianoNote(Pitch.of(48), PianoTime(0), PianoTime(96), Hand.LOWER),
                PianoNote(Pitch.of(52), PianoTime(0), PianoTime(96), Hand.LOWER),
                PianoNote(Pitch.of(55), PianoTime(0), PianoTime(48), Hand.LOWER),
                PianoNote(Pitch.of(36), PianoTime(144), PianoTime(192), Hand.LOWER),
                PianoNote(Pitch.of(64), PianoTime(144), PianoTime(48), Hand.UPPER),
                PianoNote(Pitch.of(65), PianoTime(192), PianoTime(48), Hand.UPPER),
                PianoNote(Pitch.of(67), PianoTime(240), PianoTime(48), Hand.UPPER),
                PianoNote(Pitch.of(69), PianoTime(288), PianoTime(48), Hand.UPPER),
                PianoNote(Pitch.of(72), PianoTime(last), PianoTime(1 + random.nextInt(4 * 48)), Hand.UPPER),
            )
            val end = when (random.nextInt(3)) {
                0 -> PianoTime.ZERO
                1 -> PianoTime(last + 4 * 48 + random.nextInt(4 * 48))
                else -> PianoPart.LATEST_END
            }
            val writer = ScoreWriter(MusicXmlReader.read(MusicXmlWriter.write(flute.copy(piano = PianoPart.of(notes, end)))))
            val piano = PianoWriter(writer)
            var now = 0L
            repeat(1 + random.nextInt(30)) {
                val steps = piano.part.steps.size
                when (random.nextInt(10)) {
                    0 -> piano.chooseOctave(PianoKeys.OCTAVES.random(random))
                    1 -> piano.placeCaret(0)
                    2 -> piano.placeCaret(random.nextInt(steps + 1))
                    3 -> if (steps > 0) {
                        val index = random.nextInt(steps)
                        piano.placeCaret(index + 1)
                        piano.tapStep(index)
                    }
                    4 -> piano.erase()
                    else -> {
                        piano.press(if (random.nextInt(4) == 0) null else random.nextInt(7), now)
                        now += 30 + random.nextInt(2_000)
                        val ended = piano.release(now)
                        if (ended != null) {
                            if (ended.inserted) inserted++
                            if (ended.replaced) replaced++
                            if (!ended.added) refused++
                        }
                    }
                }
                now += 30 + random.nextInt(1_000)
            }
            val back = MusicXmlReader.read(MusicXmlWriter.write(writer.score)).piano
            assertEquals("run $run", writer.score.piano, back)
            assertTrue("run $run ends at ${back.end}", back.end <= PianoPart.LATEST_END)
        }
        assertTrue("written in the middle $inserted, on a chosen step $replaced, refused $refused", inserted >= 100 && replaced >= 50 && refused >= 100)
    }

    @Test
    fun `a piano ends by the latest end however long the flute goes on`() {
        // A flute note tied on for 400 bars, and a piano that plays at the start and rests to the flute's end.
        val tune = score(n(72, 6_400)).copy(piano = PianoPart.of(listOf(PianoNote(Pitch.of(48), PianoTime.ZERO, PianoTime(48), Hand.LOWER)), PianoTime(1_600 * PianoTime.PER_QUARTER)))
        val text = MusicXmlWriter.write(tune)
        val book = MusicXmlReader.read(text).piano
        val file = (MusicXmlFile.read(text.byteInputStream()) as FileReading.Read).score.piano
        for ((how, piano) in listOf("book" to book, "file" to file)) {
            assertEquals(how, tune.piano.notes, piano.notes)
            assertEquals(how, PianoPart.LATEST_END, piano.end)
        }
    }

    @Test
    fun `a book with no piano is the bytes of before`() {
        val golden = checkNotNull(javaClass.classLoader?.getResource("musicxml/plain.musicxml")).readText()
        val text = MusicXmlWriter.write(score(n(67, 4), n(69, 4), n(71, 12), n(72, 2), n(74, 2), n(76, 8)).copy(piano = PianoPart.EMPTY))
        assertEquals(golden, text)
        assertFalse("P2" in text)
    }

    @Test
    fun `a broken piano costs the book only its piano`() {
        val tune = score(n(67, 4), n(69, 12), n(71, 16), key = KeySignature(1), pickup = Duration.QUARTER).copy(piano = piano)
        val text = MusicXmlWriter.write(tune)
        assertTrue("<part id=\"P2\">" in text)
        val broken = text.replaceFirst(Regex("(<part id=\"P2\">.*?)<duration>\\d+</duration>", RegexOption.DOT_MATCHES_ALL), "$1<duration>x</duration>")
        val cut = text.replace(Regex("\\s*<score-part id=\"P2\">.*?</score-part>", RegexOption.DOT_MATCHES_ALL), "")
            .replace(Regex("\\s*<part id=\"P2\">.*?</part>", RegexOption.DOT_MATCHES_ALL), "")
        val read = MusicXmlReader.read(broken)
        assertTrue(read.piano.isEmpty)
        assertEquals(tune.copy(piano = PianoPart.EMPTY), read)
        assertEquals(MusicXmlReader.read(cut), read)
    }
}
