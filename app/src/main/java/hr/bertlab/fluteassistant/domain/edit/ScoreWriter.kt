// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.edit

import hr.bertlab.fluteassistant.domain.engrave.Engraver
import hr.bertlab.fluteassistant.domain.flute.FluteNotes
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.perform.Playback
import hr.bertlab.fluteassistant.domain.perform.Pulse
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Line
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Ordered
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.withMarks
import hr.bertlab.fluteassistant.domain.tuner.NoteSpelling

/**
 * The key under a finger: the note it wrote and sounds ([midi]), or null for the rest key, where its note or silence sits
 * in the line ([index]; null at the cap, where a press sounds but is not added), and the letter key itself ([key], 0 = C
 * to 6 = B, since 2026-11-18; by default the note's own letter, E's for an E♭). The key stays the same when the octave
 * pills rename it under the finger. [replaces]: its step took the place of the one chosen on the staff (since 2026-11-24).
 * [base]: the length its note or silence had before this hold (since 2026-11-26): a tie press, or the rest key beside a
 * silence, makes that item longer, by the hold's length added to it.
 */
data class Held(
    override val midi: Int?,
    val index: Int?,
    override val key: Int? = midi?.let(NoteSpelling::letterOf),
    override val replaces: Boolean = false,
    val base: Duration = Duration.ZERO,
) : KeysHold

