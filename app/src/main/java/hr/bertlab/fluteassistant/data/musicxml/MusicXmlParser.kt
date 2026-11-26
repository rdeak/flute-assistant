// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.data.musicxml

import hr.bertlab.fluteassistant.domain.engrave.Engraver
import hr.bertlab.fluteassistant.domain.flute.Gap
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.BarSigns
import hr.bertlab.fluteassistant.domain.score.BeamValue
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Letter
import hr.bertlab.fluteassistant.domain.score.Measure
import hr.bertlab.fluteassistant.domain.score.Note
import hr.bertlab.fluteassistant.domain.score.NoteValue
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Pitched
import hr.bertlab.fluteassistant.domain.score.Repeats
import hr.bertlab.fluteassistant.domain.score.Rest
import hr.bertlab.fluteassistant.domain.tuner.Accidental
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import org.xmlpull.v1.XmlPullParserFactory
import kotlin.math.roundToInt

/**
 * What one pass over a MusicXML text found (since stage 2, spec `2026-11-26-musicxml-tunes-in-design.md`, "Reading and
 * the check"): the [root] element's name, how many [parts], the line's [measures] as the file wrote them (in the file's
 * order), the first [time] signature (null when there is none or the metronome has not that one), the first key
 * signature's [fifths], whether the first measure is marked `implicit`, the file's [tempo] in clicks a minute (null with
 * none) and what the line could not hold ([gaps]). The books' reader ([MusicXmlReader]) and an opened file's
 * ([MusicXmlFile]) both read through it and make of it what each needs.
 */
internal class Parsed(
    val root: String?,
    val parts: Int,
    val measures: List<Measure>,
    /** Each measure's signs that send the player elsewhere, one a measure (since Task 7: repeats are walked by the caller). */
    val signs: List<BarSigns>,
    val time: TimeSignature?,
    val fifths: Int?,
    val firstImplicit: Boolean,
    val tempo: Int?,
    val gaps: Set<Gap>,
)

/**
 * Reads one line of music out of a MusicXML text, with Android's own pull parser (on the JVM, kxml2, the same parser):
 * namespaces off, a DOCTYPE read past and nothing fetched. The line is the first `part`'s first staff (`staff` absent or
 * 1) and the first voice met there; `backup` and `forward` move a cursor through the bar, so another voice never lands
 * in the line, and time the line's voice leaves empty before its next note (a `forward`, a cue note left out) is a
 * silence written as the app writes rests. Of notes joined by `chord` the highest is kept; grace and cue notes are left
 * out. A note's value is its `type` and dots, or with no type its `duration` over the `divisions` in force; a whole-bar
 * rest is a silence as long as the bar. A value none of the eight, a `time-modification`, an octave outside 0..9 or an
 * `alter` outside −2..2 is [Gap.VALUE] and that note is not kept; a time the metronome has not, or a later one that
 * differs, [Gap.BEAT]; a later key that differs, [Gap.KEY]; more than [MusicXmlParser.parse]'s `maxNotes` kept, [Gap.LONG]
 * and reading stops. Kept of a note's marks: ties, slurs (any number), breath marks, signs and beams. Each measure's
 * [BarSigns]: `repeat` and `ending` in its bar lines (an ending runs on until its stop), D.C. and Fine from `sound` or
 * from `words` that say so, and a jump from D.S., a segno or a coda in either. Every other element is read past, and no
 * word of the file is kept.
 */
internal object MusicXmlParser {
    /**
     * The deepest an element may stand: a MusicXML file's stand about ten deep. The parser grows its stack a few places at
     * a time, so a file nested half a million deep would cost it minutes; past this the reader stops (since stage 2).
     */
    const val MAX_DEPTH = 64

    /** A pull parser that reads past a DOCTYPE and fetches nothing. */
    fun newParser(): XmlPullParser = XmlPullParserFactory.newInstance().apply {
        isNamespaceAware = false
        isValidating = false
    }.newPullParser()

