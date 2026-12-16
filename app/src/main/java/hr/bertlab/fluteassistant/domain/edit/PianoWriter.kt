// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.edit

import hr.bertlab.fluteassistant.domain.edit.ScoreWriter.Companion.HOLD_REJOIN_MS
import hr.bertlab.fluteassistant.domain.edit.ScoreWriter.Companion.MAX_ITEMS
import hr.bertlab.fluteassistant.domain.edit.ScoreWriter.Companion.WRITING_PULSE
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoStep
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Score

/**
 * The piano's key under a finger: the note it wrote and sounds ([midi]), or null for the rest key; when its note or silence
 * starts in the part ([start]; null at the cap, the time limit or the latest end, where a press sounds and adds nothing); the
 * letter key itself ([key], 0 = C to 6 = B, null for the rest key), which stays the same when a pill renames it.
 * [replaces]: its step took the place of the one chosen. [base]: the time its silence has besides this hold, when the rest
 * key makes a silence beside it longer.
 */
data class PianoHeld(
    val midi: Int?,
    val start: PianoTime?,
    val key: Int?,
    val replaces: Boolean = false,
    val base: PianoTime = PianoTime.ZERO,
) {
    /** Whether the key is the rest key. */
    val isRest: Boolean get() = midi == null
}

/**
 * Writes the piano's part with the flute's keys (since stage 2 of the piano, spec `2026-12-08-flute-piano-design.md`, "Writing
 * it (stage 2)"; plan `2026-12-09-flute-piano-write-it.md`, Task 2): the flute's rules for a hold ([ScoreWriter]'s class
 * comment: the sixteenth that grows at [WRITING_PULSE] into one of six lengths, the newest press winning, the rejoin window,
 * the rest key adding to its silence, the ♯♭ key, the octave, the cap), on the piano's own time. Since 2026-12-15 (spec
 * `2026-12-15-piano-caret-design.md`, "The piano's caret" and "Keys on the piano") the keys write as the flute's do: at a
 * [caret] between the part's steps, which the taps of the stage place by the flute's table ([tapStep], [placeCaret],
 * [caretToEnd], [CaretTaps]), or in the chosen step's place. Its differences:
 *
 * - The part is timed notes that may overlap, so one rule says what moves (a private function, `changed`): every note
 *   struck where the change ends or later moves by the time it added or took, and the part's end with it; a note struck
 *   before keeps its start and its length, even one that rings across the caret ([PianoPart.of] still cuts a note where its
 *   key in its hand is struck again).
 * - A letter's note is struck at the caret's time (the start of the step after it, the part's end at the end); its hand is
 *   [PianoKeys.handOf] its note's. The rest key adds a silence there, which cuts a note still sounding there, or makes a
 *   silence beside the caret longer ([PianoHeld.base]). On a chosen step either takes the step's place and its time (to the
 *   next step's start): a note over the notes struck earlier that still sound, a silence that cuts them; the choice ends when
 *   the key is let go. Every length a hold grows to is worked out from the part as it was at the press, so a length that comes
 *   round to a sixteenth puts every later note back, and a bounce of the key goes on from that same part.
 * - [erase] takes the chosen step, or the step before the caret, whole and with its time: the notes struck at its start go
 *   and everything after it moves back (a note struck earlier that rings into it keeps its length).
 * - The cap counts the part's steps ([PianoPart.steps]): a press with nothing chosen that would add one past [MAX_ITEMS]
 *   sounds and adds nothing (one press can add more than one, where a note struck earlier no longer covers a gap after it);
 *   the rest key making a silence longer adds none and is taken there, and a chosen step is changed at the cap too.
 * - Nothing begins at the time limit ([PianoPart.LIMIT], since 2026-12-10, the review of the piano's keys: a book's reader
 *   keeps no note that does): a press at the limit sounds and adds nothing, as at the cap, so at the end once the part ends
 *   there. In the middle (the caret before the end, or a step chosen) it does too when the part's last strike plus the hold's
 *   top ([ScoreWriter.holdTop]) reaches the limit, or its end plus the top would pass [PianoPart.LATEST_END], where a book's
 *   reader ends a part: so no change moves a note or the end past them. A note or silence begun before the limit is held
 *   whole, so what the keys write ends at most a whole note past it.
 * - There is no ⌒ and no breath.
 *
 * The part is the [ScoreWriter]'s ([ScoreWriter.score]'s piano, never a copy), and every change goes through
 * [ScoreWriter.piano], so a book, a file or a new beat has one owner. When the part changes under it by anything else, or
 * another book is opened ([ScoreWriter.opened]: two books with no piano have the same empty part), the key held, a waiting
 * sign, the chosen step and the rejoin window are dropped and the caret goes to the end, so nothing of the old part is
 * written into the new one. Pure Kotlin and clock-free, as the flute's writer.
 */
