// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.data.musicxml

import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Repeats
import org.xmlpull.v1.XmlPullParser
import kotlin.math.abs
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

/**
 * One note of a piano's bar as the file wrote it: [start] from the bar's start, [length], its [hand], and whether a tie
 * starts or stops on it.
 */
internal data class PianoPiece(
    val pitch: Pitch,
    val start: PianoTime,
    val length: PianoTime,
    val hand: Hand,
    val tieStart: Boolean,
    val tieStop: Boolean,
) {
    val end: PianoTime get() = start + length
}

/** A piano's bar as the file wrote it: its [notes], and how far its time runs ([length]: the furthest any voice reached, rests too). */
internal class PianoBar(val notes: List<PianoPiece>, val length: PianoTime) {
    /** This bar played in [length], the flute's: a note that begins at or past its end is left out, one that sounds past it is cut there. */
    fun within(length: PianoTime): PianoBar = PianoBar(
        notes.filter { it.start < length }.map { if (it.end > length) it.copy(length = length - it.start) else it },
        length,
    )

    companion object {
        val EMPTY = PianoBar(emptyList(), PianoTime.ZERO)
    }
}

/**
 * Reads a file's piano (spec `2026-12-08-flute-piano-design.md`, "From a file"): everything that sounds in the parts
 * [Roles] names, both staves, every voice, chords and ties, triplets and any other division, in ticks
 * ([PianoTime.PER_QUARTER] a quarter) rounded from each bar's start. Grace and cue notes are left out, as in the flute's
 * line, and in a file that is only a piano so is the flute's line itself: on the first staff, the first voice met there,
 * a chord's highest note ([MusicXmlParser]'s rules). Whatever it trips on (a duration or a pitch that is no number, a
 * `backup` before the bar's start, a bar longer than sixteen whole notes) it throws: no piano, and the flute as it was.
 */
internal object PianoParser {
    /** The most notes the piano keeps once the repeats are written out; past them the rest is not read. */
    const val MAX_NOTES = 4_000

    /** The longest bar read, in ticks: the line's longest length ([MusicXmlParser.MAX_SIXTEENTHS]), sixteen whole notes. */
    private const val MAX_BAR_TICKS = MusicXmlParser.MAX_SIXTEENTHS * PianoTime.PER_SIXTEENTH

    /** How far apart in ticks a tie's two notes may be, the one's end and the other's start, each rounded on its own. */
    private const val TIE_SLACK = 1

    /**
     * The piano's bars in [parser]'s input, which it must have, by their places in the parts (the first measure is 0):
     * with two parts, a bar holds both, the second part's as the lower hand. Reading stops, as the flute's does, past
     * [Repeats.MAX_BARS] measures of a part. Throws whatever the parser throws, and on anything it cannot read.
     */
    fun bars(parser: XmlPullParser, roles: Roles): List<PianoBar> {
        val read = roles.piano.map { mutableListOf<PianoBar>() }
        var index = -1
        var walk: PartWalk? = null
        MusicXmlParser.walk(
            parser,
            onStart = {
                if (parser.name == "part") {
                    val slot = roles.piano.indexOf(++index)
                    walk = if (slot < 0) null else PartWalk(parser, read[slot], lower = slot > 0, shared = roles.shared && index == roles.flute)
                } else {
                    walk?.start()
                }
            },
            onEnd = { if (parser.name == "part") walk = null else walk?.end() },
        )
        return List(read.maxOfOrNull { it.size } ?: 0) { bar ->
            val held = read.mapNotNull { it.getOrNull(bar) }
            if (held.size == 1) held.single() else PianoBar(held.flatMap { it.notes }, held.maxOf { it.length })
        }
    }

    /**
     * The piano part of [bars], each with where it begins in the tune, in the order played: a tie's notes joined into one,
     * the first [MAX_NOTES] notes and those that begin in the first [PianoPart.MAX_QUARTERS] quarters, each whole with its
     * ties, up to [PianoPart.LATEST_END]. Its end is the last bar's (when the limits stopped it, its last note's), and never
     * past [PianoPart.LATEST_END] (since 2026-12-10: bars that ran on with the flute after the piano had stopped made, with
     * the flute wiped, a rest in Play wider than Compose lays out): a part with no note is silent, and empty only when no
     * bar has length.
     */
    fun part(bars: List<Pair<PianoTime, PianoBar>>): PianoPart {
        val notes = mutableListOf<PianoNote>()
        val open = mutableMapOf<Pair<Hand, Int>, Int>() // a tie's first note waiting for its next, by hand and key: its index in notes
        var end = bars.lastOrNull()?.let { (at, bar) -> at + bar.length } ?: PianoTime.ZERO
        var stopped = false // a limit stopped the new notes: the part ends with its last note
        for ((at, bar) in bars) {
            if (at >= PianoPart.LATEST_END || stopped && open.isEmpty()) break
            for (piece in bar.notes.sortedBy { it.start }) {
                val start = at + piece.start
                val key = piece.hand to piece.pitch.midi
                val tied = open[key]?.takeIf { piece.tieStop && abs(notes[it].end.ticks - start.ticks) <= TIE_SLACK }
                if (tied != null) {
                    // A tie goes on past the limits: its note began before them (since 2026-12-10; it was cut at the
                    // first bar line past the limit, so a note the keys wrote over one came back shorter).
                    val note = notes[tied]
                    notes[tied] = note.copy(length = minOf(maxOf(note.end, start + piece.length), PianoPart.LATEST_END) - note.start)
                } else if (start >= PianoPart.LIMIT || notes.size == MAX_NOTES) {
                    stopped = true
                    end = PianoTime.ZERO
                    open.remove(key)
                    continue
                } else {
                    notes += PianoNote(piece.pitch, start, piece.length, piece.hand)
                }
                if (piece.tieStart) open[key] = tied ?: notes.lastIndex else open.remove(key)
            }
        }
        return PianoPart.of(notes, minOf(end, PianoPart.LATEST_END))
    }

