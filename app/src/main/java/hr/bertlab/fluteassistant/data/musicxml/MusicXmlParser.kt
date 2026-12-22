// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.data.musicxml

import hr.bertlab.fluteassistant.domain.engrave.Engraver
import hr.bertlab.fluteassistant.domain.flute.Gap
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.Articulation
import hr.bertlab.fluteassistant.domain.score.BarSigns
import hr.bertlab.fluteassistant.domain.score.BeamValue
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Hairpin
import hr.bertlab.fluteassistant.domain.score.Letter
import hr.bertlab.fluteassistant.domain.score.Loudness
import hr.bertlab.fluteassistant.domain.score.Marks
import hr.bertlab.fluteassistant.domain.score.Measure
import hr.bertlab.fluteassistant.domain.score.Note
import hr.bertlab.fluteassistant.domain.score.NoteValue
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Pitched
import hr.bertlab.fluteassistant.domain.score.Repeats
import hr.bertlab.fluteassistant.domain.score.Rest
import hr.bertlab.fluteassistant.domain.score.click
import hr.bertlab.fluteassistant.domain.score.withMarks
import hr.bertlab.fluteassistant.domain.tuner.Accidental
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import org.xmlpull.v1.XmlPullParserFactory
import java.util.IdentityHashMap
import kotlin.math.roundToInt

/**
 * What one pass over a MusicXML text found (since stage 2, spec `2026-11-26-musicxml-tunes-in-design.md`, "Reading and
 * the check"): the [root] element's name, how many [parts], the line's [measures] as the file wrote them (in the file's
 * order) and the [silences] the parser itself wrote into one, by the measure itself and not by what it holds (two
 * measures that hold the same may differ in it; a measure with none has no entry), the first [time] signature (null
 * when there is none or the metronome has not that one), the first key signature's [fifths], whether the first measure
 * is marked `implicit`, the file's [tempo] in clicks a minute (null with none) and what the line could not hold
 * ([gaps]). The measures' slurs are read in the file's order; [slurs] holds what they were read from, for a reader that
 * plays the measures in another ([Slurs.asPlayed]). The books' reader ([MusicXmlReader]) and an opened file's
 * ([MusicXmlFile]) both read through it and make of it what each needs.
 */
internal class Parsed(
    val root: String?,
    val parts: Int,
    val measures: List<Measure>,
    val silences: Map<Measure, List<MadeSilence>>,
    /** Each measure's signs that send the player elsewhere, one a measure (since Task 7: repeats are walked by the caller). */
    val signs: List<BarSigns>,
    /** Each measure's written slurs, one list a measure (since 2026-12-22). */
    val slurs: List<List<SlurStep>>,
    val time: TimeSignature?,
    val fifths: Int?,
    val firstImplicit: Boolean,
    val tempo: Int?,
    val gaps: Set<Gap>,
)

/**
 * A silence the parser wrote into a measure for a whole-bar rest or a `forward`: its rests are the [count] notes from
 * [at] in the measure, and it is [length] long. Split as if the measure began its bar, which is all the parser knows;
 * where a measure really stands (a pickup at its bar's end) only the laid-out tune tells, and [MusicXmlParser.placed]
 * then writes it again from there. Where it begins in the measure is not kept: it is where the notes kept before it
 * end, which the file's own time is not when a note before it was left out.
 */
internal class MadeSilence(val at: Int, val count: Int, val length: Duration)

