// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.engrave

import hr.bertlab.fluteassistant.domain.metronome.BeatStrength
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.BeamValue
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Line
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Measure
import hr.bertlab.fluteassistant.domain.score.Note
import hr.bertlab.fluteassistant.domain.score.NoteValue
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Pitched
import hr.bertlab.fluteassistant.domain.score.Rest
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.click
import hr.bertlab.fluteassistant.domain.tuner.Accidental

/**
 * The book's rules: writes a line into measures of a time signature as the child's book prints it (moved from `Bars` on
 * 2026-11-26, the rules not rethought; spec `2026-11-26-musicxml-score-model-design.md`). A bar is filled up to its end
 * (the last one as far as the line goes), and a note or a silence that runs past a bar line is split there into tied
 * pieces, the way written music does it. Inside a bar the pieces follow the beat (since 2026-11-25, the user's pick "3";
 * spec `2026-11-25-held-note-over-bar-design.md`): a piece that starts off the beat fills up to the next beat group
 * ([beatStarts]), and one that starts on it is the longest value that fits, a dotted quarter among them ([NoteValue]);
 * in x/8 it also ends inside its group or on a later group's start, so a half on the beat in 6/8 is a dotted quarter
 * tied to an eighth. A piece that starts off the eighths (since the sixteenths of 2026-11-25) first fills to the next
 * quarter beat in x/4 and 2/2, or to the next eighth in x/8, keeping the book's inner pulse. Notes shorter than a quarter
 * in one beat group are beamed, sixteenths with a second beam, and a sign is printed as sheet music does. What it writes
 * is stored in the score; the staff reads it back with no rule of its own ([StaffLine.of]).
 */
object Engraver {
    /** How long a bar of [time] is: a whole note for 4/4, a dotted half for 6/8. */
    fun bar(time: TimeSignature): Duration = time.click * time.beatsPerBar

    /**
     * Where each beat group of a bar of [time] starts, into the bar: every click in x/4 and 2/2 (a quarter, a half), and in
     * x/8 every strong or medium click ([TimeSignature.accents]): 6/8 3 + 3, 7/8 2 + 2 + 3, 3/8 one group. The split and
     * the beams follow them (since 2026-11-25).
     */
    fun beatStarts(time: TimeSignature): List<Duration> =
        time.accents.indices
            .filter { time.noteValue < 8 || time.accents[it] != BeatStrength.WEAK }
            .map { time.click * it }

    /** [items] put in order ([Line.order]) and written in [time]'s bars, at [tempo]. */
    fun write(items: List<LineItem>, time: TimeSignature, tempo: Int): Score = Score(time, tempo, measures(Line.order(items).items, time))

    /**
     * [score] with its line now [items] (in order), written again only from the bar the change reaches back to (spec,
     * "How a change reaches the page"): the bar in which the item before the first changed one begins (its slur, tie and
     * breath marks may change), walked back to a bar line that no tie and no silence runs over ([Line.cuts]). Every
     * measure before it is the object it was; the same line gives [score] itself.
     */
    fun replace(score: Score, items: List<LineItem>): Score {
        val old = score.line
        val common = minOf(old.items.size, items.size)
        val changed = (0 until common).firstOrNull { old.items[it] != items[it] } ?: common
        if (changed == old.items.size && changed == items.size) return score
        var measure = old.startMeasure.getOrElse(maxOf(changed - 1, 0)) { 0 }
        while (measure > 0 && old.cuts[measure] == null) measure--
        val cut = old.cuts.getOrNull(measure) ?: 0
        return score.copy(measures = score.measures.take(measure) + measures(items.drop(cut), score.time))
    }

    /** [score] when it is regular, else the score its line writes ([write]): what was read is kept, the writing is the app's. */
    fun regular(score: Score): Score = if (isRegular(score)) score else write(score.line.items, score.time, score.tempo)