    /** One pass over [parser]'s input, which it must have; throws whatever the parser throws. */
    fun parse(parser: XmlPullParser, maxNotes: Int = Int.MAX_VALUE): Parsed = Walk(parser, maxNotes).run()

    /**
     * The pickup of a tune whose bars are [measures] in bars [bar] long (since stage 2): the first measure's length when it
     * is marked `implicit` ([firstImplicit]), or when it is shorter than a bar and another follows it; else none.
     */
    fun pickupOf(measures: List<Measure>, firstImplicit: Boolean, bar: Duration): Duration {
        val first = measures.firstOrNull() ?: return Duration.ZERO
        return if (firstImplicit || (first.duration < bar && measures.size > 1)) first.duration else Duration.ZERO
    }

    /** A number, or none for text that is not one or is not finite (`NaN`, `INF`). */
    fun String.number(): Double? = trim().toDoubleOrNull()?.takeIf { it.isFinite() }

    /** Calls [action] at the start of every element inside [name], the parser standing on [name]'s start, until its end. */
    inline fun forEachChild(parser: XmlPullParser, name: String, action: () -> Unit) {
        val depth = parser.depth
        while (true) {
            when (parser.next()) {
                XmlPullParser.END_DOCUMENT -> return
                XmlPullParser.END_TAG -> if (parser.depth == depth && parser.name == name) return
                XmlPullParser.START_TAG -> {
                    checkDepth(parser)
                    action()
                }
            }
        }
    }

    /** Throws when [parser] stands deeper than [MAX_DEPTH]. */
    fun checkDepth(parser: XmlPullParser) {
        if (parser.depth > MAX_DEPTH) throw XmlPullParserException("nested more than $MAX_DEPTH deep")
    }
}

/** A `metronome` mark: its beat unit, whether that is dotted, and the clicks a minute. */
private class Metronome(val beatUnit: String, val dotted: Boolean, val perMinute: Int?)

/** One `note` element as written, before it is placed in the line. */
private class RawNote(
    val chord: Boolean,
    val grace: Boolean,
    val cue: Boolean,
    val rest: Boolean,
    val measureRest: Boolean,
    val letter: Letter?,
    val alter: String?,
    val octave: String?,
    val duration: Long?,
    val type: String?,
    val dots: Int,
    val timeModification: Boolean,
    val staff: Int?,
    val voice: String,
    val tieStart: Boolean,
    val tieStop: Boolean,
    val slurStart: Boolean,
    val slurStop: Boolean,
    val breath: Boolean,
    val accidental: Accidental?,
    val beams: List<BeamValue>,
)

/** One pass's state: see [MusicXmlParser]. Times are counted in the file's own divisions until they are written. */
private class Walk(private val parser: XmlPullParser, private val maxNotes: Int) {
    private var root: String? = null
    private var parts = 0
    private var inPart = false
    private val measures = mutableListOf<Measure>()
    private val signs = mutableListOf<BarSigns>()
    private var notes: MutableList<Note>? = null // the measure being read
    private var bar = BarSigns() // its signs so far
    private var openEnding: Set<Int>? = null // the ending a measure is in until its stop
    private var time: TimeSignature? = null
    private var timeSeen = false
    private var fifths: Int? = null
    private var fifthsSeen = false
    private var firstImplicit = false
    private var metronome: Metronome? = null
    private var soundTempo: Double? = null
    private val gaps = mutableSetOf<Gap>()
    private var divisions = 1L
    private var cursor = 0L // where the next note begins, from the measure's start
    private var lineEnd = 0L // where the line's last note ends
    private var lastStart = 0L // where the last note that was not a chord's began: a chord's notes begin there too
    private var lineVoice: String? = null
    private var voiceKnown = false
    private var anchor: Int? = null // the line note a following chord's notes stand on, its index in [notes]
    private var kept = 0
    private var stopped = false

