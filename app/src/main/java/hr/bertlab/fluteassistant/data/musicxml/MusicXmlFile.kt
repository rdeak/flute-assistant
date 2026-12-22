// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.data.musicxml

import hr.bertlab.fluteassistant.domain.engrave.Engraver
import hr.bertlab.fluteassistant.domain.flute.FileReading
import hr.bertlab.fluteassistant.domain.flute.Gap
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.Measure
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Repeats
import hr.bertlab.fluteassistant.domain.score.Score
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.nio.charset.Charset
import java.util.IdentityHashMap
import java.util.zip.ZipInputStream

/**
 * An opened file read into one line of music (since stage 2, spec `2026-11-26-musicxml-tunes-in-design.md`, "Reading and
 * the check"), for the check (`OpenedFile.check`) to judge: plain XML or an `.mxl` (a zip, its first bytes say), within
 * the size limits, with no entity but XML's own; the bytes as they come, so the parser reads a byte-order mark and the
 * declared encoding itself; [MusicXmlParser]'s line, kept as the file wrote its bars (not made regular), with
 * what it could not hold as gaps. A file's own signs and beams come along as read and are not kept in a tune: the app
 * writes its own over them (`Engraver.adopt`). An empty bar at either end is left out, and not played when a repeat
 * comes back to it; the file's key signature is kept
 * whatever it is, and its speed as the file says it. Its repeats, endings and D.C. al Fine are written out in full
 * ([Repeats]). Nothing of a file but its notes, bars, signs that send the player elsewhere, beat, key, pickup and speed
 * is read.
 */
object MusicXmlFile {
    /** The most bytes read of a file, and of the score inflated from an `.mxl`: a real flute tune is far under it. */
    const val MAX_BYTES = 4 * 1024 * 1024

    /** The most bytes of an `.mxl`'s `META-INF/container.xml`. */
    const val MAX_CONTAINER_BYTES = 64 * 1024

    /** The most bytes inflated from all of an `.mxl`'s entries together, the ones skipped too. */
    const val MAX_INFLATED_BYTES = 16 * 1024 * 1024

    /**
     * The most written notes kept, of the file (reading stops there) and of the tune once its repeats are written out
     * (the bars past it are not kept), `Gap.LONG` either way: far over the 200 steps a book holds.
     */
    const val MAX_NOTES = 2_000

    /** The most entries of an `.mxl` looked at. */
    private const val MAX_ENTRIES = 64

    /** A zip's first bytes, `PK\u0003\u0004`: an `.mxl`. */
    private val ZIP = byteArrayOf(0x50, 0x4B, 0x03, 0x04)

    /** XML's own entities: any other one a file uses makes it unreadable. */
    private val OWN_ENTITIES = setOf("amp", "lt", "gt", "apos", "quot")

    /** An entity reference as XML writes one: `&name;` or a character reference `&#233;`, `&#xE9;`. */
    private val ENTITY = Regex("&([A-Za-z_:#][^;\\s&<]*);")

    /**
     * Never throws; reads at most [MAX_BYTES] of [stream], which it does not close. The first bytes decide what it is, an
     * `.mxl` (a zip) or plain XML, never a name or a type. Nothing is written to storage.
     */
    fun read(stream: InputStream): FileReading = try {
        val bytes = Counted(stream, MAX_BYTES.toLong()).readBytes()
        val xml = if (bytes.size >= ZIP.size && bytes.copyOf(ZIP.size).contentEquals(ZIP)) scoreOf(bytes) else bytes
        if (xml == null || usesForeignEntities(xml)) FileReading.Unreadable else readXml(xml)
    } catch (e: Exception) {
        FileReading.Unreadable // whatever the parser, the zip or the stream trips on, the size limits too
    }

