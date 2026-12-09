// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.data.musicxml

import hr.bertlab.fluteassistant.domain.flute.FileReading
import hr.bertlab.fluteassistant.domain.flute.Opened
import hr.bertlab.fluteassistant.domain.flute.OpenedFile
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.Hand.LOWER
import hr.bertlab.fluteassistant.domain.score.Hand.UPPER
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.n
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File

/**
 * A file's piano (spec `2026-12-08-flute-piano-design.md`, "From a file"): which part is the flute and which the piano,
 * and everything the piano sounds, in the tune's time. The fixtures are written as MuseScore 4 exports them, abridged
 * (`src/test/resources/musicxml/files/piano-*`).
 */
class PianoFileTest {

    private fun text(name: String): String = File("src/test/resources/musicxml/files/$name.musicxml").readText()

    private fun readText(xml: String): Score = (MusicXmlFile.read(ByteArrayInputStream(xml.toByteArray())) as FileReading.Read).score

    private fun read(name: String): Score = readText(text(name))

    /** [xml] with the parts [ids] taken out, from the part list and the score. */
    private fun without(xml: String, vararg ids: String): String = ids.fold(xml) { s, id ->
        s.replace(Regex("""\s*<score-part id="$id">.*?</score-part>""", RegexOption.DOT_MATCHES_ALL), "")
            .replace(Regex("""\s*<part id="$id">.*?</part>""", RegexOption.DOT_MATCHES_ALL), "")
    }

    /** What sounds of [part]: each note's key, start, end and hand. */
    private fun heard(part: PianoPart) = part.notes.map { listOf(it.pitch.midi, it.start.ticks, it.end.ticks, it.hand) }.toSet()

    private fun key(midi: Int, start: Int, end: Int, hand: Hand) = listOf(midi, start, end, hand)

    /** The piano of the two-bar fixtures: two chords and a chord, over a c held across the bar line. */
    private val twoBars = setOf(
        key(64, 0, 96, UPPER), key(67, 0, 96, UPPER), key(65, 96, 192, UPPER), key(69, 96, 192, UPPER),
        key(65, 192, 384, UPPER), key(69, 192, 384, UPPER), key(72, 192, 384, UPPER), key(48, 0, 384, LOWER),
    )

    @Test
    fun `the flute's tune is the one read without the piano`() {
        for ((name, piano) in listOf("piano-and-flute" to "P2", "piano-first" to "P1", "piano-broken" to "P2", "piano-two-flutes" to "P3")) {
            val both = read(name)
            val alone = readText(without(text(name), piano))
            assertEquals(name, alone.measures, both.measures)
            assertEquals(name, alone.time, both.time)
            assertEquals(name, alone.key, both.key)
            assertEquals(name, alone.pickup, both.pickup)
            assertEquals(name, listOf(n(72, 4), n(74, 4), n(76, 8), n(77, 16)), both.line.items)
        }
        assertEquals(twoBars, heard(read("piano-and-flute").piano))
        assertEquals(twoBars, heard(read("piano-first").piano))
        assertEquals(twoBars, heard(read("piano-two-flutes").piano))
        // The speed is the flute's part's; with none there, the first part's (a tempo mark stands over the top staff).
        assertEquals(96, read("piano-first").tempo)
        assertEquals(96, read("piano-and-flute").tempo)
    }

    @Test
    fun `a flute marked as a piano is still the flute`() {
        val score = read("piano-flute-program-1")
        assertEquals(listOf(n(72, 4), n(74, 4), n(76, 8), n(77, 16)), score.line.items)
        assertEquals(twoBars, heard(score.piano))
    }

    @Test
    fun `a piano alone gives its right hand's tune to the flute and the rest to the piano`() {
        val score = read("piano-only")
        assertEquals(listOf(n(72, 8), n(74, 8), n(76, 16)), score.line.items)
        assertEquals(
            setOf(
                key(64, 0, 96, UPPER), key(67, 0, 192, UPPER), key(48, 0, 192, LOWER),
                key(67, 192, 384, UPPER), key(48, 192, 288, LOWER), key(43, 288, 384, LOWER),
            ),
            heard(score.piano),
        )
    }

    @Test
    fun `two keyboard parts of one staff are two hands`() {
        val score = read("piano-two-hands-two-parts")
        assertEquals(listOf(n(72, 4), n(74, 4), n(76, 8), n(77, 16)), score.line.items)
        assertEquals(
            setOf(key(64, 0, 192, UPPER), key(65, 192, 384, UPPER), key(48, 0, 192, LOWER), key(41, 192, 384, LOWER)),
            heard(score.piano),
        )
    }