    fun run(): Parsed {
        while (!stopped && parser.next() != XmlPullParser.END_DOCUMENT) {
            when (parser.eventType) {
                XmlPullParser.START_TAG -> {
                    MusicXmlParser.checkDepth(parser)
                    start()
                }
                XmlPullParser.END_TAG -> end()
            }
        }
        if (stopped) notes?.let { ended(it) }
        if (time == null) gaps += Gap.BEAT
        return Parsed(root, parts, measures, signs, time, fifths, firstImplicit, tempo(), gaps)
    }

    private fun start() {
        if (root == null) root = parser.name
        when {
            parser.name == "part" -> inPart = ++parts == 1
            !inPart -> Unit
            parser.name == "measure" -> {
                // Past the most bars a tune is played through, reading stops (the final review of stage 2): no file
                // holds the walk of its repeats, or memory, with hundreds of thousands of empty measures.
                if (measures.size > Repeats.MAX_BARS) {
                    gaps += Gap.LONG
                    stopped = true
                    return
                }
                if (measures.isEmpty() && notes == null) firstImplicit = parser.getAttributeValue(null, "implicit") == "yes"
                notes = mutableListOf()
                bar = BarSigns(endings = openEnding.orEmpty())
                cursor = 0L
                lineEnd = 0L
                lastStart = 0L
                anchor = null
            }
            parser.name == "attributes" -> readAttributes()
            parser.name == "note" -> place(readNote())
            parser.name == "backup" -> cursor -= readDuration("backup").first
            parser.name == "forward" -> forward()
            parser.name == "metronome" && metronome == null -> metronome = readMetronome()
            parser.name == "sound" -> sound()
            parser.name == "repeat" -> repeat()
            parser.name == "ending" -> ending()
            parser.name == "segno" || parser.name == "coda" -> bar = bar.copy(jump = true)
            parser.name == "words" -> words(parser.nextText())
        }
    }

    /** A `sound`: the first speed, and D.C., Fine and the jumps it plays. */
    private fun sound() {
        if (soundTempo == null) soundTempo = with(MusicXmlParser) { parser.getAttributeValue(null, "tempo")?.number() }
        fun has(name: String) = parser.getAttributeValue(null, name) != null
        if (parser.getAttributeValue(null, "dacapo") == "yes") bar = bar.copy(daCapo = true)
        if (has("fine")) bar = bar.copy(fine = true)
        if (has("dalsegno") || has("segno") || has("coda") || has("tocoda")) bar = bar.copy(jump = true)
    }

    /** A bar line's `repeat`: a start, or an end played as often as `times` says (twice with none). */
    private fun repeat() = when (parser.getAttributeValue(null, "direction")) {
        "forward" -> bar = bar.copy(repeatStart = true)
        "backward" -> bar = bar.copy(repeatEnd = (parser.getAttributeValue(null, "times")?.trim()?.toIntOrNull() ?: 2).coerceAtLeast(1))
        else -> Unit
    }

    /** A bar line's `ending`: its numbers (`1`, `1, 2`) start an ending this measure is in, and one that stops ends with it. */
    private fun ending() {
        val numbers = parser.getAttributeValue(null, "number").orEmpty().split(',', ' ')
            .mapNotNull { it.trim().toIntOrNull()?.takeIf { number -> number in 1..MAX_ENDING } }.toSet()
        bar = bar.copy(endings = bar.endings + numbers)
        openEnding = if (parser.getAttributeValue(null, "type") == "start") numbers else null
    }

    /** Words that say D.C. or Fine, or a jump (D.S., Coda); the words themselves are not kept. */
    private fun words(text: String) {
        val said = text.trim().lowercase()
        when {
            said.startsWith("d.s") || said.startsWith("dal segno") || "coda" in said -> bar = bar.copy(jump = true)
            said.startsWith("d.c") || said.startsWith("da capo") -> bar = bar.copy(daCapo = true)
            said == "fine" -> bar = bar.copy(fine = true)
        }
    }

    private fun end() {
        when {
            !inPart -> Unit
            parser.name == "measure" -> {
                notes?.let { ended(it) }
                notes = null
            }
            parser.name == "part" -> inPart = false
        }
    }