class PianoWriter(private val writer: ScoreWriter) {

    /** The piano's part: the writer's score's. */
    val part: PianoPart get() = synced().piano

    /** The key held now; null when none. */
    val held: PianoHeld? get() = synced().let { hold?.held }

    /** The next letter key pressed writes its black note ([sign]). */
    val signWaiting: Boolean get() = synced().let { signed }

    /**
     * The step chosen for the keys to change ([tapStep]), an index into [part]'s steps; null when none. Kept by when the step
     * starts, so it stays on its step while a key held on it makes the steps after it more or fewer.
     */
    val selected: Int? get() = synced().let { score -> chosen?.let { at -> score.piano.steps.indexOfFirst { it.start == at }.takeIf { it >= 0 } } }

    /**
     * Where the caret stands, a place between [part]'s steps as [ScoreWriter.caret]: 0 before the first, the number of steps
     * at the end. Always in range, and right after the chosen step while one is chosen. Kept by the start of the step before
     * it, so it stays right after that step while the steps after it move, and at the end it stays at the end. Never saved.
     */
    val caret: Int get() = synced().piano.steps.let { steps -> steps.indexOfLast { it.start <= caretAfter } + 1 }

    /** The octave the letter keys write in, 2 to 5 ([chooseOctave]); the first is [PianoKeys.FIRST_OCTAVE]. Not stored. */
    var octave: Int = PianoKeys.FIRST_OCTAVE
        private set

    /**
     * A key's hold: what [held] shows, and the change its key makes ([changed]) on the part as it was at the press
     * ([before]): at [at] (the caret's time, or the chosen step's start) it takes the place of [taken] of the part's time (the
     * chosen step's; nothing at the caret).
     */
    private data class Hold(val held: PianoHeld, val before: PianoPart, val at: PianoTime, val taken: PianoTime)

    /** The key the finger let go of last, while a press of it may still go on with its [hold]. */
    private data class LetGo(val hold: Hold, val pressedAt: Long, val at: Long)

    private var hold: Hold? = null

    /** When the chosen step starts; null when none is chosen. */
    private var chosen: PianoTime? = null

    /**
     * The caret, as a time: right after the last step that starts at or before it, so after the same step while the steps
     * after it move, and after the step that now holds its time if that one is gone. [BEFORE_FIRST]: before the first step.
     * [END]: after the last, however the part grows; a caret at the end is always [END] ([place]).
     */
    private var caretAfter = END
    private var signed = false
    private var pressedAt = 0L
    private var letGo: LetGo? = null

    /** The part this writer last wrote or saw: another one under it means another book. */
    private var seen: PianoPart = writer.score.piano

    /** [ScoreWriter.opened] when this writer last looked: another book opened under it, its piano empty as the last one's too. */
    private var seenOpened: Int = writer.opened

    /** The note a press of the letter key [key] writes now: its own in the chosen octave, or its black note while the sign waits (null: none). */
    fun writes(key: Int): Int? = PianoKeys.inOctave(key, signWaiting, octave)

