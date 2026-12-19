// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.data.musicxml

import hr.bertlab.fluteassistant.domain.score.Articulation
import hr.bertlab.fluteassistant.domain.score.BeamValue
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Hairpin
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.Loudness
import hr.bertlab.fluteassistant.domain.score.Measure
import hr.bertlab.fluteassistant.domain.score.Note
import hr.bertlab.fluteassistant.domain.score.NoteValue
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoBars
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitched
import hr.bertlab.fluteassistant.domain.score.Rest
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.tuner.Accidental
import java.math.BigDecimal

/**
 * A score as MusicXML 4.0 text, `score-partwise` with one part, and a second for its piano when it has one (spec
 * 2026-11-26, "The file"; [piano]). Written by hand, so a score
 * always gives the same bytes, on the JVM and on a phone: two-space indents, an element a line but for the leaves kept
 * on one (a note, the key, the time, the clef, the metronome), `\n` line ends and a last newline. No DOCTYPE: the schema
 * is what a file is checked against, and a reader that meets a DOCTYPE may try to fetch it. The first measure opens
 * with the attributes (divisions 4 to the quarter, the key signature, the time, the treble clef) and the speed; an empty
 * score is a part with that one empty measure, so its time and speed are kept. A pickup is measure 0, `implicit`, and
 * the full bars count from 1 (since stage 2). A note's children are in the schema's order.
 *
 * Marks (since 2026-12-09): a note's articulations in its `notations` beside the breath mark, then an upright fermata;
 * its loudness and the hairpin starting at it one `direction` below, before it, and a hairpin's `wedge` stop in a
 * direction of its own before the note it ends at (the next with a loudness or a hairpin), or after the last note of the
 * last measure. A score with none is written byte for byte as before.
 */
object MusicXmlWriter {
    fun write(score: Score): String = buildString {
        line(0, """<?xml version="1.0" encoding="UTF-8"?>""")
        line(0, """<score-partwise version="4.0">""")
        line(1, "<identification>")
        line(2, "<encoding>")
        line(3, "<software>Flute Assistant</software>")
        line(2, "</encoding>")
        line(1, "</identification>")
        line(1, "<part-list>")
        line(2, """<score-part id="P1">""")
        line(3, "<part-name>Flute</part-name>")
        line(2, "</score-part>")
        if (!score.piano.isEmpty) {
            line(2, """<score-part id="P2">""")
            line(3, "<part-name>Piano</part-name>")
            line(2, "</score-part>")
        }
        line(1, "</part-list>")
        line(1, """<part id="P1">""")
        val pickup = score.pickup > Duration.ZERO && score.measures.isNotEmpty()
        var hairpin = false // a hairpin runs, to the next note with a loudness or a hairpin
        val measures = score.measures.ifEmpty { listOf(Measure(emptyList())) }
        measures.forEachIndexed { index, measure ->
            line(2, measureTag(index, pickup))
            if (index == 0) opening(score)
            measure.notes.forEach {
                val marks = it.marks
                if (marks.loudness != null || marks.hairpin != null) {
                    if (hairpin) line(3, WEDGE_STOP)
                    line(3, direction(marks.loudness, marks.hairpin))
                    hairpin = marks.hairpin != null
                }
                line(3, note(it))
            }
            if (hairpin && index == measures.lastIndex) line(3, WEDGE_STOP)
            line(2, "</measure>")
        }
        line(1, "</part>")
        if (!score.piano.isEmpty) piano(score, pickup)
        line(0, "</score-partwise>")
    }