/**
 * Writes the child's tune, a [score], as the keys go down and up; [tune] is its line, what sounds, and a step is a line
 * item (since 2026-11-26, the MusicXML stage; spec `2026-11-26-musicxml-score-model-design.md`: `TuneWriter` wrote a
 * press list). A key pressed adds a sixteenth (an eighth until 2026-11-25; a note, or a silence for the rest key), which
 * [grow]s while the key stays down and takes the length the whole hold made when it is let go ([release],
 * [HoldLength.of]), going round at [holdTop] (since 2026-12-12). A press while another key is held ends that one first:
 * the newest press wins. At [MAX_ITEMS] a key is held but nothing is added.
 *
 * A key let go of and pressed again within [HOLD_REJOIN_MS] goes on with the same note or silence instead of adding
 * one, counted from the press that began it, gap included, as long as nothing else happened in between ([forget], a
 * breath, an erase, another book). The rest key too, since 2026-12-13 (the user's yes to (b)): past the window its
 * press is a hold of its own, which [Line.order] adds to the silence beside it at the caret (the one the line ends in,
 * with the caret at the end), so a silence never comes out shorter. Until then it went on however long the pause, from the length its silence had, and once the length went
 * round that made a whole rest pressed again a sixteenth.
 *
 * The ⌒ key (since 2026-11-16, [join]) joins the next note pressed to the step before the caret (the last one until
 * 2026-12-12), a slur, or a tie when it is the same note: one tap per pair, nothing left switched on. A key held counts,
 * its note being the step before the caret. While a join waits,
 * a second tap, the rest key, a breath, another book and [dropWaiting] drop it, and [erase] drops it first and erases
 * nothing. A join ends the window in which a key let go of goes on with its note, as a breath does.
 *
 * A hold is counted at [WRITING_PULSE], 130 a minute, whatever the speed knob says (since 2026-11-17, the user: "set max
 * tempo 200 just when child type notes and want to set duration, is just for note duration"; 130 since 2026-11-23): a
 * whole note takes 1.6 s of holding at any speed, and past a full bar the length comes round to a sixteenth. The knob
 * sets how fast Play plays and how long Listen to me asks a note to last.
 *
 * The ♯♭ key (since 2026-11-17, [sign]) makes the next note key pressed write its letter's black note
 * ([FluteNotes.inOctave], [writes]): one tap per note, as the join. While it waits D and A write nothing (a press of one
 * changes nothing, not even a held key); a note key spends it, the rest key and a breath leave it, a second tap, [erase],
 * another book and [dropWaiting] drop it. A key held is known by its letter ([Held.key]), so a key let go of and pressed
 * again goes on with the note it wrote, signed or not.
 *
 * The keys are seven letters, and the four octaves are pills over them (since 2026-11-18, [chooseOctave]): a letter
 * writes its note in the chosen octave ([octave], [FluteNotes.inOctave]), which stays until another pill is tapped. A
 * key is its letter, so a key held when the octave changes keeps its note; a pill ends the rejoin window and drops no
 * waiting join or sign. In octave 4 only c⁴ writes.
 *
 * The keys write at the [caret] (since 2026-12-12, the user's pick C; spec
 * `2026-12-12-flute-writing-caret-and-length-round-design.md`), a place between steps: 0 before the first, the line's
 * length at the end, where a new writer, another book ([open]), writing opened ([caretToEnd]) and a line that becomes
 * empty put it. Never saved. A tap on a step ([tapStep]) puts it right after that step; a tap on the step it already
 * stands after chooses that step, and a tap on the chosen step lets it go, the caret after it; a tap on a bar line is
 * the tap on the step before it ([tapStep] with its index, since 2026-12-15). The clef and the card beside the notes place it
 * ([placeCaret]). A key with nothing chosen adds its note or silence at the caret, which then stands right after it as
 * it grows ([Line.order] puts it in order: the rest key beside a silence makes that silence longer). It always adds a
 * step of its own: a note added inside a slur is joined into it on both sides, but on a side whose note has its pitch
 * the slur breaks, so it never merges into a neighbour. The one merge is a waiting ⌒ and the step before's pitch: a tie,
 * one longer note. The breath key adds a breath at the caret (never at 0, nor beside a breath), ⌒ joins from the step
 * before it, a sticker goes on the last step before it that is not a breath, and [erase] is a backspace: the step before
 * the caret goes and the caret moves back. "No adding a step in the middle" (2026-11-24) ended with it.
 *
 * A step can be chosen (since 2026-11-24, spec `2026-11-24-flute-edit-a-note-design.md`; by a second tap since
 * 2026-12-12): while one is [selected], the caret stands right after it and is not drawn, and a key writes in its place,
 * at the cap too, its length from the hold as always; the choice ends when that key is let go (a bounce of the key goes
 * on with it, chosen again), the caret after the step it wrote. The rest key writes a silence there, the breath key a
 * breath (which ends the choice at once), and a waiting sign, octave and join apply to it (the join to the step before
 * it, [canJoin]). [erase] removes the chosen step and ends the choice, the caret where it was. A note joined to a step
 * that is removed, or that becomes a silence or a breath, is no longer joined. A tap while a key is held changes
 * nothing, on a step or a bar line ([tapStep]), the clef or the card beside them ([placeCaret]), and the ⌒ key does
 * nothing while that key is changing the chosen step: the key's own note is the one being written, and the step before it is not
 * the one the next note follows.
 *
 * What the score changed on 2026-11-26 (the spec's "The keys"):
 * 1. A tie is one note: ⌒ and then the same note makes the note before the caret longer by the new hold ([Held.base];
 *    the last note, with the caret at the end); the key held is that note, growing. Nothing is added to the line.
 * 2. [erase] with nothing chosen erases the item before the caret whole (the last item until 2026-12-12), a tied note
 *    too (the user, 2026-11-26).
 * 3. Rests side by side are one silence, chosen, changed and erased whole: the rest key beside a silence at the caret
 *    (the line's last, with the caret at the end) always makes it longer, by the hold, which starts at a sixteenth, or
 *    goes on inside the window. A silence
 *    can be any length; a hold still makes one of its six.
 * 4. A breath belongs to the item before it: [breath] does nothing on an empty staff and never takes the first step's
 *    place.
 * 5. The cap counts line items: a rest press that only makes a silence beside the caret longer adds none and is taken at
 *    the cap.
 *
 * The sticker key (since 2026-12-09, [stickers]; spec `2026-12-09-flute-marks-and-dynamics-design.md`, "The keys") opens
 * a second face of the keys: two groups ([group], [chooseGroup]) and their stickers in place of the letters. A sticker
 * ([stick], [Stickers.applied]) goes on the chosen step, or with none on the last step before the caret that is not a breath
 * ([stickerTarget]), closes the face, lets the choice go and ends the rejoin window. The face is the writer's state, like
 * a waiting sign: opening it drops a waiting join or sign, and what drops a waiting sign closes it ([dropWaiting], another
 * book); the ⌒, ♯♭, rest and breath keys and the sponge only close it, writing nothing, and a step tapped closes it and
 * takes the caret or the choice as [tapStep] says (since 2026-12-12; it was chosen at once until then), as the clef, a bar
 * line or the card close it ([placeCaret]). While it is open no letter key is taken ([takes]). The group is kept until the app ends, never stored.
 *
 * A pickup (since stage 2) is the first bar's length, and never longer than the line ([Engraver.write]). A key held in
 * place of a chosen step is written under the pickup the tune had when it went down ([pickupAtPress]): the sixteenth it
 * begins as does not shorten the pickup for good, only the length the hold has made when the key is let go can.
 *
 * After every change the line is put in order ([Line.order]: slurred neighbours of one pitch are one note, silences side
 * by side one silence, a breath beside a breath is dropped, a note after a silence or a breath is not slurred), and the
 * score is written again only from the bar the change reaches back to ([Engraver.replace]). Pure Kotlin and clock-free:
 * the view model passes the time of every press and release, and does the sounding, the growing over time, the saving
 * and the logging.
 */
class ScoreWriter(score: Score = Score()) : KeysWriter {

    /** The tune as the page prints it. */
    var score: Score = score
        private set

    /** Where a held key's length comes round ([HoldLength.top]): the longest length that fits a bar of the tune's time. */
    val holdTop: HoldLength get() = HoldLength.top(score.time)

    /**
     * How many times another book's score has taken this one's place ([open]). The piano's writer reads it to see another
     * book: every empty piano is the one [PianoPart.EMPTY], so the part alone does not tell two books apart (since
     * 2026-12-10, the review of the piano's keys).
     */
    var opened: Int = 0
        private set