/**
 * Reads one line of music out of a MusicXML text, with Android's own pull parser (on the JVM, kxml2, the same parser):
 * namespaces off, a DOCTYPE read past and nothing fetched. The line is one `part`'s (the first, or the flute's beside a piano) first staff (`staff` absent or
 * 1) and the first voice met there; `backup` and `forward` move a cursor through the bar, so another voice never lands
 * in the line, and time the line's voice leaves empty before its next note (a `forward`, a cue note left out) is a
 * silence written as the app writes rests. Of notes joined by `chord` the highest is kept; grace and cue notes are left
 * out. A note's value is its `type` and dots, or with no type its `duration` over the `divisions` in force; a whole-bar
 * rest is a silence as long as the bar. A value none of the eight, a `time-modification`, an octave outside 0..9 or an
 * `alter` outside −2..2 is [Gap.VALUE] and that note is not kept; a time the metronome has not, or a later one that
 * differs, [Gap.BEAT]; a later key that differs, [Gap.KEY]; more than [MusicXmlParser.parse]'s `maxNotes` kept, [Gap.LONG]
 * and reading stops. Kept of a note's marks: ties, slurs (numbered ones, one inside or over another, as the one slur
 * from the first start to the last stop), breath marks, signs and beams, and since 2026-12-09 its articulations and
 * fermata ([MusicXmlNames.articulationsOf]; a rest keeps only its fermata). A `direction` on the line's staff gives the
 * note it stands at its loudness, an accent and a hairpin's start ([MusicXmlNames.dynamicOf], a wedge, the five hairpin
 * words): the line note that begins at its time (the cursor at its start plus its `offset`), or with none the next one
 * that begins after it, or with none the measure's last line note; a wedge's stop is not kept. The speed is the `metronome` mark in whatever
 * note it counts, told in clicks, else `sound tempo`. Each measure's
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

    /**
     * One pass over [parser]'s input, which it must have, reading the line from the [part]-th `part` (the first is 0; a
     * file with a piano names the flute's, `MusicXmlParts`); throws whatever the parser throws.
     */
    fun parse(parser: XmlPullParser, maxNotes: Int = Int.MAX_VALUE, part: Int = 0): Parsed = Walk(parser, maxNotes, part).run()

    /**
     * The pickup of a tune whose bars are [measures] in bars [bar] long (since stage 2): the first measure's length when it
     * is marked `implicit` ([firstImplicit]), or when it is shorter than a bar and another follows it; else none.
     */
    fun pickupOf(measures: List<Measure>, firstImplicit: Boolean, bar: Duration): Duration {
        val first = measures.firstOrNull() ?: return Duration.ZERO
        return if (firstImplicit || (first.duration < bar && measures.size > 1)) first.duration else Duration.ZERO
    }

    /**
     * [measure] with the silences the parser wrote into it ([made]) written again as the app writes rests in a measure
     * that begins [startAt] into a bar of [time] (the review of 2026-11-27): three eighths of rest in a 4/4 pickup are
     * an eighth and a quarter, so beat 4 shows, not the dotted quarter they are from a bar's start. A breath mark on
     * one stays on its last rest. The measure is as long as it was, and must end within the bar. A silence stands where
     * the notes kept before it end (the review of 2026-11-28), so it ends within the bar too: by the file's own time,
     * which runs on through a note left out (a triplet) or written shorter than the time it takes, one in a pickup
     * began at or past its bar's end, and writing it never ended.
     */
    fun placed(measure: Measure, made: List<MadeSilence>, startAt: Duration, time: TimeSignature): Measure {
        val notes = measure.notes.toMutableList()
        for (silence in made.asReversed()) { // from the end, so the places before it stay
            val old = notes.subList(silence.at, silence.at + silence.count)
            val breath = old.last().breath
            // Its marks as one silence's: the first loudness and hairpin met, a fermata on any of its rests.
            val marks = old.fold(Marks.NONE) { joined, rest -> joined.joinedWith(rest.marks) }
            old.clear()
            val from = startAt + Measure(notes.take(silence.at)).duration
            notes.addAll(silence.at, restsOf(from, silence.length, time, breath, marks))
        }
        return Measure(notes)
    }

    /**
     * A measure of silence [length] long in bars of [time], written as the parser writes one, with what [placed] needs to
     * write it again where it stands: what the flute rests through where only the piano plays (spec
     * `2026-12-08-flute-piano-design.md`, "From a file"). [length] is at most a bar.
     */
    fun silent(length: Duration, time: TimeSignature): Pair<Measure, List<MadeSilence>> {
        val rests = restsOf(Duration.ZERO, length, time, breath = false, Marks.NONE)
        return Measure(rests) to listOf(MadeSilence(0, rests.size, length))
    }

    /**
     * Walks [parser] to the document's end, or until [keepOn] says no: [onStart] at every element's start, which is first
     * checked not to stand too deep ([checkDepth]), and [onEnd] at every element's end. Every pass over a file is this walk.
     */
    inline fun walk(parser: XmlPullParser, onStart: () -> Unit, onEnd: () -> Unit = {}, keepOn: () -> Boolean = { true }) {
        while (keepOn() && parser.next() != XmlPullParser.END_DOCUMENT) {
            when (parser.eventType) {
                XmlPullParser.START_TAG -> {
                    checkDepth(parser)
                    onStart()
                }
                XmlPullParser.END_TAG -> onEnd()
            }
        }
    }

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

    /**
     * The `note` [parser] stands on, read to its end, as written: the flute's line and the piano's part read one the same way, and
     * each keeps of it what it needs.
     */
    fun readNote(parser: XmlPullParser): RawNote {
        val note = RawNote()
        forEachChild(parser, "note") {
            when (parser.name) {
                "chord" -> note.chord = true
                "grace" -> note.grace = true
                "cue" -> note.cue = true
                "rest" -> {
                    note.rest = true
                    note.measureRest = parser.getAttributeValue(null, "measure") == "yes"
                }
                "step" -> {
                    val step = parser.nextText().trim()
                    note.step = step
                    note.letter = Letter.entries.firstOrNull { it.name == step }
                }
                "alter" -> note.alter = parser.nextText()
                "octave" -> note.octave = parser.nextText()
                "duration" -> note.duration = durationOf(parser.nextText())
                "type" -> note.type = parser.nextText().trim()
                "dot" -> note.dots++
                "time-modification" -> note.timeModification = true
                "staff" -> note.staff = parser.nextText().trim().toIntOrNull()
                "voice" -> note.voice = parser.nextText().trim()
                "tie", "tied" -> when (parser.getAttributeValue(null, "type")) {
                    "start" -> note.tieStart = true
                    "stop" -> note.tieStop = true
                }
                "slur" -> {
                    val number = parser.getAttributeValue(null, "number")?.trim()?.toIntOrNull() ?: 1
                    when (parser.getAttributeValue(null, "type")) {
                        "start" -> note.slurStarts += number
                        "stop" -> note.slurStops += number
                    }
                }
                "accidental" -> note.accidental = MusicXmlNames.accidentalOf(parser.nextText().trim())
                "beam" -> {
                    val number = parser.getAttributeValue(null, "number")?.toIntOrNull() ?: 1
                    MusicXmlNames.beamOf(parser.nextText().trim())?.let { note.beamLevels[number] = it }
                }
                "breath-mark" -> note.breath = true
                "staccato", "staccatissimo", "accent", "strong-accent", "tenuto", "detached-legato" ->
                    note.articulations += MusicXmlNames.articulationsOf(parser.name)
                "fermata" -> note.fermata = true
                "dynamics" -> {
                    val (loudness, accent) = readDynamics(parser)
                    loudness?.let { note.loudness = it }
                    if (accent) note.articulations += Articulation.ACCENT
                }
            }
        }
        return note
    }

    /** A duration in divisions: a whole number of them, none for anything else (a huge number too). */
    fun durationOf(text: String): Long? = wholeIn(text, 0.0, MAX_DIVISIONS)?.toLong()

    /**
     * The pitch written as [letter], [octave] (0 to 9) and [alter] (a whole number, −2 to 2; one that is not a number is none); null
     * otherwise.
     */
    fun pitchOf(letter: Letter?, alter: String?, octave: String?): Pitch? {
        if (letter == null) return null
        val octaveRead = octave?.trim()?.toIntOrNull()?.takeIf { it in 0..9 } ?: return null
        val alterRead = alter?.number() ?: 0.0
        if (alterRead % 1.0 != 0.0 || alterRead !in -2.0..2.0) return null
        return Pitch(letter, alterRead.toInt(), octaveRead)
    }

    /**
     * The `dynamics` [parser] stands on, read to its end: the loudness of the last of its marks that has one, and whether any of
     * them is an accent ([MusicXmlNames.dynamicOf]). A direction's and a note's own are read by this.
     */
    fun readDynamics(parser: XmlPullParser): Pair<Loudness?, Boolean> {
        var loudness: Loudness? = null
        var accent = false
        forEachChild(parser, "dynamics") {
            val (said, accented) = MusicXmlNames.dynamicOf(parser.name)
            if (said != null) loudness = said
            accent = accent || accented
        }
        return loudness to accent
    }

    /** The most divisions a duration may be read as: far past any bar, far under where a sum could overflow. */
    const val MAX_DIVISIONS = 1e9

    /** The longest length read, in sixteenths: sixteen whole notes, past any bar or note the app writes. */
    const val MAX_SIXTEENTHS = 256L

    /** Throws when [parser] stands deeper than [MAX_DEPTH]. */
    fun checkDepth(parser: XmlPullParser) {
        if (parser.depth > MAX_DEPTH) throw XmlPullParserException("nested more than $MAX_DEPTH deep")
    }
}

