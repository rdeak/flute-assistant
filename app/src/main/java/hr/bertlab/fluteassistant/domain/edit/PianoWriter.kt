// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.edit

import hr.bertlab.fluteassistant.domain.edit.ScoreWriter.Companion.HOLD_REJOIN_MS
import hr.bertlab.fluteassistant.domain.edit.ScoreWriter.Companion.MAX_ITEMS
import hr.bertlab.fluteassistant.domain.edit.ScoreWriter.Companion.WRITING_PULSE
import hr.bertlab.fluteassistant.domain.perform.Playback
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Score

/**
 * The piano's key under a finger: the note it wrote and sounds ([midi]), or null for the rest key; when its note or silence
 * starts in the part ([start]; null at the cap or the time limit, where a press sounds and adds nothing); the letter key itself ([key], 0 = C to
 * 6 = B, null for the rest key), which stays the same when a pill renames it. [replaces]: its step took the place of the one
 * chosen. [base]: the length its silence had before this hold, when the rest key makes the silence the part ends in longer.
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
 * the rest key going on with its silence, the ♯♭ key, the octave, the cap), on the piano's own time. Its differences:
 *
 * - A letter's note is struck after everything has ended, at the part's end, and the part ends with it; the hand is
 *   [PianoKeys.handOf] its note's.
 * - The rest key adds a silence at the end, and makes a silence the part already ends in longer ([PianoHeld.base]).
 * - The cap counts the part's steps ([PianoPart.steps]): a press that would add one past [MAX_ITEMS] sounds and adds
 *   nothing; the rest key making the last silence longer adds none and is taken there.
 * - Nothing begins at the time limit ([PianoPart.LIMIT], since 2026-12-10, the review of the piano's keys: a book's reader
 *   keeps no note that does): once the part ends there, a press sounds and adds nothing, the rest key's too, as at the cap.
 *   A note or silence begun before it is held whole, so what the keys write ends at most a whole note past it.
 * - [erase] takes the last step whole: the notes struck at its start, the part ending at its start (a note struck earlier
 *   that rings past it keeps its length).
 * - There is no ⌒ and no breath.
 *
 * The part is the [ScoreWriter]'s ([ScoreWriter.score]'s piano, never a copy), and every change goes through
 * [ScoreWriter.piano], so a book, a file or a new beat has one owner. When the part changes under it by anything else, or
 * another book is opened ([ScoreWriter.opened]: two books with no piano have the same empty part), the key held, a waiting
 * sign, the chosen step and the rejoin window are dropped, so nothing of the old part is written into the new one. Pure
 * Kotlin and clock-free, as the flute's writer.
 */
class PianoWriter(private val writer: ScoreWriter) {

    /** The piano's part: the writer's score's. */
    val part: PianoPart get() = synced().piano

    /** The key held now; null when none. */
    val held: PianoHeld? get() = synced().let { heldKey }

    /** The next letter key pressed writes its black note ([sign]). */
    val signWaiting: Boolean get() = synced().let { signed }

    /**
     * The step chosen for the keys to change ([select]), an index into [part]'s steps; null when none. Kept by when the step
     * starts, so it stays on its step while a key held on it makes the steps after it more or fewer.
     */
    val selected: Int? get() = synced().let { score -> chosen?.let { at -> score.piano.steps.indexOfFirst { it.start == at }.takeIf { it >= 0 } } }

    /** The octave the letter keys write in, 2 to 5 ([chooseOctave]); the first is [PianoKeys.FIRST_OCTAVE]. Not stored. */
    var octave: Int = PianoKeys.FIRST_OCTAVE
        private set

    /** The key the finger let go of last, while a press of it may still go on with its hold; [floor], its [heldFloor]. */
    private data class LetGo(val key: PianoHeld, val pressedAt: Long, val at: Long, val length: HoldLength, val floor: PianoTime)

    private var heldKey: PianoHeld? = null

    /** When the chosen step starts; null when none is chosen. */
    private var chosen: PianoTime? = null

    /**
     * The end the part keeps while the held key's note grows: where the part ended when a note took a chosen step's place
     * (a longer one rings on past it, a shorter one leaves it), the note's own start when it was added at the end.
     */
    private var heldFloor = PianoTime.ZERO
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