    /** What sounds, in order: the score's line, whose indexes are the steps. */
    val tune: List<LineItem> get() = score.line.items

    override val stepCount: Int get() = tune.size

    /** The key held now; null when none. */
    override var held: Held? = null
        private set

    /** The next note pressed will be joined to the step before the caret, or before the chosen step ([join]). */
    var joinWaiting: Boolean = false
        private set

    /** The next note key pressed will write its letter's black note ([sign]). */
    var signWaiting: Boolean = false
        private set

    /** The step chosen on the staff for the keys to change (since 2026-11-24, [tapStep]); null when none. Never saved. */
    override var selected: Int? = null
        private set

    /**
     * Where the keys write (since 2026-12-12): a place between steps, 0 before the first, the line's length at the end.
     * Always in `0..tune.size`, and right after the chosen step while one is chosen. Never saved.
     */
    override var caret: Int = score.line.items.size
        private set

    /** The octave the letter keys write in, 1 to 4 ([chooseOctave], since 2026-11-18). Kept until another is chosen, through another book too. */
    var octave: Int = 1
        private set

    /** The sticker key's face is open ([stickers], since 2026-12-09): the keys show stickers, not letters. */
    var stickersOpen: Boolean = false
        private set

    /** The group of stickers the face shows ([chooseGroup]): the one used last, kept until the app ends, never stored. */
    var group: StickerGroup = StickerGroup.NOTE
        private set

    /**
     * A hold that ended: the key ([midi], null for the rest), how long it was held, the length that made, whether it is
     * in the tune, whether its press joined its note to the one before ([joined], since 2026-11-16), whether it took
     * the place of the step chosen on the staff ([replaced], since 2026-11-24), and whether it wrote before the end, at
     * a caret in the middle ([inserted], since 2026-12-12: a step added there, or a note tied on or a silence made longer
     * there).
     */
    data class Ended(
        val midi: Int?,
        val heldMs: Long,
        val length: HoldLength,
        val added: Boolean,
        val joined: Boolean = false,
        val replaced: Boolean = false,
        val inserted: Boolean = false,
    )

    /**
     * What a press did: [ended] is the key that was held until it; [rejoinGapMs] says the press went on with the key let
     * go of that long ago (null: a new note or silence); [elapsedMs] is how far into its hold the key now is, which is
     * where its growing goes on from; [dropped] is the waiting join the rest key dropped (a note key spends a join and a
     * sign, it drops neither), or the sticker face it closed ([Dropped.stickers]): then the press only closed it, and no
     * key is held.
     */
    data class Press(val ended: Ended?, val rejoinGapMs: Long?, val elapsedMs: Long, val dropped: Dropped = Dropped())

    /** What waited for the next note key and was dropped unused: a [join], a [sign]; or the sticker face, closed ([stickers]). */
    data class Dropped(val join: Boolean = false, val sign: Boolean = false, val stickers: Boolean = false) {
        val any: Boolean get() = join || sign || stickers
    }

    /** What a tap of the sticker key did: the face is [open] now, and opening it [dropped] a waiting join or sign. */
    data class Face(val open: Boolean, val dropped: Dropped)

    /** A sticker tapped: the mark [kind] is [on] the step at [step] now, or taken off it. */
    data class Stuck(val step: Int, val kind: MarkKind, val on: Boolean)

    /**
     * What a tap of the breath key did: whether a breath was [added], the waiting join it [dropped] (a sign stays),
     * whether the breath took the chosen step's place ([replaced]), and whether it went in before the end ([inserted]).
     */
    data class BreathTap(val added: Boolean, val dropped: Dropped, val replaced: Boolean = false, val inserted: Boolean = false)

    /**
     * What a tap of the erase key did: it [dropped] what waited and erased nothing, or it [erased] a step (false:
     * refused), the chosen one when [selected], else the one before the caret.
     */
    data class Erase(val dropped: Dropped, val erased: Boolean, val selected: Boolean = false)

    /** The key the finger let go of last, while a press of it may still go on with its hold; [joined]: its press spent a join. */
    private data class LetGo(val key: Held, val pressedAt: Long, val at: Long, val joined: Boolean)

    private var pressedAt = 0L
    private var letGo: LetGo? = null

    /** Whether the held key's press spent a waiting join ([Ended.joined]). */
    private var heldJoined = false

    /**
     * The pickup the tune had when the held key went down: the pickup its hold is written under ([write]). A key goes
     * down as a sixteenth, so a key changing a chosen step can leave the line shorter than the pickup for a moment; the
     * pickup is then as long as the line, and comes back as the hold grows (the review of 2026-11-27: it stayed a
     * sixteenth, and the note held was drawn tied over a bar line that was never there). What the hold has made when
     * the key is let go is what counts, a bounce of the key ([goOn]) being the same hold.
     */
    private var pickupAtPress = Duration.ZERO