    /**
     * The piano as the book's second part (spec `2026-12-08-flute-piano-design.md`, "In a book"): divisions of a tick
     * ([PianoTime.PER_QUARTER] to the quarter), the tune's key and time, two staves, a G and an F clef; the bars its end
     * needs, the first as long as the pickup when there is one, numbered as the flute's are. A note over a bar line is
     * tied pieces, one a bar; in a bar the pieces are written by start, hand and key, each reached from the last with a
     * `backup` or a `forward`, and the bar is filled to its end, the last to the part's, so its end reads back.
     */
    private fun StringBuilder.piano(score: Score, pickup: Boolean) {
        val piano = score.piano
        // The flute's measures say whether there is a pickup's bar ([pickup]); the piano's are numbered as they are.
        val bars = PianoBars(score.time, if (pickup) score.startAt else Duration.ZERO)
        val starts = generateSequence(PianoTime.ZERO) { PianoTime(bars.lineAfter(it.ticks)) }.takeWhile { it < piano.end }.toList()
        line(1, """<part id="P2">""")
        starts.forEachIndexed { index, start ->
            val end = starts.getOrNull(index + 1) ?: piano.end
            line(2, measureTag(index, pickup))
            if (index == 0) {
                line(3, "<attributes>")
                line(4, "<divisions>${PianoTime.PER_QUARTER}</divisions>")
                keyAndTime(score)
                line(4, "<staves>2</staves>")
                line(4, """<clef number="1"><sign>G</sign><line>2</line></clef>""")
                line(4, """<clef number="2"><sign>F</sign><line>4</line></clef>""")
                line(3, "</attributes>")
            }
            var cursor = start
            fun moveTo(to: PianoTime) {
                if (to < cursor) line(3, "<backup><duration>${(cursor - to).ticks}</duration></backup>")
                if (to > cursor) line(3, "<forward><duration>${(to - cursor).ticks}</duration></forward>")
                cursor = to
            }
            val pieces = piano.notes.filter { it.start < end && it.end > start }.sortedWith(compareBy({ maxOf(it.start, start) }, { it.hand }, { it.pitch.midi }))
            for (note in pieces) {
                val from = maxOf(note.start, start)
                val to = minOf(note.end, end)
                moveTo(from)
                line(3, pianoNote(note, (to - from).ticks, tieStop = note.start < start, tieStart = note.end > end))
                cursor = to
            }
            moveTo(end)
            line(2, "</measure>")
        }
        line(1, "</part>")
    }

    /** One piece of a piano [note], [ticks] long: voice 1 and staff 1 for the upper hand, voice 5 and staff 2 for the lower. */
    private fun pianoNote(note: PianoNote, ticks: Int, tieStop: Boolean, tieStart: Boolean): String = buildString {
        append("<note>")
        pitch(note.pitch)
        append("<duration>$ticks</duration>")
        ties("tie", tieStop, tieStart)
        val lower = note.hand == Hand.LOWER
        append("<voice>${if (lower) 5 else 1}</voice><staff>${if (lower) 2 else 1}</staff>")
        if (tieStop || tieStart) {
            append("<notations>")
            ties("tied", tieStop, tieStart)
            append("</notations>")
        }
        append("</note>")
    }

    /**
     * A measure's opening tag, the same in both parts: a pickup is measure 0, marked implicit as MusicXML marks an upbeat; the
     * full bars are numbered from 1 (stage 2).
     */
    private fun measureTag(index: Int, pickup: Boolean): String =
        if (pickup && index == 0) """<measure number="0" implicit="yes">""" else """<measure number="${if (pickup) index else index + 1}">"""

    /** The tune's key and time, in each part's attributes. */
    private fun StringBuilder.keyAndTime(score: Score) {
        line(4, "<key><fifths>${score.key.fifths}</fifths></key>")
        line(4, "<time><beats>${score.time.beatsPerBar}</beats><beat-type>${score.time.noteValue}</beat-type></time>")
    }

    /** A note's [pitch]: its letter, its alter when it has one, its octave. */
    private fun StringBuilder.pitch(pitch: Pitch) {
        append("<pitch><step>${pitch.letter.name}</step>")
        if (pitch.alter != 0) append("<alter>${pitch.alter}</alter>")
        append("<octave>${pitch.octave}</octave></pitch>")
    }

    /** A note's ties as [tag] elements, the one that ends on it first: `tie` for the sound, `tied` in its notations for the arc. */
    private fun StringBuilder.ties(tag: String, stop: Boolean, start: Boolean) {
        if (stop) append("""<$tag type="stop"/>""")
        if (start) append("""<$tag type="start"/>""")
    }