/**
 * A silence [length] long that begins [from] into a bar of [time], as the app writes its rests; the last with a breath
 * mark when [breath], and [marks] where the engraver puts a silence's ([Marks.onPiece]).
 */
private fun restsOf(from: Duration, length: Duration, time: TimeSignature, breath: Boolean, marks: Marks): List<Note> {
    val values = Engraver.rests(from, length, time)
    return values.mapIndexed { k, value ->
        Rest(value, breath = breath && k == values.lastIndex, marks = marks.onRest.onPiece(first = k == 0, last = k == values.lastIndex))
    }
}

/** A number, or none for text that is not one or is not finite (`NaN`, `INF`). */
private fun String.number(): Double? = trim().toDoubleOrNull()?.takeIf { it.isFinite() }

/** [text] as a whole number from [least] to [most], or none: a count a file gives (divisions, an offset) is read by this. */
internal fun wholeIn(text: String, least: Double, most: Double): Double? = text.number()?.takeIf { it in least..most && it % 1.0 == 0.0 }

/** A `metronome` mark: the note it counts ([unit], null for one that is none of the app's eight values) and how many of them a minute. */
private class Metronome(val unit: NoteValue?, val perMinute: Double?)

/** The voice of a note or a `forward` that names none: MusicXML's first. */
private const val DEFAULT_VOICE = "1"