    /** The note a press of the letter key [key] writes now: its own in the chosen octave, or its black note while the sign waits (null: none). */
    fun writes(key: Int): Int? = FluteNotes.inOctave(key, signWaiting, octave)

    /**
     * Whether a press of the letter key [key] at [now] would be taken: a key that writes a note now ([writes]), or the
     * key let go of a moment ago, whose hold a press goes on with even when it writes nothing now (D held, ♯♭ tapped,
     * the touch screen splitting the hold; the final review of 2026-11-17).
     */
    fun takes(key: Int, now: Long): Boolean = !stickersOpen && (rejoinable(key, now) != null || writes(key) != null)

    /**
     * The letter key [key] (null: the rest key) went down at [now]: its note or silence goes in at the caret, or in the
     * chosen step's place, and the caret stands right after it. Null, and nothing changes, for a note key that is not
     * taken ([takes]). With the sticker face open the rest key only closes it.
     */
    fun press(key: Int?, now: Long): Press? {
        if (stickersOpen) {
            if (key != null) return null
            return Press(ended = null, rejoinGapMs = null, elapsedMs = 0, Dropped(stickers = closeStickers()))
        }
        // Asked before a held key is ended: a press over a held key is a new note.
        rejoinable(key, now)?.let { return goOn(it, now) }
        val midi = if (key == null) null else writes(key) ?: return null
        val ended = release(now)
        letGo = null
        pickupAtPress = score.pickup
        // The rest key cancels a waiting join (a slur does not run over a rest); a note key spends it, and a waiting
        // sign, on the note it adds.
        val joined = joinWaiting && midi != null
        val dropped = Dropped(join = joinWaiting && midi == null)
        joinWaiting = false
        if (midi != null) signWaiting = false
        pressedAt = now
        heldJoined = joined
        // The shortest length, a sixteenth since 2026-11-25: the hold grows it from there. Put in order, it may go on
        // with the item before it (a tie, a silence) or after it (a silence written beside a silence).
        val fresh: LineItem = if (midi == null) Silence(Duration.SIXTEENTH) else Sounding(Pitch.of(midi), Duration.SIXTEENTH, slurred = joined)
        val at = selected
        val ordered = Line.order(
            // Written in a chosen step's place, it keeps that step's marks (a silence all but its articulations, `Marks.onRest`).
            if (at != null) tune.toMutableList().also { it[at] = fresh.withMarks(tune[at].marks) } else withAdded(fresh, caret),
        )
        if (at == null && ordered.items.size > MAX_ITEMS) {
            held = Held(midi, index = null, key = key)
            return Press(ended, rejoinGapMs = null, elapsedMs = 0, dropped)
        }
        val index = ordered.at[at ?: caret]
        held = Held(midi, index, key, replaces = at != null, base = ordered.items[index].duration - fresh.duration)
        if (at != null) selected = index
        write(ordered.items)
        caret = index + 1
        return Press(ended, rejoinGapMs = null, elapsedMs = 0, dropped)
    }

    /**
     * The line with [item], a key's new note or silence, put in at the caret [at], before it is put in order: a note added
     * between two notes joined by a slur is joined into it on both sides (a forgotten note added inside a phrase belongs
     * to it), except on a side whose note has its pitch, where the slur breaks, so it stays a note of its own. A silence
     * ends the slur ([Line.order]).
     */
    private fun withAdded(item: LineItem, at: Int): List<LineItem> {
        val before = tune.getOrNull(at - 1)
        val after = tune.getOrNull(at)
        val items = tune.toMutableList()
        var added = item
        if (item is Sounding && after is Sounding && after.slurred) {
            if (before is Sounding && item.midi != before.midi) added = item.copy(slurred = true)
            if (item.midi == after.midi) items[at] = after.copy(slurred = false)
        }
        items.add(at, added)
        return items
    }

    /**
     * The key let go of ([again]) is down again at [now], within the window, and its hold goes on, signed or not. A
     * touch screen can report one hold as several (its palm rejection cancelling a flat finger and starting it over, or
     * a bounce): the gap counts as held. No key is held here ([rejoinable]), so none ends. A waiting join and sign stay
     * for the next note, but the rest key cancels the join, as it does on a new press.
     */
    private fun goOn(again: LetGo, now: Long): Press {
        letGo = null
        val rest = again.key.midi == null
        val dropped = Dropped(join = joinWaiting && rest)
        if (rest) joinWaiting = false
        val gap = now - again.at
        val elapsed = now - again.pressedAt
        pressedAt = again.pressedAt
        held = again.key
        heldJoined = again.joined
        if (again.key.replaces) selected = again.key.index // the hold that changed the chosen step goes on
        again.key.index?.let { caret = it + 1 }
        grow(heldLength(elapsed, holdTop))
        return Press(ended = null, rejoinGapMs = gap, elapsedMs = elapsed, dropped)
    }

