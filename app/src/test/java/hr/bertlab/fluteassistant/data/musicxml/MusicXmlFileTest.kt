// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.data.musicxml

import hr.bertlab.fluteassistant.domain.flute.FileReading
import hr.bertlab.fluteassistant.domain.flute.Gap
import hr.bertlab.fluteassistant.domain.flute.Opened
import hr.bertlab.fluteassistant.domain.flute.OpenedFile
import hr.bertlab.fluteassistant.domain.flute.Refusal
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.Letter
import hr.bertlab.fluteassistant.domain.score.NoteValue
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Repeats
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.randomKey
import hr.bertlab.fluteassistant.domain.score.randomPickup
import hr.bertlab.fluteassistant.domain.score.randomScore
import hr.bertlab.fluteassistant.domain.score.s
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.domain.score.sixteenths
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.random.Random

/**
 * An opened file read into one line of music (stage 2, spec `2026-11-26-musicxml-tunes-in-design.md`, "Reading and the
 * check"): its first part, first staff and first voice, kept as the file wrote its bars, and what it could not hold
 * said as gaps. The fixtures are written by hand the way MuseScore 4 exports a file.
 */
class MusicXmlFileTest {

    private fun resourceStream(path: String): InputStream = checkNotNull(javaClass.classLoader?.getResourceAsStream(path)) { path }

    private fun fixture(name: String): FileReading = MusicXmlFile.read(resourceStream("musicxml/files/$name.musicxml"))

    private fun read(name: String): FileReading.Read = fixture(name) as FileReading.Read

    private fun stream(text: String): InputStream = ByteArrayInputStream(text.toByteArray(Charsets.UTF_8))

    /** Since 2026-12-02 (spec `2026-12-02-file-spelling-reading-design.md`): a file keeps its own spelling and its key. */
    @Test
    fun `a file keeps its own spelling and a key to seven signs`() {
        fun tune(name: String) = (OpenedFile.check(read(name)) as Opened.Tune).score
        fun pitches(name: String) = tune(name).line.items.filterIsInstance<Sounding>().map { it.pitch }
        assertEquals(KeySignature(4), tune("e-major").key)
        assertTrue(Pitch(Letter.D, 1, 5) in pitches("e-major"))
        assertEquals(KeySignature(1), tune("e-minor-harmonic").key)
        assertTrue(Pitch(Letter.D, 1, 5) in pitches("e-minor-harmonic"))
        assertEquals(KeySignature(-3), tune("e-flat-major").key)
        assertTrue(Pitch(Letter.A, -1, 4) in pitches("e-flat-major"))
        assertTrue(Pitch(Letter.E, 1, 5) in pitches("f-sharp-minor-harmonic"))
        assertEquals(KeySignature(-7), tune("seven-flats").key)
        assertEquals(listOf(Pitch(Letter.C, -1, 5), Pitch(Letter.D, -1, 5), Pitch(Letter.E, -1, 5), Pitch(Letter.F, -1, 5)), pitches("seven-flats"))
    }

    @Test
    fun `a double sharp and a note under c1 cannot be written yet, and say so`() {
        val double = OpenedFile.check(read("double-sharp")) as Opened.Refused
        assertEquals(Refusal.NOT_WRITTEN_YET, double.reason)
        assertEquals(1, double.cause.doubles)
        val low = OpenedFile.check(read("b-sharp-3")) as Opened.Refused
        assertEquals(Refusal.NOT_WRITTEN_YET, low.reason)
        assertEquals(1, low.cause.belowStaff)
    }

    /**
     * A plain file of one part in [beats]/[beatType] at four divisions to the quarter, its first measure holding [notes]
     * and [more] measures after it (put in after the indent is trimmed, so the XML declaration opens the file).
     */
    private fun plain(notes: String, beats: Int = 4, beatType: Int = 4, more: String = ""): String = """
        <?xml version="1.0" encoding="UTF-8"?>
        <score-partwise version="4.0">
          <part-list><score-part id="P1"><part-name>Flute</part-name></score-part></part-list>
          <part id="P1">
            <measure number="1">
              <attributes><divisions>4</divisions><time><beats>$beats</beats><beat-type>$beatType</beat-type></time></attributes>
              NOTES
            </measure>
            MORE
          </part>
        </score-partwise>
    """.trimIndent().replace("NOTES", notes).replace("MORE", more)

    private fun quarter(step: String, octave: Int = 4) =
        "<note><pitch><step>$step</step><octave>$octave</octave></pitch><duration>4</duration><voice>1</voice><type>quarter</type></note>"

    @Test
    fun `a second voice, lyrics and words are left out`() {
        val read = read("musescore-style")
        assertEquals(score(n(67, 4), n(69, 4), n(71, 8), time = TimeSignature.TWO_FOUR, key = KeySignature(1)).measures, read.score.measures)
        assertEquals(TimeSignature.TWO_FOUR to KeySignature(1), read.score.time to read.score.key)
        assertEquals(emptySet<Gap>(), read.gaps)
    }

    @Test
    fun `a value comes from the duration when a note has no type`() {
        val read = read("divisions-480")
        assertEquals(score(n(67, 4), n(69, 4), n(71, 8), time = TimeSignature.TWO_FOUR, key = KeySignature(1)).measures, read.score.measures)
        assertEquals(emptySet<Gap>(), read.gaps)
    }