    /** Whether a press of the letter key [key] at [now] would be taken: as [ScoreWriter.takes]. */
    fun takes(key: Int, now: Long): Boolean = rejoinable(key, now) != null || writes(key) != null

    /**
     * The letter key [key] (null: the rest key) went down at [now]: as [ScoreWriter.press], its note or silence goes in at the
     * caret, or in the chosen step's place, a sixteenth that grows, and the caret stands right after it. Null for a key not
     * taken.
     */
    fun press(key: Int?, now: Long): ScoreWriter.Press? {
        synced()
        rejoinable(key, now)?.let { return goOn(it, now) }
        val midi = if (key == null) null else writes(key) ?: return null
        val ended = release(now)
        letGo = null
        if (midi != null) signed = false
        pressedAt = now
        hold = holdOf(midi, key)
        grow(HoldLength.SIXTEENTH)
        return ScoreWriter.Press(ended, rejoinGapMs = null, elapsedMs = 0)
    }

    /**
     * The hold a press of the key [key] (its note [midi]; null: the rest key) begins on the part as it is now: in the chosen
     * step's place, else at the caret. A press adds nothing that would begin at the time limit; or in the middle could, at
     * the hold's top ([ScoreWriter.holdTop]), strike a note at the limit or end the part past [PianoPart.LATEST_END]; or with
     * nothing chosen would add a step past the cap.
     */
    private fun holdOf(midi: Int?, key: Int?): Hold {
        val part = writer.score.piano
        val steps = part.steps
        val step = selected?.let(steps::get)
        val at = step?.start ?: steps.getOrNull(caret)?.start ?: part.end
        val taken = step?.let { it.end - it.start } ?: PianoTime.ZERO
        val sixteenth = PianoTime.of(HoldLength.SIXTEENTH.duration)
        val next = changed(part, at, taken, sixteenth, midi)
        val top = PianoTime.of(writer.holdTop.duration)
        val lastStrike = part.notes.lastOrNull()?.start ?: PianoTime.ZERO
        val middle = step != null || caret < steps.size
        val refused = at >= PianoPart.LIMIT ||
            middle && (lastStrike + top >= PianoPart.LIMIT || part.end + top > PianoPart.LATEST_END) ||
            step == null && next.steps.size > maxOf(MAX_ITEMS, steps.size)
        if (refused) return Hold(PianoHeld(midi, start = null, key = key), part, at, taken)
        val written = next.steps.last { it.start <= at }
        val base = if (midi == null) written.end - written.start - sixteenth else PianoTime.ZERO
        return Hold(PianoHeld(midi, written.start, key, replaces = step != null, base = base), part, at, taken)
    }

    /** The key let go of ([again]) is down again at [now], and its hold goes on, from the part as it was at its press: as the flute's. */
    private fun goOn(again: LetGo, now: Long): ScoreWriter.Press {
        letGo = null
        val gap = now - again.at
        val elapsed = now - again.pressedAt
        pressedAt = again.pressedAt
        hold = again.hold
        grow(HoldLength.of(elapsed, WRITING_PULSE, writer.holdTop)) // the step chosen again, if it changed one, and the caret after it
        return ScoreWriter.Press(ended = null, rejoinGapMs = gap, elapsedMs = elapsed)
    }

    /**
     * The held key's note or silence reached [length]: the part is the one its press found, with the change made at that
     * length (by the one rule of what moves), never the last length's. The step it writes is chosen while it changes the
     * chosen one, and the caret stands right after it. Nothing at the cap or the time limit.
     */
    fun grow(length: HoldLength) {
        synced()
        val hold = hold ?: return
        val start = hold.held.start ?: return
        put(changed(hold.before, hold.at, hold.taken, PianoTime.of(length.duration), hold.held.midi))
        val steps = writer.score.piano.steps
        if (hold.held.replaces) chosen = start
        place(steps.indexOfFirst { it.start == start } + 1, steps)
    }