    @Test
    fun `a part calls itself a keyboard by its name, its program or its sound`() {
        // The two one-staff piano parts, first stripped of all three: then they are no piano, and only the flute is read.
        val plain = text("piano-two-hands-two-parts").replace("<midi-program>1</midi-program>", "<midi-program>41</midi-program>").replace("Piano", "Keys")
        val hands = setOf(key(64, 0, 192, UPPER), key(65, 192, 384, UPPER), key(48, 0, 192, LOWER), key(41, 192, 384, LOWER))
        assertTrue(readText(plain).piano.isEmpty)
        assertEquals(hands, heard(readText(plain.replace("Keys", "Klavir")).piano))
        assertEquals(hands, heard(readText(plain.replace("Keys", "Grand PIANO")).piano))
        assertEquals(hands, heard(readText(plain.replace("<midi-program>41</midi-program>", "<midi-program>8</midi-program>")).piano))
        val sound = "<instrument-name>Keys</instrument-name><instrument-sound>keyboard.piano</instrument-sound>"
        assertEquals(hands, heard(readText(plain.replace("<instrument-name>Keys</instrument-name>", sound)).piano))
        for (xml in listOf(plain, plain.replace("Keys", "Klavir"))) {
            assertEquals(listOf(n(72, 4), n(74, 4), n(76, 8), n(77, 16)), readText(xml).line.items)
        }
    }

    /** The final review of 2026-12-09: a program says least, and a part that says it is a flute is never a keyboard by it. */
    @Test
    fun `a flute given a piano's program beside a one-staff piano stays the flute`() {
        // The flute's part and one piano part of one staff, both given program 1, as some programs give every part.
        val one = text("piano-two-hands-two-parts")
            .replace(Regex("""<score-part id="P3">.*?</score-part>""", RegexOption.DOT_MATCHES_ALL), "")
            .replace(Regex("""<part id="P3">.*?</part>""", RegexOption.DOT_MATCHES_ALL), "")
            .replace("<midi-program>74</midi-program>", "<midi-program>1</midi-program>")
        val upper = setOf(key(64, 0, 192, UPPER), key(65, 192, 384, UPPER))
        val flute = listOf(n(72, 4), n(74, 4), n(76, 8), n(77, 16))
        for (named in listOf("Flute", "Flauta", "Violin")) { // a part called anything but a keyboard is no keyboard by its program
            val score = readText(one.replace("<part-name>Flute</part-name>", "<part-name>$named</part-name>").replace("<instrument-name>Flute</instrument-name>", "<instrument-name>$named</instrument-name>"))
            assertEquals(named, flute, score.line.items)
            assertEquals(named, upper, heard(score.piano))
        }
        // Neither named a keyboard: the one named a flute is not one by its program; the other is the piano.
        val keys = readText(one.replace("Piano", "Keys"))
        assertEquals(flute, keys.line.items)
        assertEquals(upper, heard(keys.piano))
    }

    @Test
    fun `chords, two voices and triplets are all heard`() {
        val score = read("piano-chords-triplets-voices")
        assertEquals(listOf(n(72, 16)), score.line.items)
        assertEquals(
            setOf(
                key(72, 0, 16, UPPER), key(74, 16, 32, UPPER), key(76, 32, 48, UPPER), key(77, 48, 96, UPPER), key(79, 96, 192, UPPER),
                key(64, 0, 96, UPPER),
                key(48, 0, 192, LOWER), key(52, 0, 192, LOWER), key(55, 0, 192, LOWER),
            ),
            heard(score.piano),
        )
        // A triplet eighth is 16 long; the grace note (b1) and the cue note (a2) are not there.
        assertTrue(score.piano.notes.none { it.pitch.midi == 71 || it.pitch.midi == 81 })
    }

    @Test
    fun `a tie over a bar line is one note`() {
        val bass = read("piano-and-flute").piano.notes.filter { it.hand == LOWER }
        assertEquals(listOf(PianoNote(bass.single().pitch, PianoTime.ZERO, PianoTime(384), LOWER)), bass)
    }

