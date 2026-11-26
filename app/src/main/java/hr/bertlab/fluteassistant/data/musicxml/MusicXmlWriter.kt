// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.data.musicxml

import hr.bertlab.fluteassistant.domain.score.BeamValue
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Measure
import hr.bertlab.fluteassistant.domain.score.Note
import hr.bertlab.fluteassistant.domain.score.NoteValue
import hr.bertlab.fluteassistant.domain.score.Pitched
import hr.bertlab.fluteassistant.domain.score.Rest
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.tuner.Accidental
import java.math.BigDecimal

/**
 * A score as MusicXML 4.0 text, `score-partwise` with one part (spec 2026-11-26, "The file"). Written by hand, so a score
 * always gives the same bytes, on the JVM and on a phone: two-space indents, an element a line but for the leaves kept
 * on one (a note, the key, the time, the clef, the metronome), `\n` line ends and a last newline. No DOCTYPE: the schema
 * is what a file is checked against, and a reader that meets a DOCTYPE may try to fetch it. The first measure opens
 * with the attributes (divisions 4 to the quarter, the key signature, the time, the treble clef) and the speed; an empty
 * score is a part with that one empty measure, so its time and speed are kept. A pickup is measure 0, `implicit`, and
 * the full bars count from 1 (since stage 2). A note's children are in the schema's order.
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
        line(1, "</part-list>")
        line(1, """<part id="P1">""")
        // A pickup is measure 0, marked implicit as MusicXML marks an upbeat; the full bars are numbered from 1 (stage 2).
        val pickup = score.pickup > Duration.ZERO && !score.isEmpty
        score.measures.ifEmpty { listOf(Measure(emptyList())) }.forEachIndexed { index, measure ->
            line(2, if (pickup && index == 0) """<measure number="0" implicit="yes">""" else """<measure number="${if (pickup) index else index + 1}">""")
            if (index == 0) opening(score)
            measure.notes.forEach { line(3, note(it)) }
            line(2, "</measure>")
        }
        line(1, "</part>")
        line(0, "</score-partwise>")
    }

    /**
     * The first measure's attributes and speed. The app's speed is clicks a minute, a click being the time signature's
     * beat: the `metronome` mark says exactly that, and `sound tempo` is MusicXML's quarter notes a minute, for players.
     */
    private fun StringBuilder.opening(score: Score) {
        val time = score.time
        line(3, "<attributes>")
        line(4, "<divisions>${Duration.PER_QUARTER}</divisions>") // a sixteenth one, as [Duration] counts
        line(4, "<key><fifths>${score.key.fifths}</fifths></key>")
        line(4, "<time><beats>${time.beatsPerBar}</beats><beat-type>${time.noteValue}</beat-type></time>")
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
            is Pitched -> {
                append("<pitch><step>${note.pitch.letter.name}</step>")
                if (note.pitch.alter != 0) append("<alter>${note.pitch.alter}</alter>")
                append("<octave>${note.pitch.octave}</octave></pitch>")
            }
            is Rest -> append("<rest/>")
        }
        append("<duration>${note.value.duration.divisions}</duration>")
        val pitched = note as? Pitched
        if (pitched?.tieStop == true) append("""<tie type="stop"/>""")
        if (pitched?.tieStart == true) append("""<tie type="start"/>""")
        append("<voice>1</voice>")
        append("<type>${MusicXmlNames.typeOf(note.value)}</type>")
        if (note.value.dotted) append("<dot/>")
        pitched?.accidental?.let { append("<accidental>${MusicXmlNames.accidental(it)}</accidental>") }
        pitched?.beams?.forEachIndexed { level, value -> append("""<beam number="${level + 1}">${MusicXmlNames.beam(value)}</beam>""") }
        val notations = buildString {
            if (pitched?.tieStop == true) append("""<tied type="stop"/>""")
            if (pitched?.tieStart == true) append("""<tied type="start"/>""")
            if (pitched?.slurStop == true) append("""<slur type="stop" number="1"/>""")
            if (pitched?.slurStart == true) append("""<slur type="start" number="1"/>""")
            if (note.breath) append("<articulations><breath-mark/></articulations>")
        }
        if (notations.isNotEmpty()) append("<notations>$notations</notations>")
        append("</note>")
    }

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
}