    /** The letter key [key] (null: the rest key) went down at [now]: as [ScoreWriter.press]. Null for a key not taken. */
    fun press(key: Int?, now: Long): ScoreWriter.Press? {
        synced()
        rejoinable(key, now)?.let { return goOn(it, now) }
        val midi = if (key == null) null else writes(key) ?: return null
        val ended = release(now)
        letGo = null
        if (midi != null) signed = false
        pressedAt = now
        val part = writer.score.piano
        chosen?.let { at -> return change(at, midi, key, ended) }
        val sounded = soundsUntil(part)
        // The rest key on a part that ends in a silence makes that silence longer; anything else starts at the end.
        val longer = midi == null && part.end > sounded
        if (part.end >= PianoPart.LIMIT || !longer && part.steps.size + 1 > MAX_ITEMS) {
            heldKey = PianoHeld(midi, start = null, key = key)
            return ScoreWriter.Press(ended, rejoinGapMs = null, elapsedMs = 0)
        }
        val start = if (longer) sounded else part.end
        heldKey = PianoHeld(midi, start, key, base = if (longer) part.end - sounded else PianoTime.ZERO)
        heldFloor = start
        grow(HoldLength.SIXTEENTH)
        return ScoreWriter.Press(ended, rejoinGapMs = null, elapsedMs = 0)
    }

    /**
     * A key on the step chosen at [at], at the cap too: a letter's note ([midi]) is struck there in place of the notes struck
     * there, a sixteenth that grows, over the notes struck earlier that still sound, and the choice ends when it is let go;
     * the rest key makes the step a silence at once ([silence]) and ends the choice, and its hold writes nothing. A letter
     * on a step that begins at the time limit (a file's silence after a note that rings past it) sounds and changes nothing.
     */
    private fun change(at: PianoTime, midi: Int?, key: Int?, ended: ScoreWriter.Ended?): ScoreWriter.Press {
        if (midi == null) {
            silence(at)
            heldKey = PianoHeld(null, start = null, key = null, replaces = true)
        } else if (at >= PianoPart.LIMIT) {
            heldKey = PianoHeld(midi, start = null, key = key)
        } else {
            heldKey = PianoHeld(midi, at, key, replaces = true)
            heldFloor = writer.score.piano.end
            grow(HoldLength.SIXTEENTH)
        }
        return ScoreWriter.Press(ended, rejoinGapMs = null, elapsedMs = 0)
    }

    /** The step at [at] made a silence: the notes struck there go, and every note still sounding there is cut there. The end stays; the choice ends. */
    private fun silence(at: PianoTime) {
        val part = writer.score.piano
        val notes = part.notes
            .filter { it.start != at }
            .map { if (it.start < at && it.end > at) it.copy(length = at - it.start) else it }
        put(notes, part.end)
        chosen = null
    }

    /** The key let go of ([again]) is down again at [now], and its hold goes on: as the flute's. */
    private fun goOn(again: LetGo, now: Long): ScoreWriter.Press {
        letGo = null
        val gap = now - again.at
        val elapsed = if (gap <= HOLD_REJOIN_MS) now - again.pressedAt else Playback.durationMs(again.length.duration, WRITING_PULSE)
        pressedAt = now - elapsed
        heldKey = again.key
        heldFloor = again.floor
        if (again.key.replaces) chosen = again.key.start // the hold that changed the chosen step goes on
        grow(HoldLength.of(elapsed, WRITING_PULSE, writer.holdTop))
        return ScoreWriter.Press(ended = null, rejoinGapMs = gap, elapsedMs = elapsed)
    }

    /**
     * The held key's note or silence reached [length], added to its [PianoHeld.base]; nothing at the cap or the time limit. Its note is the one
     * note struck at its start (a chosen step's other notes went with its press); the part ends with it or where it ended.
     */
    fun grow(length: HoldLength) {
        synced()
        val key = heldKey ?: return
        val start = key.start ?: return
        val until = start + key.base + PianoTime.of(length.duration)
        val part = writer.score.piano
        val midi = key.midi
        if (midi == null) {
            put(part.notes, maxOf(heldFloor, until))
            return
        }
        val others = part.notes.filterNot { it.start == start }
        put(others + PianoNote(Pitch.of(midi), start, until - start, PianoKeys.handOf(midi)), maxOf(heldFloor, until))
    }