    @Test
    fun `a whole-bar rest is a silence as long as the bar`() =
        assertEquals(listOf(n(67, 12), s(12), n(69, 12)), read("whole-bar-rest").score.line.items)

    /**
     * A bar of rest written as a whole rest with no `measure="yes"` (the review of 2026-12-22): the whole rest is the
     * sign for a bar of rest in any time. Read as four quarters in a bar of three, it made the file one the app cannot write.
     */
    @Test
    fun `a whole rest that takes a shorter bar is a whole-bar rest`() {
        val rest = "<note><rest/><duration>12</duration><voice>1</voice><type>whole</type></note>"
        val more = """<measure number="2">$rest</measure><measure number="3">${quarter("A").repeat(3)}</measure>"""
        val read = MusicXmlFile.read(stream(plain(quarter("G").repeat(3), beats = 3, more = more))) as FileReading.Read
        assertEquals(List(3) { n(67, 4) } + s(12) + List(3) { n(69, 4) }, read.score.line.items)
        assertEquals(listOf(12, 12, 12), read.score.measures.map { it.duration.sixteenths })
        assertTrue(OpenedFile.check(read) is Opened.Tune)
    }

    @Test
    fun `of a chord the highest note is kept`() = assertEquals(listOf(n(67, 16)), read("chord").score.line.items)

    @Test
    fun `a forward in the line's voice is a silence`() = assertEquals(listOf(n(67, 4), s(4), n(69, 8)), read("forward").score.line.items)

    @Test
    fun `an implicit first measure is the pickup`() {
        val read = read("pickup")
        assertEquals(Duration.QUARTER, read.score.pickup)
        assertEquals(listOf(n(62, 4), n(67, 16)), read.score.line.items)
    }

    @Test
    fun `a triplet is a gap`() = assertTrue(Gap.VALUE in read("triplet").gaps)

    @Test
    fun `a thirty-second is a gap`() = assertTrue(Gap.VALUE in read("thirty-second").gaps)

    @Test
    fun `a beat the metronome has not is a gap`() = assertTrue(Gap.BEAT in read("six-four").gaps)

    @Test
    fun `a change of beat is a gap`() = assertTrue(Gap.BEAT in read("beat-change").gaps)

    @Test
    fun `a change of key is a gap`() = assertTrue(Gap.KEY in read("key-change").gaps)

    @Test
    fun `a timewise score is unreadable`() = assertEquals(FileReading.Unreadable, fixture("timewise"))

    // Repeats written out in full (stage 2: drawn in stage 3).

    @Test
    fun `a repeat is written out`() =
        assertEquals(listOf(n(60, 4), n(62, 4), n(60, 4), n(62, 4), n(64, 8)), read("repeat").score.line.items)

    @Test
    fun `endings are written out`() =
        assertEquals(listOf(n(60, 4), n(62, 4), n(64, 8), n(60, 4), n(62, 4), n(65, 8), n(67, 8)), read("endings").score.line.items)

    @Test
    fun `an ending of two bars is written out once`() =
        assertEquals(
            listOf(n(60, 4), n(62, 4), n(64, 4), n(65, 4), n(67, 8), n(60, 4), n(62, 4), n(69, 4), n(71, 4), n(72, 8)),
            read("long-ending").score.line.items,
        )

    /** Three endings, each under its own repeat sign at the default two (the final review, I2): the third is played. */
    @Test
    fun `three endings are written out`() =
        assertEquals(
            listOf(n(60, 4), n(62, 4), n(64, 8), n(60, 4), n(62, 4), n(65, 8), n(60, 4), n(62, 4), n(67, 8)),
            read("three-endings").score.line.items,
        )

    @Test
    fun `D C al Fine is written out`() =
        assertEquals(listOf(n(60, 8), n(62, 8), n(64, 8), n(65, 8), n(60, 8), n(62, 8)), read("dc-al-fine").score.line.items)

    @Test
    fun `the bar before a repeat joins the pickup it goes back to`() {
        val read = read("pickup-repeat")
        assertEquals(listOf(4, 12, 12, 12, 8), read.score.measures.map { it.duration.sixteenths })
        assertEquals(Duration.QUARTER, read.score.pickup)
    }

    @Test
    fun `a segno is a gap`() = assertTrue(Gap.JUMP in read("segno").gaps)

    /** A quarter tied to an eighth where the app would write one dotted quarter: the file's split stays. */
    @Test
    fun `the bars are kept as the file wrote them`() {
        val tied = """
            <note><pitch><step>G</step><octave>4</octave></pitch><duration>4</duration><tie type="start"/><voice>1</voice><type>quarter</type><notations><tied type="start"/></notations></note>
            <note><pitch><step>G</step><octave>4</octave></pitch><duration>2</duration><tie type="stop"/><voice>1</voice><type>eighth</type><notations><tied type="stop"/></notations></note>
        """
        val read = MusicXmlFile.read(stream(plain(tied))) as FileReading.Read
        assertEquals(listOf(NoteValue.QUARTER, NoteValue.EIGHTH), read.score.measures[0].notes.take(2).map { it.value })
        assertEquals(listOf(n(67, 6)), read.score.line.items)
    }

