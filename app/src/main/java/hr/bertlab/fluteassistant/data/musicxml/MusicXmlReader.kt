// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.data.musicxml

import hr.bertlab.fluteassistant.domain.engrave.Engraver
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.metronome.TempoBand
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.BeamValue
import hr.bertlab.fluteassistant.domain.score.Letter
import hr.bertlab.fluteassistant.domain.score.Measure
import hr.bertlab.fluteassistant.domain.score.Note
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Pitched
import hr.bertlab.fluteassistant.domain.score.Rest
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.tuner.Accidental
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import org.xmlpull.v1.XmlPullParserFactory
import java.io.IOException
import java.io.StringReader
import kotlin.math.roundToInt

/** The text is not XML, or holds no part to read. */
class MusicXmlException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * MusicXML text read into a score (spec 2026-11-26, "The file"), leniently, with Android's own pull parser (on the JVM,
 * kxml2, the same parser): namespaces off, a DOCTYPE read past and nothing fetched. It takes the first `part`, and in it
 * each measure's notes (skipping a note with `chord`, `grace` or `cue`, and one whose `type` and dots are none of the
 * eight values, `NoteValue`), the first `time` (one the metronome has not: 4/4) and the speed: the `metronome` mark when
 * its beat unit is the time's click, else `sound tempo` (quarters a minute) in clicks, else the metronome's default.
 * Anything else is skipped. What it read goes through [Engraver.regular], so it is always a regular score.
 */
object MusicXmlReader {
    /**
     * Throws [MusicXmlException] when [text] is not XML or holds no part, and for whatever else the parser trips on (a
     * character reference too large for a character, since the final review of 2026-11-26): never anything else.
     */
    fun read(text: String): Score = try {
        parse(text)
    } catch (e: XmlPullParserException) {
        throw MusicXmlException("not XML: ${e.message}", e)
    } catch (e: IOException) {
        throw MusicXmlException("not readable: ${e.message}", e)
    } catch (e: MusicXmlException) {
        throw e
    } catch (e: RuntimeException) {
        throw MusicXmlException("not readable: ${e.message}", e)
    }

    /** A number, or none for text that is not one or is not finite (`NaN`, `INF`). */
    private fun String.number(): Double? = trim().toDoubleOrNull()?.takeIf { it.isFinite() }

    private class Metronome(val beatUnit: String, val dotted: Boolean, val perMinute: Int?)

    private fun parse(text: String): Score {
        val parser = XmlPullParserFactory.newInstance().apply {
            isNamespaceAware = false
            isValidating = false
        }.newPullParser()
        parser.setInput(StringReader(text))
        var parts = 0
        var inPart = false
        val measures = mutableListOf<Measure>()
        var notes: MutableList<Note>? = null
        var time: TimeSignature? = null
        var metronome: Metronome? = null
        var soundTempo: Double? = null
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            when (parser.eventType) {
                XmlPullParser.START_TAG -> when {
                    parser.name == "part" -> inPart = ++parts == 1
                    !inPart -> Unit
                    parser.name == "measure" -> notes = mutableListOf()
                    parser.name == "note" -> readNote(parser)?.let { notes?.add(it) }
                    parser.name == "time" && time == null -> time = readTime(parser)
                    parser.name == "metronome" && metronome == null -> metronome = readMetronome(parser)
                    parser.name == "sound" && soundTempo == null -> soundTempo = parser.getAttributeValue(null, "tempo")?.number()
                }
                XmlPullParser.END_TAG -> when {
                    !inPart -> Unit
                    parser.name == "measure" -> {
                        notes?.let { measures += Measure(it) }
                        notes = null
                    }
                    parser.name == "part" -> inPart = false
                }
            }
        }
        if (parts == 0) throw MusicXmlException("no part")
        val beat = time ?: TimeSignature.FOUR_FOUR
        val tempo = metronome?.takeIf { it.beatUnit == MusicXmlNames.beatUnit(beat.noteValue) && !it.dotted }?.perMinute
            ?: soundTempo?.let { (it * beat.noteValue / 4).roundToInt() }
            ?: MetronomeConfig.DEFAULT_BPM
        // Onto the speed knob's ring, as opening a book brings its speed (and the schema's tempo is never below nothing).
        return Engraver.regular(Score(beat, TempoBand.clamp(tempo), measures))
    }

    /** The time signature in `time`, or 4/4 when the metronome has none like it. */
    private fun readTime(parser: XmlPullParser): TimeSignature {
        var beats: Int? = null
        var beatType: Int? = null
        forEachChild(parser, "time") {
            when (parser.name) {
                "beats" -> beats = parser.nextText().trim().toIntOrNull()
                "beat-type" -> beatType = parser.nextText().trim().toIntOrNull()
            }
        }
        return TimeSignature.entries.firstOrNull { it.beatsPerBar == beats && it.noteValue == beatType } ?: TimeSignature.FOUR_FOUR
    }

    private fun readMetronome(parser: XmlPullParser): Metronome {
        var unit = ""
        var dotted = false
        var perMinute: Int? = null
        forEachChild(parser, "metronome") {
            when (parser.name) {
                "beat-unit" -> unit = parser.nextText().trim()
                "beat-unit-dot" -> dotted = true
                "per-minute" -> perMinute = parser.nextText().number()?.roundToInt()
            }
        }
        return Metronome(unit, dotted, perMinute)
    }

    /** One `note`, or null for one the app does not read (a chord's, a grace or cue note, a value not of the eight). */
    private fun readNote(parser: XmlPullParser): Note? {
        var skipped = false
        var rest = false
        var letter: Letter? = null
        var alter = 0
        var octave: Int? = null
        var type: String? = null
        var dots = 0
        var tieStart = false
        var tieStop = false
        var slurStart = false
        var slurStop = false
        var accidental: Accidental? = null
        val beams = mutableMapOf<Int, BeamValue>()
        var breath = false
        forEachChild(parser, "note") {
            when (parser.name) {
                "chord", "grace", "cue" -> skipped = true
                "rest" -> rest = true
                "step" -> {
                    val step = parser.nextText().trim()
                    letter = Letter.entries.firstOrNull { it.name == step }
                }
                "alter" -> alter = parser.nextText().number()?.roundToInt() ?: 0
                "octave" -> octave = parser.nextText().trim().toIntOrNull()
                "type" -> type = parser.nextText().trim()
                "dot" -> dots++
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
        val value = type?.let { MusicXmlNames.valueOf(it, dots) }
        if (skipped || value == null) return null
        if (rest) return Rest(value, breath)
        val pitch = Pitch(letter ?: return null, alter, octave ?: return null)
        val levels = beams[1]?.let { listOfNotNull(it, beams[2]) }.orEmpty()
        return Pitched(pitch, value, tieStop, tieStart, slurStop, slurStart, levels, accidental, breath)
    }

    /** Calls [action] at the start of every element inside [name], the parser standing on [name]'s start, until its end. */
    private inline fun forEachChild(parser: XmlPullParser, name: String, action: () -> Unit) {
        val depth = parser.depth
        while (true) {
            when (parser.next()) {
                XmlPullParser.END_DOCUMENT -> return
                XmlPullParser.END_TAG -> if (parser.depth == depth && parser.name == name) return
                XmlPullParser.START_TAG -> action()
            }
        }
    }
}