    /** The held key was let go at [now]: its note or silence takes the length [heldMs] makes. Null when no key is held. */
    fun release(now: Long, heldMs: Long = (now - pressedAt).coerceAtLeast(0)): ScoreWriter.Ended? {
        synced()
        val hold = hold ?: return null
        val length = HoldLength.of(heldMs, WRITING_PULSE, writer.holdTop)
        grow(length)
        this.hold = null
        val key = hold.held
        if (key.replaces) chosen = null // the key that changed the chosen step lets the choice go; the caret stays after it
        letGo = LetGo(hold, pressedAt, at = now)
        val added = key.start != null
        // Written before the end, as the flute's: a step that is not the part's last.
        val inserted = added && !key.replaces && caret < writer.score.piano.steps.size
        return ScoreWriter.Ended(key.midi, heldMs, length, added = added, replaced = key.replaces, inserted = inserted)
    }

    /**
     * A tap on the step at [index] of the piano's part, by the flute's table ([CaretTaps]; as [ScoreWriter.tapStep]): the
     * caret goes right after it; a step the caret already stands after, with nothing chosen, is chosen; the chosen step is
     * let go, and another step while one is chosen chooses nothing, the caret after the tapped one either way. Refused
     * (false, nothing changes) while a key is held or for a step not in the part. A waiting sign stays; the rejoin window
     * ends. A tap on a bar line after a step, the last one at the piano's end too, is the tap on that step (since 2026-12-15):
     * its index comes here.
     */
    fun tapStep(index: Int): Boolean {
        val steps = synced().piano.steps
        if (hold != null || index !in steps.indices) return false
        val tapped = CaretTaps.tap(index, selected, caret)
        letGo = null
        chosen = tapped.selected?.let { steps[it].start }
        place(tapped.caret, steps)
        return true
    }

    /**
     * The caret at [at], kept in the part, and nothing chosen: the clef's tap (0) and the stage beside the steps (the end).
     * Refused (false) while a key is held. The rejoin window ends, so no key goes on with a hold at the old place. As
     * [ScoreWriter.placeCaret].
     */
    fun placeCaret(at: Int): Boolean {
        val steps = synced().piano.steps
        if (hold != null) return false
        chosen = null
        letGo = null
        place(at, steps)
        return true
    }

    /** The caret at the end and nothing chosen, for writing opened. Nothing while a key is held. As [ScoreWriter.caretToEnd]. */
    fun caretToEnd() {
        synced()
        if (hold != null) return
        chosen = null
        caretAfter = END
    }

    /**
     * Lets the chosen step go; says whether one was chosen. The caret stays right after it. Nothing while a key is held. As
     * [ScoreWriter.unselect].
     */
    fun unselect(): Boolean {
        synced()
        return (hold == null && chosen != null).also {
            if (it) {
                chosen = null
                letGo = null
            }
        }
    }

    /** A tap of the ♯♭ key: as the flute's ([ScoreWriter.sign]). */
    fun sign(): Boolean {
        synced()
        signed = !signed
        letGo = null
        return signed
    }

    /** A tap of an octave pill: the letter keys write in [octave] (true); the chosen one again, or one not offered, changes nothing (false). */
    fun chooseOctave(octave: Int): Boolean {
        if (octave == this.octave || octave !in PianoKeys.OCTAVES) return false
        this.octave = octave
        forget()
        return true
    }