    @Test
    fun `more notes than the reader keeps is a gap and reading stops`() {
        val bars = (1..501).joinToString("\n") { """<measure number="${it + 1}">${quarter("G").repeat(4)}</measure>""" }
        val read = MusicXmlFile.read(stream(plain(quarter("G"), more = bars))) as FileReading.Read
        assertTrue(Gap.LONG in read.gaps)
        assertTrue(read.score.measures.sumOf { it.notes.size } <= MusicXmlFile.MAX_NOTES)
    }

    /**
     * The limit holds for the tune the repeats write out, not only for the notes the file holds (the review of
     * 2026-11-28: one bar of 1,999 notes played a thousand times was two million notes for the check to build, more
     * than a phone's memory).
     */
    @Test
    fun `more notes than the reader keeps once the repeats are written out is a gap and the rest is not kept`() {
        val sixteenth = "<note><pitch><step>G</step><octave>4</octave></pitch><duration>1</duration><voice>1</voice><type>16th</type></note>"
        val bar = sixteenth.repeat(16) + """<barline location="right"><repeat direction="backward" times="200"/></barline>"""
        val read = MusicXmlFile.read(stream(plain(bar))) as FileReading.Read
        assertTrue(Gap.LONG in read.gaps)
        assertTrue(read.score.measures.sumOf { it.notes.size } <= MusicXmlFile.MAX_NOTES)
        assertEquals(Refusal.TOO_LONG, (OpenedFile.check(read) as Opened.Refused).reason)
    }

    // The limits (stage 2, "Hostile and huge files"): whatever goes over is refused, never cut.

    @Test(timeout = 10_000)
    fun `more than four megabytes is unreadable`() {
        val padded = MusicXmlWriter.write(score(n(67, 4))).replaceFirst("<score-partwise", "<!-- ${"x".repeat(MusicXmlFile.MAX_BYTES)} -->\n<score-partwise")
        assertEquals(FileReading.Unreadable, MusicXmlFile.read(stream(padded)))
    }