    /** The speed in clicks a minute: the `metronome` mark when its beat unit is the time's click, else `sound tempo` (quarters a minute). */
    private fun tempo(): Int? {
        val beat = time ?: TimeSignature.FOUR_FOUR
        return metronome?.takeIf { it.beatUnit == MusicXmlNames.beatUnit(beat.noteValue) && !it.dotted }?.perMinute
            ?: soundTempo?.let { (it * beat.noteValue / 4).roundToInt() }
    }

    private fun readAttributes() = MusicXmlParser.forEachChild(parser, "attributes") {
        when (parser.name) {
            "divisions" -> with(MusicXmlParser) { parser.nextText().number() }?.toLong()?.takeIf { it > 0 }?.let { divisions = it }
            "fifths" -> {
                val read = parser.nextText().trim().toIntOrNull()
                if (!fifthsSeen) {
                    fifths = read
                    fifthsSeen = true
                } else if (read != fifths) {
                    gaps += Gap.KEY
                }
            }
            "time" -> {
                val read = readTime()
                if (!timeSeen) {
                    time = read
                    timeSeen = true
                } else if (read != time) {
                    gaps += Gap.BEAT
                }
            }
        }
    }

    /** The time signature in `time`, or null when the metronome has none like it. */
    private fun readTime(): TimeSignature? {
        var beats: Int? = null
        var beatType: Int? = null
        MusicXmlParser.forEachChild(parser, "time") {
            when (parser.name) {
                "beats" -> beats = parser.nextText().trim().toIntOrNull()
                "beat-type" -> beatType = parser.nextText().trim().toIntOrNull()
            }
        }
        return TimeSignature.entries.firstOrNull { it.beatsPerBar == beats && it.noteValue == beatType }
    }

    private fun readMetronome(): Metronome {
        var unit = ""
        var dotted = false
        var perMinute: Int? = null
        MusicXmlParser.forEachChild(parser, "metronome") {
            when (parser.name) {
                "beat-unit" -> unit = parser.nextText().trim()
                "beat-unit-dot" -> dotted = true
                "per-minute" -> perMinute = with(MusicXmlParser) { parser.nextText().number() }?.roundToInt()
            }
        }
        return Metronome(unit, dotted, perMinute)
    }

    /** A `backup`'s or `forward`'s duration (none: 0) and voice (none: the first). */
    private fun readDuration(name: String): Pair<Long, String> {
        var duration = 0L
        var voice: String? = null
        MusicXmlParser.forEachChild(parser, name) {
            when (parser.name) {
                "duration" -> duration = durationOf(parser.nextText()) ?: 0L
                "voice" -> voice = parser.nextText().trim()
            }
        }
        return duration to (voice ?: DEFAULT_VOICE)
    }

    /** A `forward` moves the cursor on; in the line's voice the time it skips is the line's silence at once. */
    private fun forward() {
        val (duration, voice) = readDuration("forward")
        cursor += duration
        if (voiceKnown && voice == lineVoice && cursor > lineEnd && notes != null) silence(lineEnd, cursor)
    }

    /** A duration in divisions: a whole number of them, none for anything else (a huge number too). */
    private fun durationOf(text: String): Long? = with(MusicXmlParser) { text.number() }?.takeIf { it >= 0 && it <= MAX_DIVISIONS && it % 1.0 == 0.0 }?.toLong()