/** One `note` element as written, before it is placed in the line or the piano: filled as the element is read ([MusicXmlParser.readNote]). */
internal class RawNote {
    var chord = false
    var grace = false
    var cue = false
    var rest = false
    var measureRest = false

    /** Its `step` as written, and the [letter] it names (none for one that is no letter). */
    var step: String? = null
    var letter: Letter? = null
    var alter: String? = null
    var octave: String? = null
    var duration: Long? = null
    var type: String? = null
    var dots = 0
    var timeModification = false
    var staff: Int? = null
    var voice = DEFAULT_VOICE
    var tieStart = false
    var tieStop = false

    /** The numbers of the slurs that start and that stop on it (a `slur` with no number is the first). */
    val slurStarts = mutableSetOf<Int>()
    val slurStops = mutableSetOf<Int>()
    var breath = false
    var accidental: Accidental? = null

    /**
     * Its articulations and fermata (since 2026-12-09), and a loudness written in its own notations (a `dynamics` there,
     * as Finale writes sf and fp: the final review of 2026-12-09; a direction's is the usual place).
     */
    val articulations = mutableSetOf<Articulation>()
    var fermata = false
    var loudness: Loudness? = null

    val marks: Marks get() = if (articulations.isEmpty() && !fermata && loudness == null) Marks.NONE else Marks(articulations.toSet(), fermata, loudness)

    /** Its `beam` elements by their number. */
    val beamLevels = mutableMapOf<Int, BeamValue>()

    /** Its beams from the first level on: none without a first, and a second only with one. */
    val beams: List<BeamValue> get() = beamLevels[1]?.let { listOfNotNull(it, beamLevels[2]) }.orEmpty()
}