    /**
     * The first measure's attributes and speed. The app's speed is clicks a minute, a click being the time signature's
     * beat: the `metronome` mark says exactly that, and `sound tempo` is MusicXML's quarter notes a minute, for players.
     */
    private fun StringBuilder.opening(score: Score) {
        val time = score.time
        line(3, "<attributes>")
        line(4, "<divisions>${Duration.PER_QUARTER}</divisions>") // a sixteenth one, as [Duration] counts
        keyAndTime(score)
        line(4, "<clef><sign>G</sign><line>2</line></clef>")
        line(3, "</attributes>")
        line(3, """<direction placement="above">""")
        line(4, "<direction-type>")
        line(5, "<metronome><beat-unit>${MusicXmlNames.beatUnit(time.noteValue)}</beat-unit><per-minute>${score.tempo}</per-minute></metronome>")
        line(4, "</direction-type>")
        val quarters = BigDecimal(score.tempo * 4).divide(BigDecimal(time.noteValue)).stripTrailingZeros().toPlainString()
        line(4, """<sound tempo="$quarters"/>""")
        line(3, "</direction>")
    }

    private fun note(note: Note): String = buildString {
        append("<note>")
        when (note) {
            is Pitched -> pitch(note.pitch)
            is Rest -> append("<rest/>")
        }
        append("<duration>${note.value.duration.divisions}</duration>")
        val pitched = note as? Pitched
        ties("tie", pitched?.tieStop == true, pitched?.tieStart == true)
        append("<voice>1</voice>")
        append("<type>${MusicXmlNames.typeOf(note.value)}</type>")
        if (note.value.dotted) append("<dot/>")
        pitched?.accidental?.let { append("<accidental>${MusicXmlNames.accidental(it)}</accidental>") }
        pitched?.beams?.forEachIndexed { level, value -> append("""<beam number="${level + 1}">${MusicXmlNames.beam(value)}</beam>""") }
        val notations = buildString {
            ties("tied", pitched?.tieStop == true, pitched?.tieStart == true)
            if (pitched?.slurStop == true) append("""<slur type="stop" number="1"/>""")
            if (pitched?.slurStart == true) append("""<slur type="start" number="1"/>""")
            val articulations = Articulation.entries.filter { it in note.marks.articulations }
            if (articulations.isNotEmpty() || note.breath) {
                append("<articulations>")
                articulations.forEach { append("<${MusicXmlNames.articulation(it)}/>") }
                if (note.breath) append("<breath-mark/>")
                append("</articulations>")
            }
            if (note.marks.fermata) append("""<fermata type="upright"/>""")
        }
        if (notations.isNotEmpty()) append("<notations>$notations</notations>")
        append("</note>")
    }

    /** A loudness mark and a hairpin's start, one direction under the staff. */
    private fun direction(loudness: Loudness?, hairpin: Hairpin?): String = buildString {
        append("""<direction placement="below">""")
        loudness?.let { append("<direction-type><dynamics><${MusicXmlNames.loudness(it)}/></dynamics></direction-type>") }
        hairpin?.let { append("""<direction-type><wedge type="${MusicXmlNames.hairpin(it)}"/></direction-type>""") }
        append("</direction>")
    }

    /** Where a hairpin ends: the next loudness or hairpin, or the tune's end. */
    private const val WEDGE_STOP = """<direction placement="below"><direction-type><wedge type="stop"/></direction-type></direction>"""

    private fun StringBuilder.line(depth: Int, text: String) {
        repeat(depth) { append("  ") }
        append(text).append('\n')
    }
}

/** MusicXML's words for the score's values, both ways: the writer's and the reader's one table. */
internal object MusicXmlNames {
    private val TYPES = mapOf(
        NoteValue.SIXTEENTH to "16th", NoteValue.EIGHTH to "eighth", NoteValue.DOTTED_EIGHTH to "eighth",
        NoteValue.QUARTER to "quarter", NoteValue.DOTTED_QUARTER to "quarter", NoteValue.HALF to "half",
        NoteValue.DOTTED_HALF to "half", NoteValue.WHOLE to "whole",
    )
    private val BEAMS = mapOf(
        BeamValue.BEGIN to "begin", BeamValue.CONTINUE to "continue", BeamValue.END to "end",
        BeamValue.FORWARD_HOOK to "forward hook", BeamValue.BACKWARD_HOOK to "backward hook",
    )
    private val ACCIDENTALS = mapOf(Accidental.SHARP to "sharp", Accidental.FLAT to "flat", Accidental.NATURAL to "natural")
    private val BEAT_UNITS = mapOf(2 to "half", 4 to "quarter", 8 to "eighth", 16 to "16th")