    /** The held key's note or silence reached [length], added to its [Held.base]; nothing changes at the cap, where it was not added. */
    override fun grow(length: HoldLength) {
        val key = held ?: return
        val index = key.index ?: return
        val duration = key.base + length.duration
        val resized = when (val item = tune[index]) {
            is Sounding -> item.copy(duration = duration)
            is Silence -> item.copy(duration = duration)
            Breath -> return
        }
        if (resized != tune[index]) write(tune.toMutableList().also { it[index] = resized })
    }

    /**
     * The held key was let go at [now]: its note or silence takes the length [heldMs] makes (by default the time since
     * its press), and a press of the same key may go on with it. Null when no key is held.
     */
    override fun release(now: Long, heldMs: Long?): Ended? {
        val key = held ?: return null
        val heldFor = heldMs ?: (now - pressedAt).coerceAtLeast(0)
        val length = heldLength(heldFor, holdTop)
        grow(length)
        held = null
        if (key.replaces) selected = null // the key that changed the chosen step lets the choice go; the caret stays after it
        letGo = LetGo(key, pressedAt, at = now, joined = heldJoined)
        val inserted = key.index != null && !key.replaces && key.index < tune.lastIndex
        return Ended(
            key.midi, heldFor, length, added = key.index != null, joined = heldJoined && key.index != null,
            replaced = key.replaces, inserted = inserted,
        )
    }

    /**
     * A tap on the step at [index] of the staff (since 2026-12-12, the user's pick C), by the spec's table: the caret goes
     * right after it; a step the caret already stands after, with nothing chosen, is chosen; the chosen step is let go,
     * and another step while one is chosen chooses nothing, the caret after the tapped one either way. Refused (false,
     * nothing changes) while a key is held or for a step not in the tune. It closes the sticker face, drops a waiting join
     * (the note it would join from is another now) and ends the rejoin window; a waiting sign stays. A tied note is one
     * step. The table is [CaretTaps.tap], which the piano's writer shares ([PianoWriter.tapStep]). A tap on a bar line is
     * the tap on the step or breath before it (since 2026-12-15): its index comes here, so a second tap on the bar line the
     * caret stands on chooses that step (a step that ends a bar and is cut at the row's right edge lies a few dp from its bar
     * line, and a quick second tap at the same spot may land on either).
     */
    override fun tapStep(index: Int): Boolean {
        if (held != null || index !in tune.indices) return false
        closeStickers()
        joinWaiting = false
        forget()
        val tapped = CaretTaps.tap(index, selected, caret)
        selected = tapped.selected
        caret = tapped.caret
        return true
    }

    /**
     * The caret at [at], kept in the tune, and nothing chosen: the clef's tap (0) and the card's beside the notes (the end).
     * Refused (false) while a key is held. It drops a waiting join, closes the sticker face and ends the rejoin window every
     * time, so no key goes on with a hold at the old place.
     */
    override fun placeCaret(at: Int): Boolean {
        if (held != null) return false
        selected = null
        joinWaiting = false
        closeStickers()
        forget()
        caret = at.coerceIn(0, tune.size)
        return true
    }

    /** The caret at the end and nothing chosen, for writing opened. Nothing while a key is held. */
    fun caretToEnd() {
        if (held != null) return
        selected = null
        caret = tune.size
    }

    /**
     * Lets the chosen step go (Play, Listen to me, the book, the speed panel, 🎹, leaving the tab); says whether one was
     * chosen. The caret stays right after it. The rejoin window ends with it, so the rest key does not go on with a silence
     * written in the middle, and a waiting join is dropped, as by [tapStep]: the note it would join from changed.
     * Nothing while a key is held, as [tapStep]: the key changing the chosen step lets the choice go itself ([release]).
     * The sticker face, open on the step let go, closes too, as a tapped step closes it: the face never outlives a change
     * of the step it writes on (the final review of 2026-12-09).
     */
    fun unselect(): Boolean = (held == null && selected != null).also {
        if (it) {
            selected = null
            joinWaiting = false
            closeStickers()
            forget()
        }
    }

    /** Something other than the finger acted on the tune: no press goes on with the key let go of before. */
    fun forget() {
        letGo = null
    }

    /**
     * A tap of the ⌒ key: while a join waits it is cancelled (false); with nothing to join from ([canJoin]: the step before
     * the caret, or the one before the chosen step; never while a key is held on the chosen step) nothing changes (false);
     * else the next note pressed will be joined to that note (true), and the rejoin window ends. Choosing another step
     * drops it ([tapStep], [placeCaret]). With the sticker face open it only closes it (false).
     */
    fun join(): Boolean {
        if (closeStickers()) return false
        if (joinWaiting || !canJoin(tune, selected, caret, held)) {
            joinWaiting = false
            return false
        }
        joinWaiting = true
        forget()
        return true
    }

    /** Drops a waiting join; says whether one waited. */
    private fun cancelJoin(): Boolean = joinWaiting.also { joinWaiting = false }