    /** What the reader trips on: no piano. */
    private class Unread(what: String) : Exception(what)

    /** One piano part's pass, its bars added to [bars]: the [lower] hand's part, or the [shared] part whose line is the flute's. */
    private class PartWalk(
        private val parser: XmlPullParser,
        private val bars: MutableList<PianoBar>,
        private val lower: Boolean,
        private val shared: Boolean,
    ) {
        private var divisions = 1.0
        private var notes: MutableList<PianoPiece>? = null // the bar being read
        private var cursor = 0.0 // where the next note begins, in ticks from the bar's start
        private var reach = 0.0 // the furthest the cursor went in the bar
        private var lastStart = 0.0 // where the last note that was not a chord's began
        private var lineVoice: String? = null // in a shared part, the flute's voice: the first met on the first staff
        private var line: MutableList<PianoPiece>? = null // in a shared part, the flute's chord, of which the line takes the highest
        private var done = false

        fun start() {
            if (done) return
            when (parser.name) {
                "measure" -> {
                    if (bars.size > Repeats.MAX_BARS) {
                        done = true
                        return
                    }
                    notes = mutableListOf()
                    cursor = 0.0
                    reach = 0.0
                    lastStart = 0.0
                    line = null
                }
                "divisions" -> divisions = wholeIn(parser.nextText(), 1.0, MusicXmlParser.MAX_DIVISIONS) ?: throw Unread("divisions")
                "note" -> note(MusicXmlParser.readNote(parser))
                "backup" -> move(-ticksIn("backup"))
                "forward" -> move(ticksIn("forward"))
            }
        }

        fun end() {
            if (done || parser.name != "measure") return
            val notes = notes ?: return
            flush(notes)
            bars += PianoBar(notes, PianoTime(reach.roundToInt()))
            this.notes = null
        }

        /** A duration [written] in the file's divisions, in ticks; one that was not written, or is no whole number, is not read. */
        private fun ticks(written: Long?): Double = (written ?: throw Unread("duration")) * PianoTime.PER_QUARTER / divisions

        /** A `backup`'s or `forward`'s length in ticks (none: 0). */
        private fun ticksIn(name: String): Double {
            var ticks = 0.0
            MusicXmlParser.forEachChild(parser, name) {
                if (parser.name == "duration") ticks = ticks(MusicXmlParser.durationOf(parser.nextText()))
            }
            return ticks
        }

        private fun move(by: Double) {
            cursor += by
            if (cursor < -0.5 || cursor > MAX_BAR_TICKS) throw Unread("cursor")
            reach = maxOf(reach, cursor)
        }

        private fun note(raw: RawNote) {
            if (raw.grace) return // a grace note takes no time
            val notes = notes ?: return
            val length = ticks(raw.duration)
            val start = if (raw.chord) lastStart else cursor
            if (!raw.chord) {
                lastStart = cursor
                move(length)
                flush(notes)
            }
            val staff = raw.staff ?: 1 // as the line reads one
            if (shared && staff == 1 && lineVoice == null) lineVoice = raw.voice
            val pitch = pitchOf(raw) ?: return // a rest, or an unpitched note: its time only
            if (raw.cue) return
            val from = start.roundToInt()
            val piece = PianoPiece(pitch, PianoTime(from), PianoTime((start + length).roundToInt() - from), hand(staff), raw.tieStart, raw.tieStop)
            val inLine = shared && staff == 1 && raw.voice == lineVoice
            val line = line
            when {
                inLine && !raw.chord -> this.line = mutableListOf(piece)
                inLine && line != null -> line += piece
                else -> notes += piece
            }
        }

        private fun hand(staff: Int): Hand = if (lower || staff >= 2) Hand.LOWER else Hand.UPPER

        /** The flute's chord ends: its highest note, the first of them, is the line's; the rest is the piano's. */
        private fun flush(notes: MutableList<PianoPiece>) {
            val chord = line ?: return
            val top = chord.indices.maxBy { chord[it].pitch.midi }
            chord.forEachIndexed { at, piece -> if (at != top) notes += piece }
            line = null
        }

        /** The pitch of a sounding note, a double sharp or flat by its sound; none for a rest or a note with no pitch. */
        private fun pitchOf(raw: RawNote): Pitch? {
            if (raw.rest || raw.step == null) return null
            // The line's own rule for a pitch; what the line reads as no pitch is, with a step written, a piano not read.
            val pitch = MusicXmlParser.pitchOf(raw.letter, raw.alter, raw.octave) ?: throw Unread("pitch")
            return if (pitch.alter.absoluteValue == 2) Pitch.of(pitch.midi) else pitch
        }
    }
}