    /**
     * The sponge: the chosen step erased, and the choice with it, or else the step before the caret, a backspace; whole, the
     * notes struck at its start with its time, what comes after it moving back (by the one rule of what moves). The caret
     * then stands where the step was, after the one silence two make where they meet. A waiting sign goes first, and nothing
     * is erased; refused while a key is held, with nothing in the part or, with nothing chosen, the caret at 0. As
     * [ScoreWriter.erase].
     */
    fun erase(): ScoreWriter.Erase {
        synced()
        val dropped = dropWaiting()
        val part = writer.score.piano
        if (dropped.any || hold != null || part.isEmpty) return ScoreWriter.Erase(dropped, erased = false)
        val choice = selected
        val index = choice ?: (caret - 1)
        if (index < 0) return ScoreWriter.Erase(dropped, erased = false)
        letGo = null // the step let go of last may be the one erased
        val step = part.steps[index]
        put(changed(part, step.start, step.end - step.start, PianoTime.ZERO, midi = null))
        chosen = null
        place(index, writer.score.piano.steps) // the steps before it keep their starts
        return ScoreWriter.Erase(dropped, erased = true, selected = choice != null)
    }

    /** Something other than the finger acted on the part: no press goes on with the key let go of before. */
    fun forget() {
        synced()
        letGo = null
    }

    /** Drops a waiting sign, for what takes the tab from the keys; says what waited. The piano has no join. */
    fun dropWaiting(): ScoreWriter.Dropped {
        synced()
        return ScoreWriter.Dropped(sign = signed.also { signed = false })
    }

    /** [next] written through the score's writer when it changed. */
    private fun put(next: PianoPart) {
        if (next == writer.score.piano) return
        writer.piano(next)
        seen = next
    }

    /** The caret between the steps [at] - 1 and [at] of [steps], kept in range: [END] at the end, and on an empty part 0 is the end. */
    private fun place(at: Int, steps: List<PianoStep>) {
        caretAfter = when {
            at >= steps.size -> END
            at <= 0 -> BEFORE_FIRST
            else -> steps[at - 1].start
        }
    }

    /** The score, after dropping what belonged to a part that is no longer under the writer. */
    private fun synced(): Score {
        val score = writer.score
        if (score.piano !== seen || writer.opened != seenOpened) {
            seen = score.piano
            seenOpened = writer.opened
            hold = null
            signed = false
            letGo = null
            chosen = null
            caretAfter = END
        }
        return score
    }

    /** The hold a press of the key [key] at [now] goes on with, as the flute's: null for a new note or silence. */
    private fun rejoinable(key: Int?, now: Long): LetGo? {
        synced()
        val last = letGo ?: return null
        if (last.hold.held.key != key || hold != null) return null
        return if (now - last.at <= HOLD_REJOIN_MS) last else null
    }

    private companion object {
        /** [caretAfter] before the first step: no step starts at or before it. */
        val BEFORE_FIRST = PianoTime(-1)

        /** [caretAfter] at the end: every step starts at or before it. */
        val END = PianoTime(Int.MAX_VALUE)

        /**
         * The one rule of what moves (spec `2026-12-15-piano-caret-design.md`, "Keys on the piano"; nothing else decides it):
         * [part] with [taken] of its time from [at] (a chosen or an erased step's, whose notes struck at [at] go; nothing at
         * the caret) given to [length] of the note [midi] struck at [at], or of silence (null), or to nothing (no [length]:
         * the sponge). Every note struck where that time ended or later moves by [length] less [taken], and the part's end
         * with it; a note struck before keeps its start and its length, but a silence cuts one still sounding at [at] there.
         * [PianoPart.of] still cuts a note where its key in its hand is struck again.
         */
        fun changed(part: PianoPart, at: PianoTime, taken: PianoTime, length: PianoTime, midi: Int?): PianoPart {
            val from = at + taken
            val by = length - taken
            val notes = part.notes.mapNotNull { note ->
                when {
                    note.start >= from -> note.copy(start = note.start + by)
                    note.start == at -> null
                    midi == null && length > PianoTime.ZERO && note.start < at && note.end > at -> note.copy(length = at - note.start)
                    else -> note
                }
            }
            val struck = midi?.let { PianoNote(Pitch.of(it), at, length, PianoKeys.handOf(it)) }
            return PianoPart.of(notes + listOfNotNull(struck), part.end + by)
        }
    }
}