/** One pass's state: see [MusicXmlParser]. Times are counted in the file's own divisions until they are written. */
private class Walk(private val parser: XmlPullParser, private val maxNotes: Int, private val part: Int) {
    private var root: String? = null
    private var parts = 0
    private var inPart = false
    private val measures = mutableListOf<Measure>()
    private val signs = mutableListOf<BarSigns>()
    private val silences = IdentityHashMap<Measure, List<MadeSilence>>()
    private var notes: MutableList<Note>? = null // the measure being read
    private var made = mutableListOf<MadeSilence>() // the silences written into it so far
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
    private var lineVoice: String? = null // the first voice met on the line's staff; none before its first note
    private var anchor: Int? = null // the line note a following chord's notes stand on, its index in [notes]
    private val openSlurs = OpenSlurs() // the line's slurs open now ([slurs])
    private val slurSteps = mutableListOf<List<SlurStep>>() // each measure's written slurs
    private var steps = mutableListOf<SlurStep>() // those of the measure being read
    private val starts = mutableListOf<Double>() // where each note kept in the measure begins, in the file's divisions
    private var direction: Direction? = null // the `direction` being read
    private val waiting = mutableListOf<Pair<Double, Marks>>() // directions read, for a note that begins at or after their time
    private var kept = 0
    private var stopped = false

    fun run(): Parsed {
        MusicXmlParser.walk(parser, onStart = ::start, onEnd = ::end, keepOn = { !stopped })
        if (stopped) notes?.let { ended(it) }
        if (time == null) gaps += Gap.BEAT
        return Parsed(root, parts, measures, silences, signs, slurSteps, time, fifths, firstImplicit, tempo(), gaps)
    }