    /**
     * A tap of the ♯♭ key: the next note key pressed writes its letter's black note (true), or a second tap drops it
     * (false). It never ends a held key, and it ends the rejoin window, as the join does. With the sticker face open it
     * only closes it (false).
     */
    override fun sign(): Boolean {
        if (closeStickers()) return false
        signWaiting = !signWaiting
        forget()
        return signWaiting
    }

    /** Drops a waiting sign; says whether one waited. */
    private fun cancelSign(): Boolean = signWaiting.also { signWaiting = false }

    /**
     * A tap of an octave pill: the letter keys write in [octave] from now on (true); the chosen one again, or one the
     * pills do not have, changes nothing at all (false). It never ends a held key, which is known by its letter
     * ([Held.key]), drops no waiting join or sign, and ends the rejoin window, as the sign does: the same key again
     * writes its new note.
     */
    override fun chooseOctave(octave: Int): Boolean {
        if (octave == this.octave || octave !in FluteNotes.octaves) return false
        this.octave = octave
        forget()
        return true
    }

    /**
     * Marks a breath at the caret, which then stands after it, unless the caret is at 0 (a breath belongs to the item
     * before it), the tune is at the cap or a breath stands just before or just after the caret, and drops a waiting
     * join (a breath in the middle of a slur would contradict it; the note after it is no longer joined); a waiting sign
     * stays for the next note key. With a step chosen the breath takes its place instead, unless it is a breath already,
     * a breath stands beside it, or it is the first step: two breaths never stand side by side. With the sticker face
     * open it only closes it.
     */
    fun breath(): BreathTap {
        if (closeStickers()) return BreathTap(added = false, Dropped(stickers = true))
        val dropped = Dropped(join = cancelJoin())
        letGo = null
        selected?.let { at ->
            val beside = tune.getOrNull(at - 1) == Breath || tune.getOrNull(at + 1) == Breath
            val replaced = at > 0 && tune[at] != Breath && !beside
            if (replaced) {
                val ordered = Line.order(tune.toMutableList().also { it[at] = Breath })
                write(ordered.items)
                selected = null
                caret = ordered.at[at] + 1
            }
            return BreathTap(added = replaced, dropped, replaced = replaced)
        }
        val at = caret
        val added = at > 0 && tune.size < MAX_ITEMS && tune[at - 1] != Breath && tune.getOrNull(at) != Breath
        if (!added) return BreathTap(added = false, dropped)
        val inserted = at < tune.size
        val ordered = Line.order(tune.toMutableList().also { it.add(at, Breath) })
        write(ordered.items)
        caret = ordered.at[at] + 1
        return BreathTap(added = true, dropped, inserted = inserted)
    }

    /**
     * Drops the chosen step, and the choice with it, or else the step before the caret, a backspace (since 2026-12-12;
     * the last step until then), whole, a tied note too (since 2026-11-26, the user); the caret then stands where the step
     * was, after the one silence two make where they meet. Refused while a key is held, the tune is empty or, with
     * nothing chosen, the caret is at 0. A waiting join or sign goes first: both dropped, nothing erased; the sticker face
     * open, it is closed and nothing erased.
     */
    override fun erase(): Erase {
        val dropped = dropWaiting()
        if (dropped.any || held != null || tune.isEmpty()) return Erase(dropped, erased = false)
        val chosen = selected
        val at = chosen ?: (caret - 1)
        if (at < 0) return Erase(dropped, erased = false)
        letGo = null // the step let go of last may be the one erased
        val items = tune.toMutableList()
        items.removeAt(at)
        // The note after it was joined to the step removed: it is joined no more.
        (items.getOrNull(at) as? Sounding)?.let { if (it.slurred) items[at] = it.copy(slurred = false) }
        val ordered = Line.order(items)
        write(ordered.items)
        selected = null
        caret = caretIn(ordered, at)
        return Erase(dropped, erased = true, selected = chosen != null)
    }

    /** The caret that stood at [at] in the line [ordered] was put in order from, in [ordered]: right after what came before it. */
    private fun caretIn(ordered: Ordered, at: Int): Int =
        (at - 1 downTo 0).firstOrNull { ordered.at[it] >= 0 }?.let { ordered.at[it] + 1 } ?: 0

    /**
     * Drops a waiting join and a waiting sign and closes the sticker face, for what takes the tab from the keys (Play,
     * Listen to me, the book, the speed panel, 🎹, leaving the tab); says what waited.
     */
    fun dropWaiting(): Dropped = Dropped(join = cancelJoin(), sign = cancelSign(), stickers = closeStickers())

    /**
     * A tap of the sticker key: the face opens, dropping a waiting join or sign and ending the rejoin window, or a second
     * tap closes it. Refused, and nothing changes, while a key is held and, to open it, with no step to put a sticker on
     * ([stickerTarget]).
     */
    fun stickers(): Face {
        if (held != null) return Face(stickersOpen, Dropped())
        if (stickersOpen) {
            closeStickers()
            return Face(open = false, Dropped())
        }
        if (stickerTarget() == null) return Face(open = false, Dropped())
        val dropped = Dropped(join = cancelJoin(), sign = cancelSign())
        stickersOpen = true
        forget()
        return Face(open = true, dropped)
    }