    @Test(timeout = 10_000)
    fun `a zip that inflates past the limit is unreadable`() {
        val bytes = ByteArrayOutputStream().also { out ->
            ZipOutputStream(out).use { zip ->
                zip.putNextEntry(ZipEntry("zeros.bin"))
                val zeros = ByteArray(1024 * 1024)
                repeat(64) { zip.write(zeros) }
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("score.musicxml"))
                zip.write(MusicXmlWriter.write(score(n(67, 4))).toByteArray())
                zip.closeEntry()
            }
        }.toByteArray()
        assertTrue(bytes.size < MusicXmlFile.MAX_BYTES)
        assertEquals(FileReading.Unreadable, MusicXmlFile.read(ByteArrayInputStream(bytes)))
    }

    /**
     * Elements nested as deep as four megabytes allow (half a million) do no harm: the parser grows its stack a few
     * places at a time, so depth costs it time as its square, and the reader stops at [MusicXmlParser.MAX_DEPTH] first
     * (200,000 took over ten seconds in a full run before it did).
     */
    @Test(timeout = 10_000)
    fun `half a million nested elements do no harm`() {
        val deep = "<?xml version=\"1.0\"?><score-partwise>" + "<a>".repeat(500_000) + "</a>".repeat(500_000) + "</score-partwise>"
        assertTrue(deep.length < MusicXmlFile.MAX_BYTES)
        assertEquals(FileReading.Unreadable, MusicXmlFile.read(stream(deep)))
    }

    /**
     * A duration past what a whole number of sixteenths holds in an Int (the final review, I1: 400 bytes that wrapped to
     * a negative start and asked for 112 million rests): a gap, read at once.
     */
    @Test(timeout = 10_000)
    fun `a duration too long for any bar is a gap and costs nothing`() {
        val huge = plain(
            "<note><pitch><step>G</step><octave>4</octave></pitch><duration>600000000</duration><voice>1</voice><type>quarter</type></note>" +
                "<forward><duration>450000000</duration><voice>1</voice></forward>",
        ).replace("<divisions>4</divisions>", "<divisions>1</divisions>")
        val read = MusicXmlFile.read(stream(huge)) as FileReading.Read
        assertTrue(Gap.VALUE in read.gaps)
        assertTrue(read.score.line.items.size <= 2)
    }

    /**
     * The entity scan reads every encoding the parser does (M6): UTF-16 either way round with no mark, and UTF-32, so an
     * entity Android's parser would read as nothing is found in each.
     */
    @Test
    fun `the entity scan reads every encoding the parser reads`() {
        for (charset in listOf(Charsets.UTF_16LE, Charsets.UTF_16BE, charset("UTF-32BE"), charset("UTF-32LE"), Charsets.UTF_8)) {
            assertTrue(charset.name(), MusicXmlFile.usesForeignEntities("<?xml version=\"1.0\"?><a>&x;</a>".toByteArray(charset)))
            assertFalse(charset.name(), MusicXmlFile.usesForeignEntities("<?xml version=\"1.0\"?><a>&amp;&#65;</a>".toByteArray(charset)))
        }
    }

    /** Reading stops past the most bars a tune is played through (the final review, I1): the rest is never kept. */
    @Test
    fun `reading stops past a thousand bars`() {
        val bars = (2..1_100).joinToString("") { """<measure number="$it"/>""" }
        val parsed = MusicXmlParser.parse(MusicXmlParser.newParser().apply { setInput(stream(plain(quarter("G"), more = bars)), null) })
        assertTrue(Gap.LONG in parsed.gaps)
        assertTrue(parsed.measures.size <= Repeats.MAX_BARS + 1)
    }

    /** An ending's numbers are the few a page prints (the final review, I1): a huge one is not one. */
    @Test
    fun `an ending's numbers are small ones`() {
        val ending = """<barline location="left"><ending number="1, 1000000" type="start"/></barline>""" + quarter("G")
        val parsed = MusicXmlParser.parse(MusicXmlParser.newParser().apply { setInput(stream(plain(ending)), null) })
        assertEquals(setOf(1), parsed.signs.first().endings)
    }

    /** A whole-bar rest in a short first bar (the flute resting through another part's pickup, M3) is as long as it says. */
    @Test
    fun `a whole-bar rest in the pickup's bar keeps the pickup`() {
        val xml = plain(quarter("G") + quarter("A") + quarter("B"), beats = 3)
            .replace("<measure number=\"1\">", "<measure number=\"0\" implicit=\"yes\"><attributes><divisions>4</divisions><time><beats>3</beats><beat-type>4</beat-type></time></attributes><note><rest measure=\"yes\"/><duration>4</duration><voice>1</voice></note></measure><measure number=\"1\">")
        val read = MusicXmlFile.read(stream(xml)) as FileReading.Read
        assertEquals(Duration.QUARTER, read.score.pickup)
        assertEquals(listOf(s(4), n(67, 4), n(69, 4), n(71, 4)), read.score.line.items)
    }

    /** A 4/4 file's first measure [content], marked as the pickup, before a bar of four quarter Gs and [more] measures. */
    private fun withPickup(content: String, more: String = ""): String = plain(quarter("G").repeat(4), more = more).replace(
        "<measure number=\"1\">",
        "<measure number=\"0\" implicit=\"yes\"><attributes><divisions>4</divisions><time><beats>4</beats><beat-type>4</beat-type></time></attributes>$content</measure><measure number=\"1\">",
    )

    private fun tune(xml: String) = (OpenedFile.check(MusicXmlFile.read(stream(xml))) as Opened.Tune).score

    private val fourGs = arrayOf(n(67, 4), n(67, 4), n(67, 4), n(67, 4))

    /**
     * A pickup stands at its bar's end, and a silence the reader writes into it is split from there, as the app writes
     * rests (the review of 2026-11-27): three eighths before a 4/4 bar are an eighth and a quarter, so beat 4 shows;
     * split from the bar's start they were one dotted quarter, until the bar was next written again.
     */
    @Test
    fun `a whole-bar rest in the pickup's bar is written from the pickup's place`() {
        val tune = tune(withPickup("<note><rest measure=\"yes\"/><duration>6</duration><voice>1</voice></note>"))
        assertEquals(Duration(6), tune.pickup)
        assertEquals(score(s(6), *fourGs, pickup = Duration(6)).measures, tune.measures)
    }

    @Test
    fun `a forward in the pickup's bar is written from the pickup's place`() {
        val eighth = "<note><pitch><step>G</step><octave>4</octave></pitch><duration>2</duration><voice>1</voice><type>eighth</type></note>"
        val tune = tune(withPickup("<forward><duration>4</duration><voice>1</voice></forward>$eighth"))
        assertEquals(score(s(4), n(67, 2), *fourGs, pickup = Duration(6)).measures, tune.measures)
    }

    /** The pickup played again after the short bar before a repeat sign stands where that bar ends: the same place. */
    @Test
    fun `the pickup's silence is written from its place when a repeat plays it again`() {
        val eighth = "<note><pitch><step>A</step><octave>4</octave></pitch><duration>2</duration><voice>1</voice><type>eighth</type></note>"
        val last = """<measure number="2">${quarter("A")}${quarter("A")}$eighth<barline location="right"><repeat direction="backward"/></barline></measure>"""
        val tune = tune(withPickup("<note><rest measure=\"yes\"/><duration>6</duration><voice>1</voice></note>", more = last))
        val once = arrayOf(s(6), *fourGs, n(69, 4), n(69, 4), n(69, 2))
        assertEquals(score(*once, *once, pickup = Duration(6)).measures, tune.measures)
    }

    /**
     * A silence stands where the notes kept before it end, not where the file's time put it (the review of 2026-11-28):
     * after notes the line cannot hold (triplets here, left out and a gap) the file's time is past what was kept, the
     * pickup's silence was written from past its bar's end, and the reader never came back from it.
     */
    @Test(timeout = 10_000)
    fun `a silence after notes left out of the pickup is read and the gap is said`() {
        val triplets = listOf(1, 1, 2).joinToString("") {
            "<note><pitch><step>B</step><octave>4</octave></pitch><duration>$it</duration><voice>1</voice><type>eighth</type>" +
                "<time-modification><actual-notes>3</actual-notes><normal-notes>2</normal-notes></time-modification></note>"
        }
        val xml = withPickup(quarter("G") + quarter("A") + triplets + "<forward><duration>4</duration><voice>1</voice></forward>")
        val read = MusicXmlFile.read(stream(xml)) as FileReading.Read
        assertTrue(Gap.VALUE in read.gaps)
        assertEquals(listOf(NoteValue.QUARTER, NoteValue.QUARTER, NoteValue.QUARTER), read.score.measures[0].notes.map { it.value })
        assertEquals(Refusal.NOT_WRITTEN_YET, (OpenedFile.check(read) as Opened.Refused).reason)
    }

    /** The same with no gap: a note written shorter than the time it takes. Its value is the written one, as everywhere. */
    @Test(timeout = 10_000)
    fun `a silence in the pickup stands where the notes kept before it end`() {
        val short = "<note><pitch><step>A</step><octave>4</octave></pitch><duration>4</duration><voice>1</voice><type>eighth</type></note>"
        val tune = tune(withPickup("$short<forward><duration>4</duration><voice>1</voice></forward>"))
        assertEquals(score(n(69, 2), s(4), *fourGs, pickup = Duration(6)).measures, tune.measures)
    }

    /**
     * A file of one to five measures under one of the metronome's beats, each of what a measure may hold at random: notes
     * and rests of four values, a note whose value is not the time it takes, a triplet's note, a cue, a `forward`, a
     * `backup`, a whole-bar rest of any length and a repeat sign; the first measure marked the pickup or not, the bars
     * full or not.
     */
    private fun randomFile(random: Random): String {
        val time = TimeSignature.entries.random(random)
        val values = listOf("16th" to 1, "eighth" to 2, "quarter" to 4, "half" to 8)
        fun pitch() = "<pitch><step>${"CDEFGAB".random(random)}</step><octave>${random.nextInt(4, 6)}</octave></pitch>"
        fun element(): String {
            val (type, duration) = values.random(random)
            val tail = "<voice>1</voice><type>$type</type>"
            return when (random.nextInt(12)) {
                0, 1 -> "<forward><duration>${random.nextInt(1, 9)}</duration><voice>1</voice></forward>"
                2 -> "<note><rest measure=\"yes\"/><duration>${random.nextInt(1, 21)}</duration><voice>1</voice></note>"
                3 -> "<note>${pitch()}<duration>$duration</duration>$tail<time-modification><actual-notes>3</actual-notes><normal-notes>2</normal-notes></time-modification></note>"
                4 -> "<note>${pitch()}<duration>${random.nextInt(1, 9)}</duration>$tail</note>" // a value that is not its time
                5 -> "<note><rest/><duration>$duration</duration>$tail</note>"
                6 -> "<note><cue/>${pitch()}<duration>$duration</duration>$tail</note>"
                7 -> if (random.nextInt(4) == 0) "<backup><duration>${random.nextInt(1, 5)}</duration></backup>" else ""
                else -> "<note>${pitch()}<duration>$duration</duration>$tail</note>"
            }
        }
        val measures = (0 until random.nextInt(1, 6)).joinToString("") { m ->
            val implicit = if (m == 0 && random.nextBoolean()) " implicit=\"yes\"" else ""
            val attributes = if (m > 0) "" else
                "<attributes><divisions>4</divisions><time><beats>${time.beatsPerBar}</beats><beat-type>${time.noteValue}</beat-type></time></attributes>"
            val repeat = if (random.nextInt(6) == 0) "<barline location=\"right\"><repeat direction=\"backward\"/></barline>" else ""
            val content = (0 until random.nextInt(0, 7)).joinToString("") { element() }
            "<measure number=\"$m\"$implicit>$attributes$content$repeat</measure>"
        }
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?><score-partwise version=\"4.0\"><part-list><score-part id=\"P1\">" +
            "<part-name>Flute</part-name></score-part></part-list><part id=\"P1\">$measures</part></score-partwise>"
    }

    /**
     * Whatever its measures hold, a file is read and checked in its time (the review of 2026-11-28, whose random files
     * found the pickup's silence written from past its bar's end, 40 in 16,700): none comes out unreadable, which is what
     * a rule tripped inside the reader looks like, and the check takes or refuses each.
     */
    @Test(timeout = 60_000)
    fun `random files are read and checked, and none is unreadable`() {
        val random = Random(28)
        repeat(5_000) { round ->
            val xml = randomFile(random)
            val reading = MusicXmlFile.read(stream(xml))
            assertTrue("file $round: $xml", reading is FileReading.Read)
            OpenedFile.check(reading)
        }
    }

    /** A first measure with nothing in it (only its attributes, M4) is not kept: the tune starts with its first notes. */
    @Test
    fun `an empty first measure is not kept`() {
        val xml = plain("", more = """<measure number="2">${quarter("G").repeat(4)}</measure>""")
        val read = MusicXmlFile.read(stream(xml)) as FileReading.Read
        assertEquals(1, read.score.measures.size)
        assertTrue(OpenedFile.check(read) is Opened.Tune)
        assertEquals(4, (OpenedFile.check(read) as Opened.Tune).score.measures.first().notes.size)
    }

    private val repeatBack = """<barline location="right"><repeat direction="backward"/></barline>"""

    private fun words(text: String) = "<direction><direction-type><words>$text</words></direction-type></direction>"

    /**
     * The empty first measure is not played either when a repeat goes back to the first bar (the review of 2026-11-30:
     * played again in the middle of the tune, it made the tune one the app cannot write).
     */
    @Test
    fun `an empty first measure is not played when a repeat goes back to the first bar`() {
        val more = """<measure number="2">${quarter("G").repeat(4)}$repeatBack</measure><measure number="3">${quarter("A").repeat(4)}</measure>"""
        val read = MusicXmlFile.read(stream(plain("", more = more))) as FileReading.Read
        assertEquals(List(8) { n(67, 4) } + List(4) { n(69, 4) }, read.score.line.items)
        assertEquals(listOf(16, 16, 16), read.score.measures.map { it.duration.sixteenths })
        assertTrue(OpenedFile.check(read) is Opened.Tune)
    }

    @Test
    fun `an empty first measure is not played when a D C goes back to the first bar`() {
        val more = """<measure number="2">${quarter("G").repeat(4)}${words("Fine")}</measure>""" +
            """<measure number="3">${quarter("A").repeat(4)}${words("D.C. al Fine")}</measure>"""
        val read = MusicXmlFile.read(stream(plain("", more = more))) as FileReading.Read
        assertEquals(List(4) { n(67, 4) } + List(4) { n(69, 4) } + List(4) { n(67, 4) }, read.score.line.items)
        assertTrue(OpenedFile.check(read) is Opened.Tune)
    }

    /** The pickup after an empty first measure is the tune's first bar: the bar before the repeat joins it, as with no empty measure before it. */
    @Test
    fun `the bar before a repeat joins the pickup after an empty first measure`() {
        val half = "<note><pitch><step>B</step><octave>4</octave></pitch><duration>8</duration><voice>1</voice><type>half</type></note>"
        val more = """<measure number="1">${quarter("D")}</measure><measure number="2">${quarter("G").repeat(3)}</measure>""" +
            """<measure number="3">$half$repeatBack</measure>"""
        val read = MusicXmlFile.read(stream(plain("", beats = 3, more = more))) as FileReading.Read
        assertEquals(listOf(4, 12, 12, 12, 8), read.score.measures.map { it.duration.sixteenths })
        assertEquals(Duration.QUARTER, read.score.pickup)
        assertTrue(OpenedFile.check(read) is Opened.Tune)
    }

    /** `implicit` on an empty first measure says nothing of the bar after it: that one, short and alone, is no pickup. */
    @Test
    fun `an empty first measure marked implicit makes no pickup of the bar after it`() {
        val xml = plain("", more = """<measure number="1">${quarter("G").repeat(2)}</measure>""")
            .replaceFirst("<measure number=\"1\">", "<measure number=\"0\" implicit=\"yes\">")
        assertEquals(Duration.ZERO, (MusicXmlFile.read(stream(xml)) as FileReading.Read).score.pickup)
    }

    // The speed (the review of 2026-11-30).

    private fun mark(unit: String, perMinute: Int) =
        "<direction><direction-type><metronome>$unit<per-minute>$perMinute</per-minute></metronome></direction-type></direction>"

    private fun speedOf(xml: String) = (MusicXmlFile.read(stream(xml)) as FileReading.Read).score.tempo

    /**
     * A speed marked in another note than the click (a dotted quarter in 6/8, a quarter in 2/2) is told in clicks: such a
     * mark was left out, and with no `sound` beside it the tune opened at 120.
     */
    @Test
    fun `a speed marked in another note than the click is told in clicks`() {
        val eighth = "<note><pitch><step>G</step><octave>4</octave></pitch><duration>2</duration><voice>1</voice><type>eighth</type></note>"
        val dottedQuarter = mark("<beat-unit>quarter</beat-unit><beat-unit-dot/>", 60)
        assertEquals(180, speedOf(plain(dottedQuarter + eighth.repeat(6), beats = 6, beatType = 8)))
        assertEquals(60, speedOf(plain(mark("<beat-unit>quarter</beat-unit>", 120) + quarter("G").repeat(4), beats = 2, beatType = 2)))
        assertEquals(100, speedOf(plain(mark("<beat-unit>quarter</beat-unit>", 100) + quarter("G").repeat(4))))
    }

    @Test
    fun `a speed marked in a note the app does not write is the sound's`() {
        val xml = plain(mark("<beat-unit>32nd</beat-unit>", 400) + "<sound tempo=\"90\"/>" + quarter("G").repeat(4))
        assertEquals(90, speedOf(xml))
    }

    // Slurs (the review of 2026-11-30): a file numbers its slurs, and the line holds one at a time.

    private fun marked(note: String, vararg slurs: Pair<String, Int>) = note.replace(
        "</note>",
        "<notations>${slurs.joinToString("") { (type, number) -> "<slur type=\"$type\" number=\"$number\"/>" }}</notations></note>",
    )

    private fun lineOf(xml: String) = (MusicXmlFile.read(stream(xml)) as FileReading.Read).score.line.items

    /** One slur inside another: the inner one's stop does not end the outer one, whose last note was then tongued. */
    @Test
    fun `a slur inside another does not end the outer one`() {
        val xml = plain(
            marked(quarter("A"), "start" to 1) + marked(quarter("B"), "start" to 2) +
                marked(quarter("C", 5), "stop" to 2) + marked(quarter("D", 5), "stop" to 1),
        )
        val joined = listOf(n(69, 4), n(71, 4, slurred = true), n(72, 4, slurred = true), n(74, 4, slurred = true))
        assertEquals(joined, lineOf(xml))
        assertEquals(joined, (OpenedFile.check(MusicXmlFile.read(stream(xml))) as Opened.Tune).score.line.items)
    }

    /** A rest ends a slur, as the app writes slurs: one begun after it is a slur though the file left another open over the rest. */
    @Test
    fun `a slur begun after a rest is a slur though one was left open over the rest`() {
        val rest = "<note><rest/><duration>4</duration><voice>1</voice><type>quarter</type></note>"
        val xml = plain(marked(quarter("A"), "start" to 1) + rest + marked(quarter("B"), "start" to 2) + marked(quarter("C", 5), "stop" to 2))
        assertEquals(listOf(n(69, 4), s(4), n(71, 4), n(72, 4, slurred = true)), lineOf(xml))
    }

    /** A slur that ends on the note the next one begins on, whichever the file writes first: the notes after it are joined too. */
    @Test
    fun `a slur that ends where the next begins goes on`() {
        val xml = plain(
            marked(quarter("A"), "start" to 1) + marked(quarter("B"), "start" to 1, "stop" to 1) +
                marked(quarter("C", 5), "stop" to 1) + quarter("D", 5),
        )
        assertEquals(listOf(n(69, 4), n(71, 4, slurred = true), n(72, 4, slurred = true), n(74, 4)), lineOf(xml))
    }

    // Slurs over a repeat (the review of 2026-12-22): a slur is read in the order the bars are played, not the file's.

    private val repeatFrom = """<barline location="left"><repeat direction="forward"/></barline>"""
    private val firstEnding = """<barline location="left"><ending number="1" type="start"/></barline>"""
    private val firstEndingBack = """<barline location="right"><ending number="1" type="stop"/><repeat direction="backward"/></barline>"""
    private val secondEnding = """<barline location="left"><ending number="2" type="start"/></barline>"""
    private val secondEndingEnd = """<barline location="right"><ending number="2" type="discontinue"/></barline>"""

    /** A measure after the first: [left], a bar line that opens it, its [notes] and [right], the one that closes it. */
    private fun bar(number: Int, notes: String, left: String = "", right: String = "") = """<measure number="$number">$left$notes$right</measure>"""

    /** The line as the reader gives it and as the check takes it: the same notes joined. */
    private fun assertJoined(expected: List<Int>, slurred: Set<Int>, xml: String) {
        val line = expected.mapIndexed { i, midi -> n(midi, 4, slurred = i in slurred) }
        assertEquals(line, lineOf(xml))
        assertEquals(line, (OpenedFile.check(MusicXmlFile.read(stream(xml))) as Opened.Tune).score.line.items)
    }

    /**
     * C D(, | 1. E) F :| 2. G A | B C: the second time the bar before the endings is followed by the second ending, which
     * writes no stop, so the slur ends with the bar. Read in the file's order it stayed open from the second D to the
     * tune's end.
     */
    @Test
    fun `a slur into a first ending is none the second time`() {
        val xml = plain(
            repeatFrom + quarter("C") + marked(quarter("D"), "start" to 1),
            beats = 2,
            more = bar(2, marked(quarter("E"), "stop" to 1) + quarter("F"), left = firstEnding, right = firstEndingBack) +
                bar(3, quarter("G") + quarter("A"), left = secondEnding, right = secondEndingEnd) +
                bar(4, quarter("B") + quarter("C", 5)),
        )
        assertJoined(listOf(60, 62, 64, 65, 60, 62, 67, 69, 71, 72), slurred = setOf(2), xml)
    }

    /** The second ending writes the slur's stop too: the slur goes into each ending and ends there. */
    @Test
    fun `a slur into both endings ends in each`() {
        val xml = plain(
            repeatFrom + quarter("C") + marked(quarter("D"), "start" to 1),
            beats = 2,
            more = bar(2, marked(quarter("E"), "stop" to 1) + quarter("F"), left = firstEnding, right = firstEndingBack) +
                bar(3, marked(quarter("G"), "stop" to 1) + quarter("A"), left = secondEnding, right = secondEndingEnd) +
                bar(4, quarter("B") + quarter("C", 5)),
        )
        assertJoined(listOf(60, 62, 64, 65, 60, 62, 67, 69, 71, 72), slurred = setOf(2, 6), xml)
    }

    /** The second ending stops the slur on its second note: it runs that far. */
    @Test
    fun `a slur into a second ending ends where that ending stops it`() {
        val xml = plain(
            repeatFrom + quarter("C") + marked(quarter("D"), "start" to 1),
            beats = 2,
            more = bar(2, marked(quarter("E"), "stop" to 1) + quarter("F"), left = firstEnding, right = firstEndingBack) +
                bar(3, quarter("G") + marked(quarter("A"), "stop" to 1), left = secondEnding, right = secondEndingEnd) +
                bar(4, quarter("B") + quarter("C", 5)),
        )
        assertJoined(listOf(60, 62, 64, 65, 60, 62, 67, 69, 71, 72), slurred = setOf(2, 6, 7), xml)
    }

    /** |: C D | E F( :| G) A: the slur goes on into the bar after the repeat, so only the last time through. */
    @Test
    fun `a slur over a repeat's end is none on the way back`() {
        val xml = plain(
            repeatFrom + quarter("C") + quarter("D"),
            beats = 2,
            more = bar(2, quarter("E") + marked(quarter("F"), "start" to 1), right = repeatBack) +
                bar(3, marked(quarter("G"), "stop" to 1) + quarter("A")),
        )
        assertJoined(listOf(60, 62, 64, 65, 60, 62, 64, 65, 67, 69), slurred = setOf(8), xml)
    }

    /** |: C D | E( F :| G) A: on the way back the slur ends on the repeat's last note, and the last time it runs on. */
    @Test
    fun `a slur open at a repeat's end ends on its last note on the way back`() {
        val xml = plain(
            repeatFrom + quarter("C") + quarter("D"),
            beats = 2,
            more = bar(2, marked(quarter("E"), "start" to 1) + quarter("F"), right = repeatBack) +
                bar(3, marked(quarter("G"), "stop" to 1) + quarter("A")),
        )
        assertJoined(listOf(60, 62, 64, 65, 60, 62, 64, 65, 67, 69), slurred = setOf(3, 7, 8), xml)
    }

    /** The slur's start stands on a chord's lower note (the line keeps the chord's highest, with the slurs of all its notes). */
    @Test
    fun `a slur from a chord over a repeat's end is none on the way back`() {
        val chord = marked(quarter("A").replace("<pitch>", "<chord/><pitch>"), "start" to 1)
        val xml = plain(
            repeatFrom + quarter("C") + quarter("D"),
            beats = 2,
            more = bar(2, quarter("E") + quarter("F") + chord, right = repeatBack) +
                bar(3, marked(quarter("G"), "stop" to 1) + quarter("B")),
        )
        assertJoined(listOf(60, 62, 64, 69, 60, 62, 64, 69, 67, 71), slurred = setOf(8), xml)
    }

    @Test
    fun `numbers out of any staff's reach are a gap`() {
        val octave = plain(quarter("G").replace("<octave>4</octave>", "<octave>99999</octave>"))
        val alter = plain(quarter("G").replace("<octave>4</octave>", "<alter>1000</alter><octave>4</octave>"))
        assertTrue(Gap.VALUE in (MusicXmlFile.read(stream(octave)) as FileReading.Read).gaps)
        assertTrue(Gap.VALUE in (MusicXmlFile.read(stream(alter)) as FileReading.Read).gaps)
    }

    @Test
    fun `the app's own file reads with its line, its bars, its key and its pickup`() {
        val random = Random(31)
        repeat(200) { round ->
            val time = TimeSignature.entries[round % TimeSignature.entries.size]
            val s = randomScore(random, time, randomKey(random), randomPickup(random, time))
            val read = MusicXmlFile.read(stream(MusicXmlWriter.write(s))) as FileReading.Read
            assertEquals("$s", s.line.items, read.score.line.items)
            assertEquals("$s", s.measures.map { m -> m.notes.map { it.value } }, read.score.measures.map { m -> m.notes.map { it.value } })
            assertEquals("$s", listOf(s.time, s.tempo, s.key, s.pickup), listOf(read.score.time, read.score.tempo, read.score.key, read.score.pickup))
            assertEquals("$s", emptySet<Gap>(), read.gaps)
        }
    }

    // The check over what the reader made (stage 2, Task 9).

    /** Each fixture's outcome: taken (null), or the reason the spec's table gives. */
    @Test
    fun `every fixture gets the reason the table gives`() {
        val expected = mapOf(
            "musescore-style" to null, "divisions-480" to null, "whole-bar-rest" to null, "chord" to null, "forward" to null,
            "pickup" to null, "repeat" to null, "endings" to null, "dc-al-fine" to null, "pickup-repeat" to null, "long-ending" to null, "three-endings" to null,
            "triplet" to Refusal.NOT_WRITTEN_YET, "thirty-second" to Refusal.NOT_WRITTEN_YET, "six-four" to Refusal.NOT_WRITTEN_YET,
            "beat-change" to Refusal.NOT_WRITTEN_YET, "key-change" to Refusal.NOT_WRITTEN_YET, "segno" to Refusal.NOT_WRITTEN_YET,
            "timewise" to Refusal.NOT_A_TUNE,
        )
        for ((name, reason) in expected) {
            val opened = OpenedFile.check(fixture(name))
            assertEquals(name, reason, (opened as? Opened.Refused)?.reason)
            if (reason == null) assertTrue(name, opened is Opened.Tune)
        }
    }

    @Test
    fun `the app's own file is taken as itself`() {
        val random = Random(61)
        var taken = 0
        while (taken < 200) {
            val time = TimeSignature.entries[random.nextInt(TimeSignature.entries.size)]
            val s = randomScore(random, time, randomKey(random), randomPickup(random, time))
            if (s.line.items.none { it is Sounding }) continue // nothing that sounds: not a tune
            assertEquals("$s", Opened.Tune(s), OpenedFile.check(MusicXmlFile.read(stream(MusicXmlWriter.write(s)))))
            taken++
        }
    }
}