    private fun start() {
        if (root == null) root = parser.name
        when {
            parser.name == "part" -> inPart = parts++ == part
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
                made = mutableListOf()
                steps = mutableListOf()
                starts.clear()
                waiting.clear()
                bar = BarSigns(endings = openEnding.orEmpty())
                cursor = 0L
                lineEnd = 0L
                lastStart = 0L
                anchor = null
            }
            parser.name == "attributes" -> readAttributes()
            parser.name == "note" -> place(MusicXmlParser.readNote(parser))
            parser.name == "backup" -> cursor -= readDuration("backup").first
            parser.name == "forward" -> forward()
            parser.name == "metronome" && metronome == null -> metronome = readMetronome()
            parser.name == "sound" -> sound()
            parser.name == "repeat" -> repeat()
            parser.name == "ending" -> ending()
            parser.name == "segno" || parser.name == "coda" -> bar = bar.copy(jump = true)
            parser.name == "words" -> words(parser.nextText())
            parser.name == "direction" -> direction = Direction(cursor)
            direction == null -> Unit
            parser.name == "dynamics" -> dynamics()
            parser.name == "wedge" -> parser.getAttributeValue(null, "type")?.let(MusicXmlNames::hairpinOf)?.let { direction?.hairpin = it }
            parser.name == "offset" -> wholeIn(parser.nextText(), -MusicXmlParser.MAX_DIVISIONS, MusicXmlParser.MAX_DIVISIONS)?.let { direction?.offset = it.toLong() }
            parser.name == "staff" -> direction?.staff = parser.nextText().trim().toIntOrNull()
        }
    }

    /** A `dynamics` in the direction being read: its loudness and its accent ([MusicXmlNames.dynamicOf]). */
    private fun dynamics() {
        val (loudness, accent) = MusicXmlParser.readDynamics(parser)
        direction?.let { d ->
            loudness?.let { d.loudness = it }
            if (accent) d.accent = true
        }
    }

    /**
     * The direction read to its end: on the line's staff and with a mark, it goes on the line note kept in this measure
     * that begins at its time or after it, or waits for the next one kept ([keep]); one still waiting at the measure's end
     * goes on its last line note ([ended]).
     */
    private fun directed() {
        val read = direction ?: return
        direction = null
        if ((read.staff ?: 1) != 1 || read.marks.isEmpty || notes == null) return
        val at = (read.at + read.offset).toDouble()
        val index = starts.indexOfFirst { it >= at - EPSILON }
        if (index >= 0) mark(index, read.marks) else waiting += at to read.marks
    }

    /** The note at [index] in this measure with the [marks] of a direction added: its loudness and hairpin, an accent beside its own. */
    private fun mark(index: Int, marks: Marks) {
        val notes = notes ?: return
        val note = notes[index]
        // A direction has no fermata, so the note's own stays; a rest takes no articulation.
        val given = marks.unitedWith(note.marks)
        notes[index] = note.withMarks(if (note is Rest) given.onRest else given)
    }

    /**
     * A `sound`: the first speed, and D.C., Fine and the jumps it plays. Its children are read past: its own `offset` is
     * when it plays, never where its direction stands (the final review of 2026-12-09).
     */
    private fun sound() {
        if (soundTempo == null) soundTempo = parser.getAttributeValue(null, "tempo")?.number()
        fun has(name: String) = parser.getAttributeValue(null, name) != null
        if (parser.getAttributeValue(null, "dacapo") == "yes") bar = bar.copy(daCapo = true)
        if (has("fine")) bar = bar.copy(fine = true)
        if (has("dalsegno") || has("segno") || has("coda") || has("tocoda")) bar = bar.copy(jump = true)
        MusicXmlParser.forEachChild(parser, "sound") {}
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

    /** Words that say D.C. or Fine, or a jump (D.S., Coda), or in a direction a hairpin; the words themselves are not kept. */
    private fun words(text: String) {
        MusicXmlNames.hairpinOfWords(text)?.let { hairpin -> direction?.let { it.hairpin = hairpin } }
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
            parser.name == "direction" -> directed()
            parser.name == "part" -> inPart = false
        }
    }

    /**
     * The speed in clicks a minute: the `metronome` mark, whatever note it counts, told in the time's clicks (a dotted
     * quarter at 60 in 6/8 is 180 eighths; since the review of 2026-11-30, before which only a mark in the click itself
     * was read); with no mark, no number in it or a note the app does not write, `sound tempo` (quarters a minute).
     */
    private fun tempo(): Int? {
        val beat = time ?: TimeSignature.FOUR_FOUR
        val unit = metronome?.unit
        val perMinute = metronome?.perMinute
        val marked = if (unit != null && perMinute != null) perMinute * unit.duration.divisions / beat.click.divisions else null
        return (marked ?: soundTempo?.let { it * beat.noteValue / 4 })?.roundToInt()
    }

    private fun readAttributes() = MusicXmlParser.forEachChild(parser, "attributes") {
        when (parser.name) {
            "divisions" -> parser.nextText().number()?.toLong()?.takeIf { it > 0 }?.let { divisions = it }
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
        var dots = 0
        var perMinute: Double? = null
        MusicXmlParser.forEachChild(parser, "metronome") {
            when (parser.name) {
                "beat-unit" -> unit = parser.nextText().trim()
                "beat-unit-dot" -> dots++
                "per-minute" -> perMinute = parser.nextText().number()
            }
        }
        return Metronome(MusicXmlNames.valueOf(unit, dots), perMinute)
    }

    /** A `backup`'s or `forward`'s duration (none: 0) and voice (none: the first). */
    private fun readDuration(name: String): Pair<Long, String> {
        var duration = 0L
        var voice: String? = null
        MusicXmlParser.forEachChild(parser, name) {
            when (parser.name) {
                "duration" -> duration = MusicXmlParser.durationOf(parser.nextText()) ?: 0L
                "voice" -> voice = parser.nextText().trim()
            }
        }
        return duration to (voice ?: DEFAULT_VOICE)
    }

    /** A `forward` moves the cursor on; in the line's voice the time it skips is the line's silence at once. */
    private fun forward() {
        val (duration, voice) = readDuration("forward")
        cursor += duration
        if (voice == lineVoice && cursor > lineEnd && notes != null) silence(lineEnd, cursor)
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
        if (lineVoice == null) lineVoice = raw.voice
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
        val time = time
        val wholeBar = wholeBar(raw)
        if (wholeBar != null && time != null) return keepSilence(Duration.ZERO, wholeBar, time, raw.breath, raw.marks)
        val written = written(raw)
        if (written == null) {
            gaps += Gap.VALUE
            return
        }
        keep(written, start.toDouble())
        if (written is Pitched) anchor = notes.lastIndex
    }

    /** A chord's later note: the highest of the chord is kept, with the slurs and breath of all of them. */
    private fun chordNote(raw: RawNote, notes: MutableList<Note>) {
        val at = anchor ?: return
        val base = notes[at] as? Pitched ?: return
        val pitch = MusicXmlParser.pitchOf(raw.letter, raw.alter, raw.octave) ?: return
        val (slurStop, slurStart) = slurs(raw, note = at)
        val joined = base.marks.unitedWith(raw.marks)
        val marks = base.copy(slurStart = base.slurStart || slurStart, slurStop = base.slurStop || slurStop, breath = base.breath || raw.breath, marks = joined)
        notes[at] = if (pitch.midi > base.pitch.midi) {
            marks.copy(pitch = pitch, tieStart = raw.tieStart, tieStop = raw.tieStop, accidental = raw.accidental)
        } else {
            marks
        }
        if (marks.breath) openSlurs.clear() // the chord's breath ends them, whichever of its notes carries it or a slur
    }

    /**
     * [raw]'s slurs as the line holds them, one at a time: whether the last open slur stops on it, and whether one starts
     * with none open. A file numbers its slurs, and one may lie inside another or run over another's end (the review of
     * 2026-11-30: with one flag for all of them the inner slur's stop ended the outer one, whose last note was then
     * tongued): the open ones are counted by number, a note's stops before its starts, so they come out as the one slur
     * from the first start to the last stop ([OpenSlurs]). A rest and a breath end them all ([keep]), as the line reads
     * slurs. [raw] stands on the line note [note] of its measure, and what it stops and starts is noted down for a reader
     * that plays the measures in another order than the file's ([Parsed.slurs]).
     */
    private fun slurs(raw: RawNote, note: Int): Pair<Boolean, Boolean> {
        if (raw.slurStops.isNotEmpty() || raw.slurStarts.isNotEmpty()) steps += SlurStep(note, raw.slurStops.toSet(), raw.slurStarts.toSet())
        return openSlurs.on(raw.slurStops, raw.slurStarts)
    }

    /**
     * How long the silence is when [raw] is a whole-bar rest, else null: as long as its bar, or as its own duration in a
     * shorter bar (the flute resting through another part's pickup): the time it takes is the time it says. A rest that
     * takes its bar is one with no `measure="yes"` too when it has no type, or is typed a whole rest with no dot (since
     * 2026-12-22: the whole rest is the sign for a bar of rest in any time, and read as four quarters in a bar of three
     * it made the file one the app cannot write).
     */
    private fun wholeBar(raw: RawNote): Duration? {
        val bar = Engraver.bar(time ?: return null)
        val length = raw.duration?.let(::lengthOf)
        val signOfABar = raw.type == null || (raw.type == MusicXmlNames.typeOf(NoteValue.WHOLE) && raw.dots == 0)
        if (raw.timeModification || !raw.rest || !(raw.measureRest || (signOfABar && length == bar))) return null
        return if (raw.measureRest && length != null && length > Duration.ZERO && length < bar) length else bar
    }

    /** The written note [raw] is (a whole-bar rest is [wholeBar]'s); null for what the line cannot hold. */
    private fun written(raw: RawNote): Note? {
        if (raw.timeModification) return null
        val length = raw.duration?.let(::lengthOf)
        val type = raw.type
        val value = if (type != null) {
            MusicXmlNames.valueOf(type, raw.dots)
        } else {
            length?.let { d -> NoteValue.entries.firstOrNull { it.duration == d } }
        } ?: return null
        if (raw.rest) return Rest(value, raw.breath, raw.marks.onRest)
        val pitch = MusicXmlParser.pitchOf(raw.letter, raw.alter, raw.octave) ?: return null
        val (slurStop, slurStart) = slurs(raw, note = notes?.size ?: 0)
        return Pitched(pitch, value, raw.tieStop, raw.tieStart, slurStop, slurStart, raw.beams, raw.accidental, raw.breath, raw.marks)
    }

    /** The silence in the line from [from] to [to] in this measure, as the app writes rests. */
    private fun silence(from: Long, to: Long) {
        val time = time
        val start = lengthOf(from)
        val length = lengthOf(to - from)
        if (time == null || start == null || length == null || start + length > Engraver.bar(time)) {
            gaps += Gap.VALUE
        } else {
            keepSilence(start, length, time)
        }
        lineEnd = to
    }

    /**
     * Keeps a silence [length] long that begins [from] into this measure, as the app writes rests in a bar the measure
     * begins, and notes it down ([MadeSilence]) for when the measure's place in its bar is known.
     */
    private fun keepSilence(from: Duration, length: Duration, time: TimeSignature, breath: Boolean = false, marks: Marks = Marks.NONE) {
        val notes = notes ?: return
        val at = notes.size
        var position = from
        for (rest in restsOf(from, length, time, breath, marks)) {
            keep(rest, position.divisions.toDouble() * divisions / Duration.PER_QUARTER)
            position += rest.value.duration
        }
        if (!stopped && notes.size > at) made += MadeSilence(at, notes.size - at, length)
    }

    /**
     * [fileDivisions] of the file's as a written length, or null when they are not a whole number of sixteenths, are
     * less than none, or are longer than [MusicXmlParser.MAX_SIXTEENTHS] (no bar and no note is): what is checked here cannot wrap
     * round an Int, so a sum of lengths is never negative and a silence never asks for millions of rests.
     */
    private fun lengthOf(fileDivisions: Long): Duration? {
        if (fileDivisions < 0) return null
        val scaled = fileDivisions * Duration.PER_QUARTER
        if (scaled % divisions != 0L) return null
        val sixteenths = scaled / divisions
        return if (sixteenths > MusicXmlParser.MAX_SIXTEENTHS) null else Duration(sixteenths.toInt())
    }

    /**
     * Keeps [note], which begins [at] (the file's divisions) into the measure, or stops reading when the line already
     * holds `maxNotes`. A rest and a breath end every open slur ([slurs]). The directions waiting for a note that begins
     * at or after their time go on it.
     */
    private fun keep(note: Note, at: Double) {
        if (stopped) return
        if (kept == maxNotes) {
            gaps += Gap.LONG
            stopped = true
            return
        }
        val notes = notes ?: return
        notes.add(note)
        starts += at
        kept++
        if (note is Rest || note.breath) openSlurs.clear()
        if (waiting.isNotEmpty()) {
            val now = waiting.filter { it.first <= at + EPSILON }
            waiting -= now.toSet()
            now.forEach { mark(notes.lastIndex, it.second) }
        }
    }

    /** The measure read, with its signs; a direction still waiting goes on its last line note. */
    private fun ended(notes: List<Note>) {
        if (notes.isNotEmpty()) waiting.forEach { mark(notes.lastIndex, it.second) }
        waiting.clear()
        val measure = Measure(notes)
        measures += measure
        signs += bar
        slurSteps += steps
        if (made.isNotEmpty()) silences[measure] = made
    }

    private companion object {
        /** The highest ending number kept: a page prints a few; a larger number is not one. */
        const val MAX_ENDING = 99

        /** How near two times in the file's divisions are the same: a direction's offset and a note's start are whole numbers. */
        const val EPSILON = 1e-6
    }
}

/**
 * A `direction` as it is read (since 2026-12-09): where it stands, the cursor [at] its start plus its [offset] (the file's
 * divisions), its [staff] (none: the first), and what it gives the note there.
 */
private class Direction(val at: Long) {
    var offset = 0L
    var staff: Int? = null
    var loudness: Loudness? = null
    var accent = false
    var hairpin: Hairpin? = null

    val marks: Marks get() = Marks(if (accent) setOf(Articulation.ACCENT) else emptySet(), loudness = loudness, hairpin = hairpin)
}
