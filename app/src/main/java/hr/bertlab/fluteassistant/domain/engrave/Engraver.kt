// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.engrave

import hr.bertlab.fluteassistant.domain.metronome.BeatStrength
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.BeamValue
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.Line
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Measure
import hr.bertlab.fluteassistant.domain.score.Note
import hr.bertlab.fluteassistant.domain.score.NoteValue
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Pitched
import hr.bertlab.fluteassistant.domain.score.Rest
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.bar
import hr.bertlab.fluteassistant.domain.score.click
import hr.bertlab.fluteassistant.domain.score.sum
import hr.bertlab.fluteassistant.domain.score.withMarks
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
    fun bar(time: TimeSignature): Duration = time.bar

    /**
     * Where each beat group of a bar of [time] starts, into the bar: every click in x/4 and 2/2 (a quarter, a half), and in
     * x/8 every strong or medium click ([TimeSignature.accents]): 6/8 3 + 3, 7/8 2 + 2 + 3, 3/8 one group. The split and
     * the beams follow them (since 2026-11-25).
     */
    fun beatStarts(time: TimeSignature): List<Duration> =
        time.accents.indices
            .filter { time.noteValue < 8 || time.accents[it] != BeatStrength.WEAK }
            .map { time.click * it }

    /**
     * [items] put in order ([Line.order]) and written in [time]'s bars, at [tempo], under [key] and after a [pickup]: a
     * first bar that long (since stage 2). A pickup is more than nothing and less than a bar; any other is none. It is
     * how long the first bar is, so a line that ends inside it has as pickup what it holds, and an empty one none: a
     * file can say no more ([Score.pickup] is read back from the first bar), and a book reads back as it was saved. Its
     * piano part is [piano], as it stands: a caller rewriting a score hands it that score's.
     */
    fun write(
        items: List<LineItem>,
        time: TimeSignature,
        tempo: Int,
        key: KeySignature = KeySignature.NONE,
        pickup: Duration = Duration.ZERO,
        piano: PianoPart = PianoPart.EMPTY,
    ): Score {
        val line = Line.order(items).items
        val held = line.map { it.duration }.sum()
        val kept = pickup.takeIf { it > Duration.ZERO && it < bar(time) }?.let { minOf(it, held) } ?: Duration.ZERO
        val score = Score(time, tempo, key = key, pickup = kept, piano = piano)
        return score.copy(measures = measures(line, time, key, score.startAt))
    }

    /**
     * [score] with its line now [items] (in order), written again only from the bar the change reaches back to (spec,
     * "How a change reaches the page"): the bar in which the item before the first changed one begins (its slur, tie and
     * breath marks may change), walked back to a bar line that no tie and no silence runs over ([Line.cuts]). Every
     * measure before it is the object it was; the same line gives [score] itself. The key signature and the pickup stay:
     * written from the first bar, the line starts [Score.startAt] into it.
     */
    fun replace(score: Score, items: List<LineItem>): Score {
        val old = score.line
        val common = minOf(old.items.size, items.size)
        val changed = (0 until common).firstOrNull { old.items[it] != items[it] } ?: common
        if (changed == old.items.size && changed == items.size) return score
        // A line that now ends inside the pickup's bar makes it that short ([write]): the whole tune, one bar, again.
        if (items.map { it.duration }.sum() < score.pickup) {
            return write(items, score.time, score.tempo, score.key, score.pickup, score.piano)
        }
        var measure = old.startMeasure.getOrElse(maxOf(changed - 1, 0)) { 0 }
        while (measure > 0 && old.cuts[measure] == null) measure--
        val cut = old.cuts.getOrNull(measure) ?: 0
        val from = if (measure == 0) score.startAt else Duration.ZERO
        return score.copy(measures = score.measures.take(measure) + measures(items.drop(cut), score.time, score.key, from))
    }

    /**
     * [score], read from a file, made one the app writes (since stage 2, spec `2026-11-26-musicxml-tunes-in-design.md`,
     * "Reading and the check"): every bar's notes keep their values, so where the file split a long note and tied it
     * stays; the rest is the app's. A tie start stays only on a note with no breath that the next written note goes on
     * at its pitch, which then has the stop. A note is slurred to the one before when a slur was open as it began and the
     * note before is a pitched note of another pitch with no breath on it (a rest ends a slur): a slur over a repeated
     * note is split there, one left open over a rest ends. The slur marks, the signs (under the key signature) and the
     * beams are then written as [measures] writes them, the pickup's bar counted from its place; breath marks stay. A
     * pickup that is not the first bar's length, or not shorter than a bar, is none. What it gives is regular when the
     * bars are full but the first and the last. The marks (since 2026-12-09) are each item's, as [Line.of] reads them from
     * the file's pieces, put where [measures] puts them ([hr.bertlab.fluteassistant.domain.score.Marks.onPiece]).
     */
    fun adopt(score: Score): Score {
        val bar = bar(score.time)
        val pickup = score.pickup.takeIf { it > Duration.ZERO && it < bar && score.measures.firstOrNull()?.duration == it } ?: Duration.ZERO
        val adopted = Score(score.time, score.tempo, key = score.key, pickup = pickup, piano = score.piano)
        val notes = score.measures.flatMap { it.notes }
        val tieStart = notes.indices.map { i ->
            val note = notes[i]
            // By the sound: a file's G♯ tied to A♭ is one note (since 2026-12-02, when a file began to keep its spelling).
            note is Pitched && note.tieStart && !note.breath && (notes.getOrNull(i + 1) as? Pitched)?.pitch?.midi == note.pitch.midi
        }
        // Which written notes begin a sounding item (not tied on), and whether that item is slurred to the one before.
        val begins = notes.indices.map { i -> notes[i] is Pitched && !(i > 0 && tieStart[i - 1]) }
        val slurred = BooleanArray(notes.size)
        var slurOpen = false
        for ((i, note) in notes.withIndex()) {
            if (note is Pitched) {
                val before = notes.getOrNull(i - 1)
                if (begins[i]) slurred[i] = slurOpen && before is Pitched && !before.breath && before.pitch.midi != note.pitch.midi
                if (note.slurStop) slurOpen = false
                if (note.slurStart) slurOpen = true
            } else {
                slurOpen = false
            }
            if (note.breath) slurOpen = false
        }
        // A note tied on is written as the note it goes on from, its head: one note, one spelling.
        var head: Pitch? = null
        val written = notes.indices.map { i ->
            when (val note = notes[i]) {
                is Rest -> note
                is Pitched -> {
                    if (begins[i]) head = note.pitch
                    val next = (i + 1 until notes.size).firstOrNull { begins[it] || notes[it] is Rest }
                    val slurredOn = next != null && begins[next] && slurred[next]
                    note.copy(
                        pitch = if (begins[i]) note.pitch else head ?: note.pitch,
                        tieStop = i > 0 && tieStart[i - 1],
                        tieStart = tieStart[i],
                        slurStop = begins[i] && slurred[i] && !slurredOn,
                        slurStart = begins[i] && !slurred[i] && slurredOn,
                        beams = emptyList(),
                        accidental = null,
                    )
                }
            }
        }
        // Each item's marks, as the line reads them from the file's pieces, put where the engraver puts them.
        val sizes = score.measures.map { it.notes.size }
        val (line, itemOf) = Line.withPieces(adopted.copy(measures = inBars(written, sizes)))
        val placed = written.indices.map { i ->
            val item = itemOf[i]
            val marks = line.items[item].marks.onPiece(first = i == 0 || itemOf[i - 1] != item, last = i == written.lastIndex || itemOf[i + 1] != item)
            written[i].let { note -> if (note.marks == marks) note else note.withMarks(marks) }
        }
        // Back into the file's bars, each with its signs (a place's sign holds to the bar's end) and its beams.
        var at = 0
        val measures = score.measures.mapIndexed { m, measure ->
            val placeSigns = mutableMapOf<Int, Int>()
            val inBar = measure.notes.indices.map { k ->
                val i = at + k
                val note = placed[i]
                if (note is Pitched && begins[i]) note.copy(accidental = signFor(note.pitch, score.key, placeSigns)) else note
            }
            at += measure.notes.size
            Measure(beamed(inBar, score.time, if (m == 0) adopted.startAt else Duration.ZERO))
        }
        return adopted.copy(measures = measures)
    }

    /** [notes] cut into bars of [sizes] notes each. */
    private fun inBars(notes: List<Note>, sizes: List<Int>): List<Measure> {
        var at = 0
        return sizes.map { size -> Measure(notes.subList(at, at + size)).also { at += size } }
    }

    /**
     * A silence [length] long that starts [from] into a bar of [time], written as the app writes rests (since stage 2: a
     * file's whole-bar rest and its `forward` in the line's voice); within one bar: one that would end past its bar's
     * end is refused (`IllegalArgumentException`).
     */
    fun rests(from: Duration, length: Duration, time: TimeSignature): List<NoteValue> = piecesOf(from, length, time)

    /**
     * [score] when it is regular, else the score its line writes ([write]) under its key signature and after its pickup:
     * what was read is kept, the writing is the app's.
     */
    fun regular(score: Score): Score =
        if (isRegular(score)) score else write(score.line.items, score.time, score.tempo, score.key, score.pickup, score.piano)

    /**
     * [items], in order, written [startAt] into a bar (none: from its start): each item's pieces per bar, a note's tied in
     * order over bar lines too, its sign on its first piece ([signFor], under [key]), a slur's start and stop on the first
     * piece of its first and last note, a breath on the last piece of the item before it, the item's marks where a book
     * prints them ([hr.bertlab.fluteassistant.domain.score.Marks.onPiece]: the fermata on its last piece, the rest on its first), and the beams of each bar.
     */
    private fun measures(items: List<LineItem>, time: TimeSignature, key: KeySignature, startAt: Duration): List<Measure> {
        val bar = bar(time)
        val measures = mutableListOf<Measure>()
        var notes = mutableListOf<Note>()
        var position = startAt // into the current bar
        var barStart = startAt // where the current bar's first note stands: the pickup's place in the first bar
        // The alter of the last sign on each staff place in the bar so far (sheet music's rule: a sign holds to the bar's end).
        val placeSigns = mutableMapOf<Int, Int>()
        for ((index, item) in items.withIndex()) {
            val sound = when (item) {
                is Sounding -> item
                is Silence -> null
                Breath -> continue // written on the note before it
            }
            val next = items.getOrNull(index + 1)
            val slurredOn = (next as? Sounding)?.slurred == true
            val sign = sound?.let { signFor(it.pitch, key, placeSigns) }
            val pieces = mutableListOf<NoteValue>()
            val endsBar = mutableListOf<Boolean>()
            var left = item.duration
            while (left > Duration.ZERO) {
                val taken = minOf(left, bar - position)
                val part = if (sound != null) notePieces(position, taken, time) else piecesOf(position, taken, time)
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
                val marks = item.marks.onPiece(first, last)
                notes += if (sound == null) {
                    Rest(pieces[k], breath, marks)
                } else {
                    Pitched(
                        sound.pitch, pieces[k],
                        tieStop = !first, tieStart = !last,
                        slurStop = first && sound.slurred && !slurredOn, slurStart = first && !sound.slurred && slurredOn,
                        accidental = sign.takeIf { first }, breath = breath, marks = marks,
                    )
                }
                if (endsBar[k]) {
                    measures += Measure(beamed(notes, time, barStart))
                    notes = mutableListOf()
                    barStart = Duration.ZERO
                }
            }
        }
        if (notes.isNotEmpty()) measures += Measure(beamed(notes, time, barStart))
        return measures
    }

    /**
     * Whether [score] is one the app writes, a regular score: a pickup more than nothing and less than a bar, or none,
     * and with one the first measure exactly that long, the last too ([write]); every measure but the last exactly full,
     * the first full at the pickup's length when there is one; the last holding
     * at least one note and not over full (an empty tune has no measure); a tie joining a note to the next written note,
     * of the same pitch, with no breath between them. (A rest has no tie, slur, beam or sign by its type, and a breath,
     * being a mark on a note, can neither open a tune nor stand beside another.)
     */
    internal fun isRegular(score: Score): Boolean {
        val bar = bar(score.time)
        if (score.pickup < Duration.ZERO || score.pickup >= bar) return false
        if (score.pickup > Duration.ZERO && score.measures.firstOrNull()?.duration != score.pickup) return false
        if (score.measures.dropLast(1).withIndex().any { (m, it) -> it.duration != score.fullAt(m) }) return false
        val last = score.measures.lastOrNull()
        if (last != null && (last.notes.isEmpty() || last.duration > score.fullAt(score.measures.lastIndex))) return false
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
     * over a beam's pieces; sixteenths get a second beam ([secondBeam]). The bar's first note stands [from] into it: a
     * pickup's bar is the end of a full one.
     */
    private fun beamed(notes: List<Note>, time: TimeSignature, from: Duration): List<Note> {
        val starts = beatStarts(time)
        val groups = mutableListOf<List<Int>>()
        val at = mutableListOf<Duration>() // where each note stands in the bar
        val run = mutableListOf<Int>()
        var runGroup: Duration? = null
        fun end() {
            if (run.size >= 2) groups += run.toList()
            run.clear()
        }
        var position = from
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
     * The signs of [pitches] under [key] as if they were one bar (since 2026-12-03, for the notes tab's scales game,
     * whose running staff has no bar lines): [signFor]'s rule over one fresh bar, so a natural follows a sign on the
     * same place (the melodic minor coming down: G natural after G sharp) and a note that is not the key's is signed
     * every time. Whatever order and however many are drawn at once, a note's sign is the round's, never the window's.
     */
    fun signsInOneBar(pitches: List<Pitch>, key: KeySignature): List<Accidental?> {
        val placeSigns = mutableMapOf<Int, Int>()
        return pitches.map { signFor(it, key, placeSigns) }
    }

    /**
     * The sign of [pitch] written now under [key] in a bar whose places last carried signs for the alters in
     * [placeSigns], which it updates (the app's rule of 2026-11-16 under a key signature, stage 2: a sign every time,
     * more than a book prints and never wrong). A sign is written when the pitch's alter is not the key's for its letter,
     * or when the last sign on its place in this bar was for another alter: ♯ for 1, ♭ for −1, ♮ for 0. With no key
     * signature: a black note's own sharp or flat always, a natural on a white note whose place last carried a sharp or
     * a flat, else none.
     */
    private fun signFor(pitch: Pitch, key: KeySignature, placeSigns: MutableMap<Int, Int>): Accidental? {
        val place = pitch.place
        val last = placeSigns[place]
        if (pitch.alter == key.alterOf(pitch.letter) && (last == null || last == pitch.alter)) return null
        val sign = pitch.sign ?: Accidental.NATURAL.takeIf { pitch.alter == 0 } ?: return null
        placeSigns[place] = pitch.alter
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
        if (time.click == Duration.QUARTER) { // x/4
            val beat = Duration.QUARTER
            val middle = Duration.SIXTEENTH * (bar(time) / Duration.SIXTEENTH / 2)
            val onTheAnd = from % beat == Duration.EIGHTH
            val runsPastMiddle = from < middle && from + length > middle
            if (onTheAnd && length == beat && !(time == TimeSignature.FOUR_FOUR && runsPastMiddle)) return listOf(NoteValue.QUARTER)
            if (onTheAnd && length == NoteValue.DOTTED_QUARTER.duration && time == TimeSignature.THREE_FOUR) return listOf(NoteValue.DOTTED_QUARTER)
            val standsOnBeatTwo = from > Duration.ZERO && from <= beat
            val wholeFromBeatTwo = from == beat && (length == NoteValue.HALF.duration || length == NoteValue.DOTTED_HALF.duration)
            if (time == TimeSignature.FOUR_FOUR && standsOnBeatTwo && runsPastMiddle && !wholeFromBeatTwo) {
                return piecesOf(from, middle - from, time) + piecesOf(middle, from + length - middle, time)
            }
        }
        return piecesOf(from, length, time)
    }

    /**
     * The pieces of a part [length] long starting [from] into a bar of [time], whose beat groups start at
     * [beatStarts]. Off the eighths (on an odd sixteenth, since 2026-11-25): the longest values that fill up to the next
     * quarter beat in x/4 and 2/2, or the next eighth in a compound (x/8) bar, so the book's inner pulse shows; then as
     * below. Off a group's start: the longest values that fill up to the next one, or to the part's end if that comes
     * first. On one: the longest value that fits, and in a compound bar only one that ends inside its group or on a
     * later group's start, the bar's end counting as one. The part ends within its bar: past the bar's end no beat group
     * starts and the walk would never move on, so one that does not is refused (the review of 2026-11-28).
     */
    private fun piecesOf(from: Duration, length: Duration, time: TimeSignature): List<NoteValue> {
        val starts = beatStarts(time)
        val bar = bar(time)
        require(from + length <= bar) { "a part ends within its bar: ${from / Duration.SIXTEENTH} and ${length / Duration.SIXTEENTH} sixteenths in $time" }
        val compound = time.noteValue == 8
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