    /**
     * [items], in order, written from a bar's start: each item's pieces per bar, a note's tied in order over bar lines
     * too, its sign on its first piece, a slur's start and stop on the first piece of its first and last note, a breath on
     * the last piece of the item before it, and the beams of each bar.
     */
    fun measures(items: List<LineItem>, time: TimeSignature): List<Measure> {
        val bar = Engraver.bar(time)
        val starts = beatStarts(time)
        val compound = time.noteValue == 8
        val measures = mutableListOf<Measure>()
        var notes = mutableListOf<Note>()
        var position = Duration.ZERO // into the current bar
        // The last sign on each staff place in the bar so far (sheet music's rule: a sharp holds to the bar's end).
        val placeSigns = mutableMapOf<Int, Accidental>()
        for ((index, item) in items.withIndex()) {
            val sound = when (item) {
                is Sounding -> item
                is Silence -> null
                Breath -> continue // written on the note before it
            }
            val next = items.getOrNull(index + 1)
            val slurredOn = (next as? Sounding)?.slurred == true
            val sign = sound?.let { signFor(it.pitch, placeSigns) }
            val pieces = mutableListOf<NoteValue>()
            val endsBar = mutableListOf<Boolean>()
            var left = item.duration
            while (left > Duration.ZERO) {
                val taken = minOf(left, bar - position)
                val part = if (sound != null) notePieces(position, taken, time) else piecesOf(position, taken, starts, bar, compound)
                pieces += part
                part.forEach { _ -> endsBar += false }
                left -= taken
                position += taken
                if (position == bar) {
                    endsBar[endsBar.lastIndex] = true
                    position = Duration.ZERO
                    placeSigns.clear()
                }
            }
            for (k in pieces.indices) {
                val first = k == 0
                val last = k == pieces.lastIndex
                val breath = last && next == Breath
                notes += if (sound == null) {
                    Rest(pieces[k], breath)
                } else {
                    Pitched(
                        sound.pitch, pieces[k],
                        tieStop = !first, tieStart = !last,
                        slurStop = first && sound.slurred && !slurredOn, slurStart = first && !sound.slurred && slurredOn,
                        accidental = sign.takeIf { first }, breath = breath,
                    )
                }
                if (endsBar[k]) {
                    measures += Measure(beamed(notes, time))
                    notes = mutableListOf()
                }
            }
        }
        if (notes.isNotEmpty()) measures += Measure(beamed(notes, time))
        return measures
    }

    /**
     * Whether [score] is one the app writes, a regular score: every measure but the last exactly full, the last holding
     * at least one note and not over full (an empty tune has no measure); a tie joining a note to the next written note,
     * of the same pitch, with no breath between them. (A rest has no tie, slur, beam or sign by its type, and a breath,
     * being a mark on a note, can neither open a tune nor stand beside another.)
     */
    private fun isRegular(score: Score): Boolean {
        val bar = bar(score.time)
        if (score.measures.dropLast(1).any { it.duration != bar }) return false
        val last = score.measures.lastOrNull()
        if (last != null && (last.notes.isEmpty() || last.duration > bar)) return false
        val notes = score.measures.flatMap { it.notes }
        for ((i, note) in notes.withIndex()) {
            if (note !is Pitched) continue
            val after = notes.getOrNull(i + 1) as? Pitched
            val before = notes.getOrNull(i - 1) as? Pitched
            if (note.tieStart && (note.breath || after == null || !after.tieStop || after.pitch != note.pitch)) return false
            if (note.tieStop && (before == null || !before.tieStart)) return false
        }
        return true
    }