    /**
     * The score in an `.mxl`'s [zip]: the entry `META-INF/container.xml` names (its first `rootfile`), else the first
     * entry ending in `.musicxml` or `.xml` outside `META-INF`; null with none. At most [MAX_ENTRIES] entries are looked
     * at, and every byte inflated is counted, a skipped entry's too: past [MAX_INFLATED_BYTES], a container past
     * [MAX_CONTAINER_BYTES] or a score past [MAX_BYTES] it throws.
     */
    private fun scoreOf(zip: ByteArray): ByteArray? {
        var inflated = 0L
        var named: String? = null
        val scores = linkedMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(zip)).use { entries ->
            repeat(MAX_ENTRIES) {
                val entry = entries.nextEntry ?: return@use
                val name = entry.name
                val keep = when {
                    name == "META-INF/container.xml" -> MAX_CONTAINER_BYTES
                    !name.startsWith("META-INF/") && (name.endsWith(".musicxml") || name.endsWith(".xml")) -> MAX_BYTES
                    else -> 0
                }
                val bytes = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    val read = entries.read(buffer)
                    if (read < 0) break
                    inflated += read
                    if (inflated > MAX_INFLATED_BYTES) throw IOException("more than $MAX_INFLATED_BYTES bytes inflated")
                    if (keep > 0) {
                        if (bytes.size() + read > keep) throw IOException("$name is more than $keep bytes")
                        bytes.write(buffer, 0, read)
                    }
                }
                when {
                    name == "META-INF/container.xml" -> named = rootfileOf(bytes.toByteArray())
                    keep > 0 -> scores[name] = bytes.toByteArray()
                }
            }
        }
        return named?.let { scores[it] } ?: scores.values.firstOrNull()
    }

    /** The first `rootfile`'s `full-path` in a container's [bytes]. */
    private fun rootfileOf(bytes: ByteArray): String? {
        val parser = MusicXmlParser.newParser().apply { setInput(ByteArrayInputStream(bytes), null) }
        MusicXmlParser.walk(parser, onStart = { if (parser.name == "rootfile") return parser.getAttributeValue(null, "full-path") })
        return null
    }

    /**
     * Whether [xml] declares an entity or uses one but XML's own five and character references (spec, "Hostile and huge
     * files"): Android's parser reads an unknown entity as nothing when a DOCTYPE names a DTD, so the reader looks
     * itself. The bytes are read as text in the encoding their first bytes show ([scanCharset]), which is enough to find
     * `&`, `;` and a name.
     */
    internal fun usesForeignEntities(xml: ByteArray): Boolean {
        val text = String(xml, scanCharset(xml))
        return "<!ENTITY" in text || ENTITY.findAll(text).any { it.groupValues[1] !in OWN_ENTITIES && !it.groupValues[1].startsWith("#") }
    }

    /**
     * The encoding to scan [xml] in, from its first bytes as the parser finds it (XML's own detection): UTF-32 or UTF-16,
     * either way round, by a byte-order mark or by the zeros beside the opening `<`; else one byte a letter, which is
     * enough to find `&`, `;` and a name in UTF-8 and the ASCII encodings.
     */
    private fun scanCharset(xml: ByteArray): Charset {
        fun at(i: Int) = if (i < xml.size) xml[i].toInt() and 0xFF else -1
        return when {
            (at(0) == 0 && at(1) == 0 && at(2) == 0xFE && at(3) == 0xFF) || (at(0) == 0 && at(1) == 0 && at(2) == 0 && at(3) == 0x3C) -> charset("UTF-32BE")
            (at(0) == 0xFF && at(1) == 0xFE && at(2) == 0 && at(3) == 0) || (at(0) == 0x3C && at(1) == 0 && at(2) == 0 && at(3) == 0) -> charset("UTF-32LE")
            (at(0) == 0xFE && at(1) == 0xFF) || (at(0) == 0 && at(1) == 0x3C) -> Charsets.UTF_16BE
            (at(0) == 0xFF && at(1) == 0xFE) || (at(0) == 0x3C && at(1) == 0) -> Charsets.UTF_16LE
            else -> Charsets.ISO_8859_1
        }
    }

    private fun readXml(xml: ByteArray): FileReading {
        fun parser() = MusicXmlParser.newParser().apply { setInput(ByteArrayInputStream(xml), null) }
        // A piano never makes a file refused (spec `2026-12-08-flute-piano-design.md`, "From a file"): whatever its
        // reading trips on, the flute's tune is read as it would be with none.
        val roles = try {
            MusicXmlParts.roles(parser())
        } catch (e: Exception) {
            Roles.FLUTE_ALONE
        }
        val read = MusicXmlParser.parse(parser(), MAX_NOTES, roles.flute)
        if (read.root != "score-partwise" || read.parts == 0) return FileReading.Unreadable
        val piano = if (roles.piano.isEmpty()) {
            emptyList()
        } else {
            try {
                PianoParser.bars(parser(), roles)
            } catch (e: Exception) {
                emptyList()
            }
        }
        val time = read.time ?: TimeSignature.FOUR_FOUR
        val bar = Engraver.bar(time)
        val gaps = read.gaps.toMutableSet()
        // Repeats, endings and D.C. al Fine written out in full; a jump is not written yet, and the file is read straight.
        val order = Repeats.order(read.signs)
        val walked = when {
            order == null -> read.measures.indices.toList().also { gaps += Gap.JUMP }
            order.size > Repeats.MAX_BARS -> order.take(Repeats.MAX_BARS).also { gaps += Gap.LONG }
            else -> order
        }
        // A bar where the flute has nothing and the piano plays is the flute's rest, as long as the piano's bar and at
        // most a bar; written as the parser writes a silence, so that it is written again where it stands.
        val silences = IdentityHashMap(read.silences)
        val measures = read.measures.mapIndexed { at, measure ->
            val length = minOf((piano.getOrNull(at)?.length ?: PianoTime.ZERO).durationNearest(), bar)
            if (measure.notes.isNotEmpty() || length == Duration.ZERO) {
                measure
            } else {
                val (silent, made) = MusicXmlParser.silent(length, time)
                silences[silent] = made
                silent
            }
        }
        // Empty bars at the file's two ends hold nothing of the tune (a first measure of only its attributes, say):
        // never played, however often a repeat or a D.C. comes back to one (the review of 2026-11-30: played again in
        // the middle, it made the tune one the app cannot write, and stood between the bar before a repeat and the
        // pickup it joins). The walk above still reads their signs. Beside a piano a bar is empty only when both parts are.
        fun heard(at: Int) = read.measures[at].notes.isNotEmpty() || piano.getOrNull(at)?.notes.orEmpty().isNotEmpty()
        val tune = (read.measures.indices.firstOrNull(::heard) ?: -1)..(read.measures.indices.lastOrNull(::heard) ?: -1)
        val played = walked.filter { it in tune }
        // The notes' limit holds for the tune as it is played, not only for what the file holds (the review of
        // 2026-11-28): a bar of 1,999 notes played a thousand times is two million for the check to build. The bars
        // past the limit are not kept.
        var notes = 0
        val keptAt = played.takeWhile { at ->
            notes += measures[at].notes.size
            notes <= MAX_NOTES
        }
        if (keptAt.size < played.size) gaps += Gap.LONG
        // A slur is read in the order the bars are played, which is the file's only with no repeat (`Slurs.asPlayed`); a
        // measure whose slurs came out otherwise is another measure, and the parser's silences in it go with it.
        val written = keptAt.map { measures[it] }
        val kept = Slurs.asPlayed(keptAt, written, read.slurs)
        kept.forEachIndexed { at, measure -> if (measure !== written[at]) silences[written[at]]?.let { silences[measure] = it } }
        // Where a measure stands in its bar is known only once the tune is laid out, a pickup at its bar's end and a
        // measure joined to the one before it where that one ends: the silences the parser itself wrote into one (a
        // whole-bar rest, a `forward`) are written again from there (`Parsed.silences`, by the measure itself).
        fun placed(measure: Measure, startAt: Duration) = silences[measure]?.let { MusicXmlParser.placed(measure, it, startAt, time) } ?: measure
        // Nor is an empty bar kept at either end of what is played (one inside the file, where the walk or the limit ends).
        val laid = Repeats.laidOut(kept, bar, ::placed).dropLastWhile { it.notes.isEmpty() }
        val trimmed = laid.dropWhile { it.notes.isEmpty() }
        // `implicit` is said of the file's first measure: it is the tune's first only when none before it was left out.
        val pickup = MusicXmlParser.pickupOf(trimmed, read.firstImplicit && tune.first == 0 && trimmed.size == laid.size, bar)
        val laidMeasures = if (pickup > Duration.ZERO && pickup < bar) listOf(placed(trimmed[0], bar - pickup)) + trimmed.drop(1) else trimmed
        // The piano's bars are played as the flute's are, each where the flute's begins (an empty bar left out at an
        // end takes no time); the speed is the flute's part's, else the first part's (MuseScore marks it over the top
        // staff only, and a piano is often there).
        var at = PianoTime.ZERO
        val pianoPart = if (piano.isEmpty()) {
            PianoPart.EMPTY
        } else {
            PianoParser.part(
                keptAt.map { index ->
                    val length = PianoTime.of(measures[index].duration)
                    (at to (piano.getOrNull(index) ?: PianoBar.EMPTY).within(length)).also { at += length }
                },
            ).takeIf { it.hasNotes } ?: PianoPart.EMPTY // a piano that plays nothing is none
        }
        val tempo = read.tempo ?: if (roles.flute == 0) null else firstTempo(::parser)
        val score = Score(time, tempo ?: MetronomeConfig.DEFAULT_BPM, laidMeasures, KeySignature(read.fifths ?: 0), pickup, pianoPart)
        return FileReading.Read(score, gaps)
    }

    /** The first part's speed, of a file whose flute is another part; none when it has none or cannot be read. */
    private fun firstTempo(parser: () -> XmlPullParser): Int? = try {
        MusicXmlParser.parse(parser(), MAX_NOTES).tempo
    } catch (e: Exception) {
        null
    }

    /** [input], counting the bytes taken from it ([count]) and refusing to give more than [max]: past them a read throws. */
    internal class Counted(input: InputStream, private val max: Long = Long.MAX_VALUE) : FilterInputStream(input) {
        var count = 0L
            private set

        override fun read(): Int = super.read().also { if (it >= 0) counted(1) }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int = super.read(buffer, offset, length).also { if (it > 0) counted(it.toLong()) }

        override fun skip(n: Long): Long = super.skip(n).also { counted(it) }

        private fun counted(bytes: Long) {
            count += bytes
            if (count > max) throw IOException("more than $max bytes")
        }
    }
}