    /** A group pill on the open face: the face shows [group] from now on (true); the one shown, or the face closed, changes nothing (false). */
    fun chooseGroup(group: StickerGroup): Boolean {
        if (!stickersOpen || group == this.group) return false
        this.group = group
        return true
    }

    /**
     * The step a sticker goes on: the chosen step (none when it is a breath, which carries no marks), or with none chosen
     * the last step before the caret that is not a breath; null when there is none.
     */
    fun stickerTarget(): Int? = stickerTarget(tune, selected, caret)

    /** Whether [sticker] writes something now: a step to put it on, and not staccato, accent or tenuto on a silence. */
    fun canStick(sticker: Sticker): Boolean = canStick(tune, selected, caret, sticker)

    /**
     * A sticker tapped on the open face ([Stickers.applied]): it is put on the step [stickerTarget] names, or taken off,
     * and the face closes, the choice is let go and the rejoin window ends. Null, and nothing changes, when the face is
     * not open, a key is held or it writes nothing ([canStick]).
     */
    fun stick(sticker: Sticker): Stuck? {
        if (!stickersOpen || held != null) return null
        val at = stickerTarget() ?: return null
        val before = tune[at].marks
        val after = Stickers.applied(before, sticker, rest = tune[at] is Silence) ?: return null
        write(Line.order(tune.toMutableList().also { it[at] = it[at].withMarks(after) }).items)
        closeStickers()
        selected = null
        forget()
        val (kind, on) = Stickers.change(before, after, sticker)
        return Stuck(at, kind, on)
    }

    /** Closes the sticker face; says whether it was open. */
    private fun closeStickers(): Boolean = stickersOpen.also { stickersOpen = false }

    /** Another book's [score] takes this one's place, the caret at its end. */
    fun open(score: Score) {
        this.score = score
        opened++
        selected = null
        caret = tune.size
        forget()
        dropWaiting()
    }

    /**
     * The piano's part is now [part] (since stage 2 of the piano, [PianoWriter]: the piano's keys write it through here, so
     * the score has one owner). Nothing else changes: the flute's line, what is chosen and what waits stay.
     */
    fun piano(part: PianoPart) {
        score = score.copy(piano = part)
    }

    /**
     * The first screen's flute 🗑️ (since 2026-12-17, spec `2026-12-17-flute-first-screen-focus-design.md`, "Clearing"; the
     * user: "I want to clear everything"): the whole tune goes, the flute's line, the piano, the key signature, the pickup and
     * the marks, as if an empty book opened ([open]: [opened] grows, so the piano's writer reads it anew, the caret stands at
     * the start, nothing stays chosen or waiting). The beat and the speed stay (the spec's call 8). Refused while a key is
     * held; says whether it cleared.
     */
    fun clearAll(): Boolean {
        if (held != null) return false
        open(Score(time = score.time, tempo = score.tempo))
        return true
    }

    /**
     * The first screen's piano 🗑️ (since 2026-12-17, the same spec; the user: "I want to remove piano"): the piano's part goes,
     * and nothing else changes, as with [piano]. Says whether there was a piano to remove.
     */
    fun removePiano(): Boolean {
        if (score.piano.isEmpty) return false
        piano(PianoPart.EMPTY)
        return true
    }

    /**
     * The score written again in [time] (the metronome's beat changed while the book is open): the line, the chosen
     * step and what waits stay, and the key signature and the pickup (since stage 2; [Engraver.write] drops a pickup
     * that is not shorter than the new bar). Refused while a key is held, and for the time it already has; says whether
     * it wrote. The rest key may still go on with its silence after it ([goOn]), under the pickup the new beat left.
     */
    fun retime(time: TimeSignature): Boolean {
        if (held != null || time == score.time) return false
        score = Engraver.write(tune, time, score.tempo, score.key, score.pickup, score.piano)
        pickupAtPress = score.pickup
        return true
    }

    /**
     * The line, in order, is now [items]: the score is written again from the bar the change reaches back to. A line now
     * empty is a plain tune again (since stage 2): the key signature and the pickup go with the last step, so the next
     * key starts a tune of its own. The piano part stays through every change (since 2026-12-08), a wiped line's too. While a key is held the pickup is the one it went down under ([pickupAtPress]), as
     * far as the line reaches: where the line was shorter than it a moment ago, the whole tune is written under it again.
     */
    private fun write(items: List<LineItem>) {
        score = when {
            items.isEmpty() -> Score(score.time, score.tempo, piano = score.piano)
            held != null && score.pickup != pickupAtPress ->
                Engraver.write(items, score.time, score.tempo, score.key, pickupAtPress, score.piano)
            else -> Engraver.replace(score, items)
        }
        caret = caret.coerceIn(0, tune.size)
    }