    @Test
    fun `a piano intro is rests in the flute's line`() {
        val score = read("piano-intro")
        assertEquals(listOf(Silence(Duration.WHOLE * 2), n(72, 16)), score.line.items)
        assertEquals(
            setOf(
                key(64, 0, 192, UPPER), key(48, 0, 192, LOWER), key(65, 192, 384, UPPER), key(41, 192, 384, LOWER),
                key(64, 384, 576, UPPER), key(48, 384, 576, LOWER),
            ),
            heard(score.piano),
        )
        // And it opens as a tune.
        assertTrue(OpenedFile.check(MusicXmlFile.read(ByteArrayInputStream(text("piano-intro").toByteArray()))) is Opened.Tune)
    }

    @Test
    fun `the piano repeats where the flute does, after a pickup`() {
        val score = read("piano-pickup-repeat")
        assertEquals(Duration.QUARTER, score.pickup)
        assertEquals(listOf(67, 72, 76, 67, 72, 76), score.line.items.map { (it as Sounding).pitch.midi })
        // Bars of 48, 192 and 144 ticks, played twice: the second time begins at 384.
        assertEquals(listOf(0, 384), score.piano.notes.filter { it.pitch.midi == 50 }.map { it.start.ticks })
        assertEquals(listOf(48, 432), score.piano.notes.filter { it.pitch.midi == 64 }.map { it.start.ticks })
        assertEquals(listOf(240, 624), score.piano.notes.filter { it.pitch.midi == 43 }.map { it.start.ticks })
        assertEquals(PianoTime(768), score.piano.end)
    }

    @Test
    fun `a piano that cannot be read leaves the flute's tune`() {
        val score = read("piano-broken")
        assertTrue(score.piano.isEmpty)
        assertEquals(listOf(n(72, 4), n(74, 4), n(76, 8), n(77, 16)), score.line.items)
    }

    @Test
    fun `past 4,000 notes or 1,200 quarters the rest is not read`() {
        // 300 bars, the piano's right hand in sixteenths: 4,800 notes, of which the first 4,000 are kept.
        val many = readText(duet(300) { "<note><pitch><step>E</step><octave>4</octave></pitch><duration>1</duration><voice>1</voice><type>16th</type><staff>1</staff></note>".repeat(16) })
        assertEquals(4_000, many.piano.notes.size)
        assertEquals(300, many.line.items.size)
        // 450 bars of a whole note: 1,800 quarters, of which the piano's first 1,200 are read.
        val long = readText(duet(450) { "<note><pitch><step>E</step><octave>4</octave></pitch><duration>16</duration><voice>1</voice><type>whole</type><staff>1</staff></note>" })
        assertEquals(300, long.piano.notes.size)
        assertTrue(long.piano.notes.all { it.start < PianoTime(1_200 * PianoTime.PER_QUARTER) })
        assertEquals(450, long.line.items.size)
    }

    /** A flute and a piano of [bars] bars in 4/4 (4 divisions a quarter): the flute a whole c2 a bar, the piano's right hand [rightHand]. */
    private fun duet(bars: Int, rightHand: () -> String): String {
        val flute = (1..bars).joinToString("") { b ->
            val attributes = if (b == 1) "<attributes><divisions>4</divisions><time><beats>4</beats><beat-type>4</beat-type></time></attributes>" else ""
            "<measure number=\"$b\">$attributes<note><pitch><step>C</step><octave>5</octave></pitch><duration>16</duration><voice>1</voice><type>whole</type></note></measure>"
        }
        val piano = (1..bars).joinToString("") { b ->
            val attributes = if (b == 1) "<attributes><divisions>4</divisions><staves>2</staves><time><beats>4</beats><beat-type>4</beat-type></time></attributes>" else ""
            "<measure number=\"$b\">$attributes${rightHand()}</measure>"
        }
        return """<?xml version="1.0" encoding="UTF-8"?><score-partwise version="4.0"><part-list>""" +
            """<score-part id="P1"><part-name>Flute</part-name></score-part><score-part id="P2"><part-name>Piano</part-name></score-part></part-list>""" +
            """<part id="P1">$flute</part><part id="P2">$piano</part></score-partwise>"""
    }

    @Test
    fun `the library's tunes have no piano`() {
        val files = File("../site/public/musicxml").listFiles()!!.filter { it.name.endsWith(".musicxml") }
        assertTrue(files.size > 50)
        for (file in files) {
            val reading = MusicXmlFile.read(file.inputStream())
            if (reading is FileReading.Read) assertTrue(file.name, reading.score.piano.isEmpty)
        }
    }
}