    /** The held key was let go at [now]: its note or silence takes the length [heldMs] makes. Null when no key is held. */
    fun release(now: Long, heldMs: Long = (now - pressedAt).coerceAtLeast(0)): ScoreWriter.Ended? {
        synced()
        val key = heldKey ?: return null
        val length = HoldLength.of(heldMs, WRITING_PULSE, writer.holdTop)
        grow(length)
        heldKey = null
        if (key.replaces) chosen = null // the key that changed the chosen step lets the choice go
        letGo = LetGo(key, pressedAt, at = now, length = length, floor = heldFloor)
        return ScoreWriter.Ended(key.midi, heldMs, length, added = key.start != null, replaced = key.replaces)
    }

    /**
     * A tap on the step at [index] of the piano's part: it is chosen for the keys to change, or let go when it was the chosen
     * one; another moves the choice there. A step not in the part, or a tap while a key is held, changes nothing. Says the
     * chosen step after it. A waiting sign stays; the rejoin window ends. As [ScoreWriter.select].
     */
    fun select(index: Int): Int? {
        val steps = synced().piano.steps
        if (heldKey != null || index !in steps.indices) return selected
        val at = steps[index].start
        chosen = if (at == chosen) null else at
        letGo = null
        return selected
    }

    /** Lets the chosen step go; says whether one was chosen. Nothing while a key is held. As [ScoreWriter.unselect]. */
    fun unselect(): Boolean {
        synced()
        return (heldKey == null && chosen != null).also {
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
     * The sponge: the chosen step made a silence ([silence]) and the choice ends (erased only if something sounded in it), or
     * with none chosen the last step whole, the notes struck at its start, and the part ends at its start. A waiting sign goes first, and nothing is erased; refused
     * while a key is held or with nothing in the part.
     */
    fun erase(): ScoreWriter.Erase {
        synced()
        val dropped = dropWaiting()
        val part = writer.score.piano
        if (dropped.any || heldKey != null || part.isEmpty) return ScoreWriter.Erase(dropped, erased = false)
        letGo = null
        chosen?.let { at ->
            // A silence chosen has nothing to erase: the choice ends and nothing else (the review of stage 2: it said
            // erased, and the book was stored for nothing).
            val sounding = part.notes.any { it.start == at || (it.start < at && it.end > at) }
            silence(at)
            return ScoreWriter.Erase(dropped, erased = sounding, selected = true)
        }
        val last = part.steps.last()
        put(part.notes.filterNot { it.start == last.start }, last.start)
        return ScoreWriter.Erase(dropped, erased = true)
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

    /** The rest of [notes], the part ending at [end] or with its last note: written through the score's writer when it changed. */
    private fun put(notes: List<PianoNote>, end: PianoTime) {
        val next = PianoPart.of(notes, end)
        if (next == writer.score.piano) return
        writer.piano(next)
        seen = next
    }

    /** The score, after dropping what belonged to a part that is no longer under the writer. */
    private fun synced(): Score {
        val score = writer.score
        if (score.piano !== seen || writer.opened != seenOpened) {
            seen = score.piano
            seenOpened = writer.opened
            heldKey = null
            signed = false
            letGo = null
            chosen = null
        }
        return score
    }

    /** The hold a press of the key [key] at [now] goes on with, as the flute's: null for a new note or silence. */
    private fun rejoinable(key: Int?, now: Long): LetGo? {
        synced()
        val last = letGo ?: return null
        if (last.key.key != key || heldKey != null) return null
        val inTime = (key == null && !last.key.replaces) || now - last.at <= HOLD_REJOIN_MS
        return if (inTime) last else null
    }

    /** When all that [part] sounds has ended: its last note's end, nothing when it has none. */
    private fun soundsUntil(part: PianoPart): PianoTime = part.notes.maxOfOrNull { it.end } ?: PianoTime.ZERO
}