    /** The hold a press of the key [key] at [now] goes on with: see the class comment; null for a new note or silence. */
    private fun rejoinable(key: Int?, now: Long): LetGo? = letGo?.takeIf { rejoins(it.key.key == key, held != null, it.at, now) }

    companion object {
        /**
         * The step a sticker goes on in [tune] with [selected] chosen and the caret at [caret] ([ScoreWriter.stickerTarget]):
         * here, so the screen reads the sticker key's state from the score as the writer decides it, whichever way the
         * score came.
         */
        fun stickerTarget(tune: List<LineItem>, selected: Int?, caret: Int): Int? {
            selected?.let { return it.takeIf { tune.getOrNull(it).let { item -> item != null && item != Breath } } }
            return (minOf(caret, tune.size) - 1 downTo 0).firstOrNull { tune[it] != Breath }
        }

        /** Whether [sticker] writes something on [tune] with [selected] chosen and the caret at [caret] ([ScoreWriter.canStick]). */
        fun canStick(tune: List<LineItem>, selected: Int?, caret: Int, sticker: Sticker): Boolean {
            val at = stickerTarget(tune, selected, caret) ?: return false
            return Stickers.applied(tune[at].marks, sticker, rest = tune[at] is Silence) != null
        }


        /**
         * The pace a held key is counted at, in quarter notes a minute whatever the time signature: 130 since
         * 2026-11-23 (the user: "reduce speed of adding notes to 130, just adding notes, not metronome"; 200, the ring's
         * fastest, from 2026-11-17), so a quarter is about 460 ms of holding and a whole note 1.6 s. Writing only: it is
         * shown nowhere and never reaches the metronome. The line between a sixteenth and an eighth is at 174 ms (since
         * 2026-11-25), between an eighth and a quarter at 347 ms; `flute.note`'s `heldMs` shows where a child's taps
         * fall, and the number changes only at the user's word or from that.
         */
        const val WRITING_BPM: Int = 130

        /** [WRITING_BPM] as the pulse [HoldLength.of] and [HoldLength.nextChangeMs] count a hold in. */
        val WRITING_PULSE: Pulse = Pulse(WRITING_BPM, TimeSignature.FOUR_FOUR)

        /** How long a key a screen reader activates is held for: one beat of the writing pace, a quarter note or rest. */
        val TAP_MS: Long = Playback.durationMs(HoldLength.QUARTER.duration, WRITING_PULSE)

        /**
         * A key let go of and pressed again within this long is one hold, not two notes or rests. A touch screen can
         * report one hold as several: its palm rejection cancels a flat finger and starts it over, or the contact
         * bounces, a few frames apart. A child's quickest deliberate repeat of a note takes well over 100 ms, and
         * Android itself takes an up and a down under 40 ms (`ViewConfiguration.getDoubleTapMinTime`) for jitter rather
         * than a second tap. The rest key keeps it too since 2026-12-13: past it a press adds a hold of its own to the
         * silence.
         */
        const val HOLD_REJOIN_MS = 60L

        /**
         * Whether a press at [now] goes on with the hold let go at [letGoAt]: the same key ([sameKey]), no key held meanwhile
         * ([holding]), and within [HOLD_REJOIN_MS]. The flute's writer and the piano's ask it of their own keys.
         */
        fun rejoins(sameKey: Boolean, holding: Boolean, letGoAt: Long, now: Long): Boolean = sameKey && !holding && now - letGoAt <= HOLD_REJOIN_MS

        /** The length a key held for [heldMs] writes, counted at [WRITING_PULSE], [top] the longest: the flute's key and the piano's. */
        fun heldLength(heldMs: Long, top: HoldLength): HoldLength = HoldLength.of(heldMs, WRITING_PULSE, top)

        /** Far beyond what a child makes on purpose: the line's items, silences and breaths too. A press at the cap sounds but is not added. */
        const val MAX_ITEMS = 200

        /**
         * Whether the ⌒ key has a note to join the next one to: with no step chosen, the step before the [caret] is a
         * note and the tune is not full; with one ([selected]), the step before it is a note. Never while the key [held]
         * is changing the chosen step ([Held.replaces]; the review of 2026-11-24): the step before the chosen one is not
         * the one the next note follows, which is the held note itself.
         */
        fun canJoin(items: List<LineItem>, selected: Int?, caret: Int, held: Held? = null): Boolean = when {
            held?.replaces == true -> false
            selected == null -> joinFrom(items, null, caret) != null && items.size < MAX_ITEMS
            else -> joinFrom(items, selected, caret) != null
        }

        /**
         * The note a waiting ⌒ joins the next note to: the step before the [caret] with no step chosen, the step before the
         * chosen one with one ([selected]); null when that step is not a note. The staff draws the waiting arc from it.
         */
        fun joinFrom(items: List<LineItem>, selected: Int?, caret: Int): Int? {
            val from = if (selected == null) caret - 1 else selected - 1
            return from.takeIf { items.getOrNull(it) is Sounding }
        }
    }
}