    private fun readNote(): RawNote {
        var chord = false
        var grace = false
        var cue = false
        var rest = false
        var measureRest = false
        var letter: Letter? = null
        var alter: String? = null
        var octave: String? = null
        var duration: Long? = null
        var type: String? = null
        var dots = 0
        var timeModification = false
        var staff: Int? = null
        var voice: String? = null
        var tieStart = false
        var tieStop = false
        var slurStart = false
        var slurStop = false
        var breath = false
        var accidental: Accidental? = null
        val beams = mutableMapOf<Int, BeamValue>()
        MusicXmlParser.forEachChild(parser, "note") {
            when (parser.name) {
                "chord" -> chord = true
                "grace" -> grace = true
                "cue" -> cue = true
                "rest" -> {
                    rest = true
                    measureRest = parser.getAttributeValue(null, "measure") == "yes"
                }
                "step" -> {
                    val step = parser.nextText().trim()
                    letter = Letter.entries.firstOrNull { it.name == step }
                }
                "alter" -> alter = parser.nextText()
                "octave" -> octave = parser.nextText()
                "duration" -> duration = durationOf(parser.nextText())
                "type" -> type = parser.nextText().trim()
                "dot" -> dots++
                "time-modification" -> timeModification = true
                "staff" -> staff = parser.nextText().trim().toIntOrNull()
                "voice" -> voice = parser.nextText().trim()
                "tie", "tied" -> when (parser.getAttributeValue(null, "type")) {
                    "start" -> tieStart = true
                    "stop" -> tieStop = true
                }
                "slur" -> when (parser.getAttributeValue(null, "type")) {
                    "start" -> slurStart = true
                    "stop" -> slurStop = true
                }
                "accidental" -> accidental = MusicXmlNames.accidentalOf(parser.nextText().trim())
                "beam" -> {
                    val number = parser.getAttributeValue(null, "number")?.toIntOrNull() ?: 1
                    MusicXmlNames.beamOf(parser.nextText().trim())?.let { beams[number] = it }
                }
                "breath-mark" -> breath = true
            }
        }
        val levels = beams[1]?.let { listOfNotNull(it, beams[2]) }.orEmpty()
        return RawNote(
            chord, grace, cue, rest, measureRest, letter, alter, octave, duration, type, dots, timeModification, staff, voice ?: DEFAULT_VOICE,
            tieStart, tieStop, slurStart, slurStop, breath, accidental, levels,
        )
    }

    /** Puts [raw] in the line, or leaves it out, and moves the cursor past it. */
    private fun place(raw: RawNote) {
        if (raw.grace) return // a grace note takes no time
        val start = if (raw.chord) lastStart else cursor
        if (!raw.chord) {
            lastStart = cursor
            cursor += raw.duration ?: 0L
        }
        if (raw.staff != null && raw.staff != 1) return
        if (!voiceKnown) {
            lineVoice = raw.voice
            voiceKnown = true
        }
        if (raw.voice != lineVoice || raw.cue) return
        val notes = notes ?: return
        if (raw.chord) return chordNote(raw, notes)
        anchor = null
        if (start < lineEnd) {
            gaps += Gap.VALUE // two notes at once in one voice
            return
        }
        if (start > lineEnd) silence(lineEnd, start)
        lineEnd = start + (raw.duration ?: 0L)
        val written = written(raw)
        if (written == null) {
            gaps += Gap.VALUE
            return
        }
        written.forEach(::keep)
        if (written.size == 1 && written[0] is Pitched) anchor = notes.lastIndex
    }

    /** A chord's later note: the highest of the chord is kept, with the slurs and breath of all of them. */
    private fun chordNote(raw: RawNote, notes: MutableList<Note>) {
        val at = anchor ?: return
        val base = notes[at] as? Pitched ?: return
        val pitch = pitchOf(raw) ?: return
        val marks = base.copy(slurStart = base.slurStart || raw.slurStart, slurStop = base.slurStop || raw.slurStop, breath = base.breath || raw.breath)
        notes[at] = if (pitch.midi > base.pitch.midi) {
            marks.copy(pitch = pitch, tieStart = raw.tieStart, tieStop = raw.tieStop, accidental = raw.accidental)
        } else {
            marks
        }
    }