    /**
     * [notes], one bar's, with their beams, as a book beams them (since 2026-11-25, the user's pick "3"): the pieces of
     * notes shorter than a quarter (eighths, sixteenths, dotted eighths) standing one after another in one beat group
     * ([beatStarts]): a beat in x/4, a half in 2/2, a group in x/8. A rest, a breath, a longer piece or the group's end
     * ends a beam; a piece left alone keeps its flag, so it is in none. The first beam runs `BEGIN`, `CONTINUE` … `END`
     * over a beam's pieces; sixteenths get a second beam ([secondBeam]).
     */
    private fun beamed(notes: List<Note>, time: TimeSignature): List<Note> {
        val starts = beatStarts(time)
        val groups = mutableListOf<List<Int>>()
        val at = mutableListOf<Duration>() // where each note stands in the bar
        val run = mutableListOf<Int>()
        var runGroup: Duration? = null
        fun end() {
            if (run.size >= 2) groups += run.toList()
            run.clear()
        }
        var position = Duration.ZERO
        for ((i, note) in notes.withIndex()) {
            at += position
            val group = starts.last { it <= position }
            if (note is Pitched && note.value.duration < NoteValue.QUARTER.duration) {
                if (group != runGroup) end()
                run += i
                runGroup = group
            } else {
                end()
            }
            if (note.breath) end()
            position += note.value.duration
        }
        end()
        if (groups.isEmpty()) return notes
        val beamed = notes.toMutableList()
        for (group in groups) {
            val second = secondBeam(group.map { notes[it].value }, group.map { at[it] }, time)
            group.forEachIndexed { k, i ->
                val first = when (k) {
                    0 -> BeamValue.BEGIN
                    group.lastIndex -> BeamValue.END
                    else -> BeamValue.CONTINUE
                }
                beamed[i] = (notes[i] as Pitched).copy(beams = listOfNotNull(first, second[k]))
            }
        }
        return beamed
    }

    /**
     * The sign of [pitch] written now in a bar whose places last carried [placeSigns], which it updates: a black note's
     * own sharp or flat, always; a natural on a white note whose place last carried a sharp or a flat; else none.
     */
    private fun signFor(pitch: Pitch, placeSigns: MutableMap<Int, Accidental>): Accidental? {
        val place = pitch.place
        val sign = pitch.sign
            ?: Accidental.NATURAL.takeIf { placeSigns[place] == Accidental.SHARP || placeSigns[place] == Accidental.FLAT }
        if (sign != null) placeSigns[place] = sign
        return sign
    }

    /**
     * The second beam over one beam's pieces of [lengths], standing [at] into their bar, as MusicXML writes it
     * ([BeamValue]; since 2026-11-25): sixteenths side by side inside one span (a quarter beat in x/4 and 2/2, the beat
     * group in x/8) are joined; a sixteenth with no sixteenth beside it in its span gets a hook one head wide, forward at
     * the beam's start, backward at its end, and between them forward when it starts on an eighth and backward off one
     * (a dotted eighth and a sixteenth: backward; a sixteenth and a dotted eighth: forward); any other piece has none.
     */
    private fun secondBeam(lengths: List<NoteValue>, at: List<Duration>, time: TimeSignature): List<BeamValue?> {
        val starts = beatStarts(time)
        fun span(k: Int): Duration = if (time.noteValue == 8) starts.last { it <= at[k] } else at[k] - at[k] % Duration.QUARTER
        fun sixteenth(k: Int) = lengths.getOrNull(k) == NoteValue.SIXTEENTH
        return lengths.indices.map { k ->
            val before = sixteenth(k - 1) && span(k - 1) == span(k)
            val after = sixteenth(k + 1) && span(k + 1) == span(k)
            when {
                !sixteenth(k) -> null
                before && after -> BeamValue.CONTINUE
                before -> BeamValue.END
                after -> BeamValue.BEGIN
                k == 0 -> BeamValue.FORWARD_HOOK
                k == lengths.lastIndex -> BeamValue.BACKWARD_HOOK
                at[k] % Duration.EIGHTH == Duration.ZERO -> BeamValue.FORWARD_HOOK
                else -> BeamValue.BACKWARD_HOOK
            }
        }
    }