    fun typeOf(value: NoteValue): String = TYPES.getValue(value)

    /** The value written as [type] with [dots] dots: one of the eight, or null. */
    fun valueOf(type: String, dots: Int): NoteValue? =
        NoteValue.entries.firstOrNull { TYPES[it] == type && (if (it.dotted) 1 else 0) == dots }

    fun beam(value: BeamValue): String = BEAMS.getValue(value)

    fun beamOf(text: String): BeamValue? = BEAMS.entries.firstOrNull { it.value == text }?.key

    fun accidental(sign: Accidental): String = ACCIDENTALS.getValue(sign)

    fun accidentalOf(text: String): Accidental? = ACCIDENTALS.entries.firstOrNull { it.value == text }?.key

    /** The note a click is in a time signature whose beat is a [noteValue]th note: `quarter` for x/4. */
    fun beatUnit(noteValue: Int): String = BEAT_UNITS.getValue(noteValue)

    private val ARTICULATIONS = mapOf(Articulation.STACCATO to "staccato", Articulation.ACCENT to "accent", Articulation.TENUTO to "tenuto")

    /** The element an articulation is written as. */
    fun articulation(articulation: Articulation): String = ARTICULATIONS.getValue(articulation)

    /**
     * What an articulation element read means (since 2026-12-09), leniently: the app's three, a staccatissimo as a
     * staccato, a strong accent as an accent, a detached legato as a staccato and a tenuto; none for any other.
     */
    fun articulationsOf(name: String): Set<Articulation> = when (name) {
        "staccatissimo" -> setOf(Articulation.STACCATO)
        "strong-accent" -> setOf(Articulation.ACCENT)
        "detached-legato" -> setOf(Articulation.STACCATO, Articulation.TENUTO)
        else -> ARTICULATIONS.entries.firstOrNull { it.value == name }?.let { setOf(it.key) }.orEmpty()
    }

    /** The dynamics element a loudness is written as: `pp` to `ff`. */
    fun loudness(loudness: Loudness): String = loudness.name.lowercase()

    /**
     * What a dynamics element read means: a loudness, an accent, both or neither (since 2026-12-09), leniently: ppp and
     * softer are pp, fff and louder ff; sf, sfz, sffz, fz, rf, rfz an accent, and sfp, sfpp and sfzp too, by their first
     * part as fp is f; n, pf and other dynamics nothing.
     */
    fun dynamicOf(name: String): Pair<Loudness?, Boolean> = when {
        name.length >= 3 && name.all { it == 'p' } -> Loudness.PP to false
        name.length >= 3 && name.all { it == 'f' } -> Loudness.FF to false
        name == "fp" -> Loudness.F to false
        name in ACCENTS -> null to true
        else -> Loudness.entries.firstOrNull { it.name.lowercase() == name } to false
    }

    private val ACCENTS = setOf("sf", "sfz", "sffz", "fz", "rf", "rfz", "sfp", "sfpp", "sfzp")

    /** The wedge type a hairpin's start is written as. */
    fun hairpin(hairpin: Hairpin): String = if (hairpin == Hairpin.CRESCENDO) "crescendo" else "diminuendo"

    /** A wedge's type read as a hairpin's start: none for a stop or anything else. */
    fun hairpinOf(type: String): Hairpin? = Hairpin.entries.firstOrNull { hairpin(it) == type }

    /** Words that are a hairpin, in any case: "cresc.", "crescendo", "decresc.", "decrescendo", "dim."; none for any other. */
    fun hairpinOfWords(text: String): Hairpin? = when (text.trim().lowercase()) {
        "cresc.", "crescendo" -> Hairpin.CRESCENDO
        "decresc.", "decrescendo", "dim." -> Hairpin.DIMINUENDO
        else -> null
    }
}