    /** The written notes [raw] is: one note, or a whole-bar rest's rests; null for what the line cannot hold. */
    private fun written(raw: RawNote): List<Note>? {
        if (raw.timeModification) return null
        val length = raw.duration?.let(::lengthOf)
        val time = time
        if (raw.rest && time != null && (raw.measureRest || (raw.type == null && length == Engraver.bar(time)))) {
            // A whole-bar rest is as long as its bar, or as its own duration in a shorter bar (the flute resting through
            // another part's pickup): the time it takes is the time it says.
            val bar = Engraver.bar(time)
            val rest = if (raw.measureRest && length != null && length > Duration.ZERO && length < bar) length else bar
            return Engraver.rests(Duration.ZERO, rest, time).map { Rest(it) }.withBreath(raw.breath)
        }
        val value = if (raw.type != null) {
            MusicXmlNames.valueOf(raw.type, raw.dots)
        } else {
            length?.let { d -> NoteValue.entries.firstOrNull { it.duration == d } }
        } ?: return null
        if (raw.rest) return listOf(Rest(value, raw.breath))
        val pitch = pitchOf(raw) ?: return null
        return listOf(Pitched(pitch, value, raw.tieStop, raw.tieStart, raw.slurStop, raw.slurStart, raw.beams, raw.accidental, raw.breath))
    }

    /** The pitch [raw] is written at: a letter, an octave 0 to 9, an alter −2 to 2 (one that is not a number is none); null otherwise. */
    private fun pitchOf(raw: RawNote): Pitch? {
        val letter = raw.letter ?: return null
        val octave = raw.octave?.trim()?.toIntOrNull()?.takeIf { it in 0..9 } ?: return null
        val alter = raw.alter?.let { with(MusicXmlParser) { it.number() } } ?: 0.0
        if (alter % 1.0 != 0.0 || alter !in -2.0..2.0) return null
        return Pitch(letter, alter.toInt(), octave)
    }

    /** The silence in the line from [from] to [to] in this measure, as the app writes rests. */
    private fun silence(from: Long, to: Long) {
        val time = time
        val start = lengthOf(from)
        val length = lengthOf(to - from)
        if (time == null || start == null || length == null || start + length > Engraver.bar(time)) {
            gaps += Gap.VALUE
        } else {
            Engraver.rests(start, length, time).forEach { keep(Rest(it)) }
        }
        lineEnd = to
    }

    /**
     * [fileDivisions] of the file's as a written length, or null when they are not a whole number of sixteenths, are
     * less than none, or are longer than [MAX_SIXTEENTHS] (no bar and no note is): what is checked here cannot wrap
     * round an Int, so a sum of lengths is never negative and a silence never asks for millions of rests.
     */
    private fun lengthOf(fileDivisions: Long): Duration? {
        if (fileDivisions < 0) return null
        val scaled = fileDivisions * Duration.PER_QUARTER
        if (scaled % divisions != 0L) return null
        val sixteenths = scaled / divisions
        return if (sixteenths > MAX_SIXTEENTHS) null else Duration(sixteenths.toInt())
    }

    /** Keeps [note] in the measure, or stops reading when the line already holds `maxNotes`. */
    private fun keep(note: Note) {
        if (stopped) return
        if (kept == maxNotes) {
            gaps += Gap.LONG
            stopped = true
            return
        }
        notes?.add(note)
        kept++
    }

    /** The measure read, with its signs. */
    private fun ended(notes: List<Note>) {
        measures += Measure(notes)
        signs += bar
    }

    private fun List<Rest>.withBreath(breath: Boolean): List<Note> =
        if (breath && isNotEmpty()) dropLast(1) + last().copy(breath = true) else this

    private companion object {
        /** The most divisions a duration may be read as: far past any bar, far under where a sum could overflow. */
        const val MAX_DIVISIONS = 1e9

        /** The longest length read, in sixteenths: sixteen whole notes, past any bar or note the app writes. */
        const val MAX_SIXTEENTHS = 256L

        /** The highest ending number kept: a page prints a few; a larger number is not one. */
        const val MAX_ENDING = 99

        /** The voice of a note or a `forward` that names none: MusicXML's first. */
        const val DEFAULT_VOICE = "1"
    }
}