    /**
     * The pieces of a note's part [length] long starting [from] into a bar of [time]: [piecesOf]'s, but for three rules
     * that write three bars of the child's book as printed (spec 2026-11-26, "The book's rules"; the user's "update rules
     * as suggested"), for notes in x/4 only. Positions are into the bar.
     * - R1a: a part that begins on the "and" of a beat and is exactly a quarter long is one quarter (L'il Liza Jane, bar
     *   3); in 4/4 only if it does not run past the middle of the bar.
     * - R1b: in 3/4, a part that begins on the "and" of a beat and is exactly a dotted quarter long is one dotted quarter
     *   (Cockles and Mussels, bar 2).
     * - R2: in 4/4, whatever stands on beat 2 (a part that begins there, or what is left of one that began before it) and
     *   runs past the middle of the bar is split at the middle, so beat 3 shows (I've Got Rhythm, bar 1); a part that
     *   begins on beat 2 and is exactly a half or a dotted half long stays whole (quarter, half, quarter).
     * A part that begins off the eighths first fills to the next quarter beat ([piecesOf]), so nothing left over lands
     * on an "and". Rests are written as before: a book does not print a quarter rest on the "and".
     */
    private fun notePieces(from: Duration, length: Duration, time: TimeSignature): List<NoteValue> {
        val bar = bar(time)
        val starts = beatStarts(time)
        val compound = time.noteValue == 8
        if (time.click == Duration.QUARTER) { // x/4
            val beat = Duration.QUARTER
            val middle = Duration.SIXTEENTH * (bar / Duration.SIXTEENTH / 2)
            val onTheAnd = from % beat == Duration.EIGHTH
            val runsPastMiddle = from < middle && from + length > middle
            if (onTheAnd && length == beat && !(time == TimeSignature.FOUR_FOUR && runsPastMiddle)) return listOf(NoteValue.QUARTER)
            if (onTheAnd && length == NoteValue.DOTTED_QUARTER.duration && time == TimeSignature.THREE_FOUR) return listOf(NoteValue.DOTTED_QUARTER)
            val standsOnBeatTwo = from > Duration.ZERO && from <= beat
            val wholeFromBeatTwo = from == beat && (length == NoteValue.HALF.duration || length == NoteValue.DOTTED_HALF.duration)
            if (time == TimeSignature.FOUR_FOUR && standsOnBeatTwo && runsPastMiddle && !wholeFromBeatTwo) {
                return piecesOf(from, middle - from, starts, bar, compound) + piecesOf(middle, from + length - middle, starts, bar, compound)
            }
        }
        return piecesOf(from, length, starts, bar, compound)
    }

    /**
     * The pieces of a part [length] long starting [from] into a bar [bar] long whose beat groups start at [starts]. Off
     * the eighths (on an odd sixteenth, since 2026-11-25): the longest values that fill up to the next
     * quarter beat in x/4 and 2/2, or the next eighth in a [compound] (x/8) bar, so the book's inner pulse shows; then as
     * below. Off a group's start: the longest values that fill up to the next one, or to the part's end if that comes
     * first. On one: the longest value that fits, and in a [compound] bar only one that ends inside its group or on a
     * later group's start, the bar's end counting as one.
     */
    private fun piecesOf(from: Duration, length: Duration, starts: List<Duration>, bar: Duration, compound: Boolean): List<NoteValue> {
        val pieces = mutableListOf<NoteValue>()
        val end = from + length
        var position = from
        while (position < end) {
            if (position % Duration.EIGHTH != Duration.ZERO) {
                val pulse = if (compound) Duration.EIGHTH else Duration.QUARTER
                val to = minOf(pulse * (position / pulse + 1), end)
                pieces += longestFirst(to - position)
                position = to
                continue
            }
            val next = starts.firstOrNull { it > position } ?: bar
            if (position !in starts) {
                val to = minOf(next, end)
                pieces += longestFirst(to - position)
                position = to
            } else {
                val value = NoteValue.entries.last {
                    val ends = position + it.duration
                    it.duration <= end - position && (!compound || ends <= next || ends in starts || ends == bar)
                }
                pieces += value
                position += value.duration
            }
        }
        return pieces
    }

    /** [length] as the longest values that fill it, longest first: six sixteenths are a dotted quarter, three a dotted eighth. */
    private fun longestFirst(length: Duration): List<NoteValue> {
        val pieces = mutableListOf<NoteValue>()
        var left = length
        while (left > Duration.ZERO) {
            val next = NoteValue.entries.last { it.duration <= left }
            pieces += next
            left -= next.duration
        }
        return pieces
    }
}
