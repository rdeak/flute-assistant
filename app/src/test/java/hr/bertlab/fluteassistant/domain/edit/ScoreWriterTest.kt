// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.edit

import hr.bertlab.fluteassistant.domain.edit.HoldLength.DOTTED_HALF
import hr.bertlab.fluteassistant.domain.edit.HoldLength.EIGHTH
import hr.bertlab.fluteassistant.domain.edit.HoldLength.HALF
import hr.bertlab.fluteassistant.domain.edit.HoldLength.QUARTER
import hr.bertlab.fluteassistant.domain.edit.HoldLength.SIXTEENTH
import hr.bertlab.fluteassistant.domain.edit.HoldLength.WHOLE
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.perform.Playback
import hr.bertlab.fluteassistant.domain.score.Articulation
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Loudness
import hr.bertlab.fluteassistant.domain.score.Marks
import hr.bertlab.fluteassistant.domain.score.Measure
import hr.bertlab.fluteassistant.domain.score.NoteValue
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Pitched
import hr.bertlab.fluteassistant.domain.score.Rest
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.rest
import hr.bertlab.fluteassistant.domain.score.s
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.domain.score.sixteenths
import hr.bertlab.fluteassistant.domain.tuner.Accidental
import hr.bertlab.fluteassistant.domain.tuner.NoteSpelling
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * The writing rules by themselves, no clock and no coroutines: at the writing pace (130 a minute) a quarter note is about
 * 462 ms. `TuneWriterTest`'s cases on the score's line (the MusicXML stage, 2026-11-26), with the ties' cases as the
 * spec's list says: a tie is one note.
 */
class ScoreWriterTest {

    private val writer = ScoreWriter()

    /**
     * How long a key is held to write [length] at the writing pace: the length's own time, halfway between the points
     * where it grows, so these tests follow [ScoreWriter.WRITING_PULSE] and only the pace test pins its numbers.
     */
    private fun hold(length: HoldLength): Long = Playback.durationMs(length.duration, ScoreWriter.WRITING_PULSE)

    /** A quarter note's hold at the writing pace. */
    private val quarter = hold(QUARTER)

    /**
     * The letter key of the white note [midi] (0 = C to 6 = B), after choosing its octave: since 2026-11-18 the keys are
     * seven letters and four octave pills, and these tests name a key by the note it writes.
     */
    private fun ScoreWriter.key(midi: Int): Int {
        chooseOctave(Math.floorDiv(midi - 60, 12) + 1)
        return NoteSpelling.letterOf(midi)
    }

    /** Presses the key of [midi] (null: the rest key) at [at], holds it for [heldMs] and lets go. */
    private fun tap(midi: Int?, at: Long, heldMs: Long) {
        writer.press(midi?.let { writer.key(it) }, at)
        writer.release(at + heldMs)
    }

    @Test
    fun `a press adds a sixteenth, which takes the length of the hold when let go`() {
        val press = writer.press(writer.key(60), 0)!!
        assertEquals(ScoreWriter.Press(ended = null, rejoinGapMs = null, elapsedMs = 0), press)
        assertEquals(listOf(note(60, SIXTEENTH)), writer.tune)
        assertEquals(Held(60, index = 0), writer.held)
        writer.grow(QUARTER)
        assertEquals(listOf(note(60, QUARTER)), writer.tune)
        val half = hold(HALF)
        assertEquals(ScoreWriter.Ended(60, heldMs = half, length = HALF, added = true), writer.release(half))
        assertEquals(listOf(note(60, HALF)), writer.tune)
        assertNull(writer.held)
        assertNull("nothing held: nothing ends", writer.release(2000))
    }

    @Test
    fun `a held key grows at the writing pace whatever the metronome says`() {
        // 2026-11-17, the user: a held key is counted at its own pace, only to choose a length; 130 a minute since
        // 2026-11-23 ("reduce speed of adding notes to 130, just adding notes, not metronome").
        assertEquals(130, ScoreWriter.WRITING_PULSE.bpm)
        assertEquals(60_000.0 / 130, ScoreWriter.WRITING_PULSE.quarterMs, 1e-9)
        assertEquals(
            listOf(174L, 347L, 693L, 1154L, 1616L),
            generateSequence(0L) { HoldLength.nextChangeMs(it, ScoreWriter.WRITING_PULSE, WHOLE) }.drop(1).take(5).toList(),
        )
        assertEquals(462L, ScoreWriter.TAP_MS)
        val edges = listOf(
            173L to SIXTEENTH, 174L to EIGHTH, 346L to EIGHTH, 347L to QUARTER, 692L to QUARTER, 693L to HALF,
            1153L to HALF, 1154L to DOTTED_HALF, 1615L to DOTTED_HALF, 1616L to WHOLE,
        )
        for ((heldMs, length) in edges) {
            val writer = ScoreWriter()
            writer.press(writer.key(60), 0)
            assertEquals("held $heldMs ms", length, writer.release(heldMs)?.length)
        }
    }

    // A held key's length goes round (2026-12-12, the user: "duration should cycle, when full bar reached it should start
    // from shortest duration"): up to a full bar of the tune's time, two beats there, then from a sixteenth again.

    @Test
    fun `a key held past the full bar comes round to a sixteenth`() {
        tap(67, at = 0, heldMs = 2600)
        assertEquals(listOf(note(67, SIXTEENTH)), writer.tune)
    }

    @Test
    fun `a key held to the second round's quarter writes a quarter`() {
        tap(67, at = 0, heldMs = 3700) // 8.0 beats: the second round's quarter (3462 to 3924 ms)
        assertEquals(listOf(note(67, QUARTER)), writer.tune)
    }

    @Test
    fun `in three-four a hold turns at the dotted half`() {
        writer.retime(TimeSignature.THREE_FOUR)
        tap(67, at = 0, heldMs = 2000) // 4.33 beats: still the top
        tap(69, at = 3000, heldMs = 2100) // 4.55 beats: round again
        assertEquals(listOf(note(67, DOTTED_HALF), note(69, SIXTEENTH)), writer.tune)
    }

    @Test
    fun `the rest key's silence goes round too`() {
        tap(null, at = 0, heldMs = 2600)
        assertEquals(listOf(rest(SIXTEENTH)), writer.tune)
    }

    @Test
    fun `a tie press adds the round's length to the note`() {
        tap(67, at = 0, heldMs = quarter)
        writer.join()
        tap(67, at = 1000, heldMs = 2600)
        assertEquals(listOf(Sounding(Pitch.of(67), QUARTER.duration + SIXTEENTH.duration)), writer.tune)
    }

    @Test
    fun `a rest pressed again after a pause never comes out shorter`() {
        // Since 2026-12-13 (the user's yes to (b)) the rest key goes on with its hold only inside the window, as a note
        // key does: past it a press is a hold of its own, added to the silence. A whole rest and then 0.7 s of the key
        // is a whole and a half, where going on from the whole's time came round to a sixteenth.
        tap(null, at = 0, heldMs = hold(WHOLE))
        tap(null, at = 3000, heldMs = 700)
        assertEquals(listOf(s(16 + 8)), writer.tune)
    }

    @Test
    fun `a rest longer than a bar is made by pressing the rest key again`() {
        writer.retime(TimeSignature.TWO_FOUR) // the top is a half
        tap(null, at = 0, heldMs = hold(HALF))
        tap(null, at = 2_000, heldMs = hold(HALF))
        assertEquals("two bars' rest", listOf(s(16)), writer.tune)
    }

    @Test
    fun `after a new beat the rest key pressed again adds to the silence`() {
        tap(null, at = 0, heldMs = hold(WHOLE))
        writer.retime(TimeSignature.TWO_FOUR) // the whole is past the new top's round
        val press = writer.press(null, 5_000)!!
        assertNull(press.rejoinGapMs)
        assertEquals("the whole rest and the new hold's sixteenth", listOf(s(16 + 1)), writer.tune)
    }

    @Test
    fun `a quick second tap of the rest key adds a sixteenth to its silence`() {
        tap(null, at = 0, heldMs = quarter)
        tap(null, at = 1_000, heldMs = 100)
        assertEquals(listOf(s(4 + 1)), writer.tune)
    }

    @Test
    fun `a bounce just after the wrap goes on in the same round`() {
        writer.press(writer.key(67), 0)
        writer.release(2560) // just past the wrap at 2539: a sixteenth
        writer.press(writer.key(67), 2590) // the touch screen split the hold (30 ms)
        writer.release(3100) // 3100 ms from the first press: the second round's eighth
        assertEquals(listOf(note(67, EIGHTH)), writer.tune)
    }

    @Test
    fun `the rest key writes a rest the same way`() {
        writer.press(null, 0)
        assertEquals(Held(midi = null, index = 0), writer.held)
        assertEquals(ScoreWriter.Ended(null, heldMs = quarter, length = QUARTER, added = true), writer.release(quarter))
        assertEquals(listOf(rest(QUARTER)), writer.tune)
    }

    @Test
    fun `a press over a held key ends that key first`() {
        writer.press(writer.key(60), 0)
        val press = writer.press(writer.key(62), quarter)!!
        assertEquals(ScoreWriter.Ended(60, heldMs = quarter, length = QUARTER, added = true), press.ended)
        assertNull(press.rejoinGapMs)
        assertEquals(listOf(note(60, QUARTER), note(62, SIXTEENTH)), writer.tune)
        assertEquals(Held(62, index = 1), writer.held)
    }

    @Test
    fun `a note key pressed again inside the window goes on with its note, gap included`() {
        tap(60, at = 0, heldMs = 100)
        val press = writer.press(writer.key(60), 100 + ScoreWriter.HOLD_REJOIN_MS)!!
        assertEquals(ScoreWriter.HOLD_REJOIN_MS, press.rejoinGapMs)
        assertEquals("counted from the first press", 100 + ScoreWriter.HOLD_REJOIN_MS, press.elapsedMs)
        assertEquals(Held(60, index = 0), writer.held)
        writer.release(quarter)
        assertEquals(listOf(note(60, QUARTER)), writer.tune)
    }

    @Test
    fun `a note key pressed again past the window is a new note`() {
        tap(60, at = 0, heldMs = 100)
        val press = writer.press(writer.key(60), 100 + ScoreWriter.HOLD_REJOIN_MS + 1)!!
        assertNull(press.rejoinGapMs)
        assertEquals(2, writer.tune.size)
    }

    @Test
    fun `the rest key pressed again after a pause adds a hold of its own to the silence`() {
        tap(null, at = 0, heldMs = quarter) // a quarter rest
        val press = writer.press(null, 5_000)!!
        assertNull("a press, not the hold going on", press.rejoinGapMs)
        assertEquals(0L, press.elapsedMs)
        assertEquals(Held(null, index = 0, key = null, base = QUARTER.duration), writer.held)
        writer.release(5_000 + quarter) // another quarter's hold: a half rest in all
        assertEquals(listOf(rest(HALF)), writer.tune)
    }

    @Test
    fun `the rest key pressed again inside the window goes on with its silence, gap included`() {
        tap(null, at = 0, heldMs = 100)
        val press = writer.press(null, 100 + ScoreWriter.HOLD_REJOIN_MS)!!
        assertEquals(ScoreWriter.HOLD_REJOIN_MS, press.rejoinGapMs)
        assertEquals("counted from the first press", 100 + ScoreWriter.HOLD_REJOIN_MS, press.elapsedMs)
        writer.release(quarter)
        assertEquals(listOf(rest(QUARTER)), writer.tune)
    }

    @Test
    fun `forget, another key, a breath, an erase and another book each end the chance to go on`() {
        val acts: List<(ScoreWriter) -> Unit> = listOf(
            { it.forget() },
            { it.press(1, 101); it.release(102) }, // the D key
            { it.breath() },
            { it.erase() },
            { it.open(score(note(60, EIGHTH))) },
        )
        for (act in acts) {
            val writer = ScoreWriter()
            writer.press(writer.key(60), 0)
            writer.release(100)
            act(writer)
            assertNull(writer.press(writer.key(60), 110)!!.rejoinGapMs)
        }
    }

    @Test
    fun `at the cap a key is held but nothing is added`() {
        val full = ScoreWriter(score(*Array(ScoreWriter.MAX_ITEMS) { note(60, EIGHTH) }))
        full.press(1, 0)
        assertEquals(Held(62, index = null), full.held)
        full.grow(WHOLE)
        assertEquals(ScoreWriter.Ended(62, heldMs = quarter, length = QUARTER, added = false), full.release(quarter))
        assertEquals(ScoreWriter.MAX_ITEMS, full.tune.size)
        assertFalse(full.breath().added)
    }

    @Test
    fun `a breath is never added twice in a row`() {
        tap(60, at = 0, heldMs = 100)
        assertTrue(writer.breath().added)
        assertFalse(writer.breath().added)
        assertEquals(listOf(note(60, SIXTEENTH), Breath), writer.tune)
    }

    @Test
    fun `erase drops the last step, but not while a key is held or from an empty tune`() {
        assertFalse(writer.erase().erased)
        tap(60, at = 0, heldMs = 100)
        writer.press(writer.key(62), 1_000)
        assertFalse(writer.erase().erased)
        writer.release(1_100)
        assertTrue(writer.erase().erased)
        assertEquals(listOf(note(60, SIXTEENTH)), writer.tune)
    }

    // ---- A book with a key signature and a pickup (stage 2): the keys write as in any book ----

    /** The last written note of [writer]'s score. */
    private fun lastNote(writer: ScoreWriter): Pitched = writer.score.measures.last().notes.last() as Pitched

    @Test
    fun `in a tune with one sharp the F key writes F with a natural`() {
        val w = ScoreWriter(score(n(67, 4), key = KeySignature(1))) // the keys start in octave 1: F4
        w.press(3, 0)
        w.release(500)
        assertEquals(Pitch.of(65), lastNote(w).pitch)
        assertEquals(Accidental.NATURAL, lastNote(w).accidental)
        assertEquals(KeySignature(1), w.score.key)
    }

    @Test
    fun `with the sign key it writes F sharp and no sign`() {
        val w = ScoreWriter(score(n(67, 4), key = KeySignature(1)))
        w.sign()
        w.press(3, 0)
        w.release(500)
        assertEquals(Pitch.of(66), lastNote(w).pitch)
        assertNull(lastNote(w).accidental)
    }

    @Test
    fun `a tune wiped empty loses its key signature and its pickup`() {
        val w = ScoreWriter(score(n(67, 4), key = KeySignature(1), pickup = Duration.QUARTER))
        w.erase()
        assertEquals(Score(w.score.time, w.score.tempo), w.score)
    }

    @Test
    fun `a new beat keeps the key signature, and the pickup while it is shorter than the bar`() {
        val w = ScoreWriter(score(n(62, 8), n(67, 16), key = KeySignature(-1), pickup = Duration.HALF))
        w.retime(TimeSignature.THREE_FOUR)
        assertEquals(KeySignature(-1) to Duration.HALF, w.score.key to w.score.pickup)
        w.retime(TimeSignature.TWO_FOUR)
        assertEquals(KeySignature(-1) to Duration.ZERO, w.score.key to w.score.pickup)
    }

    // ---- A key held on a chosen step of a tune hardly longer than its pickup (the review of 2026-11-27): a key goes
    // down as a sixteenth, and that moment's short line must not shorten the pickup for good ----

    @Test
    fun `a key held in place of the pickup's one note keeps the pickup`() {
        val w = ScoreWriter(score(n(64, 4), pickup = Duration.QUARTER)) // E, the quarter before the first bar line
        w.choose(0)
        w.press(3, 0) // F, a sixteenth as it goes down
        w.release(quarter)
        assertEquals(score(n(65, 4), pickup = Duration.QUARTER), w.score)
    }

    @Test
    fun `while that key is held the pickup is as long as the line, up to what it was`() {
        val w = ScoreWriter(score(n(64, 4), pickup = Duration.QUARTER))
        w.choose(0)
        w.press(3, 0)
        assertEquals(score(n(65, 1), pickup = Duration.QUARTER), w.score)
        w.grow(EIGHTH)
        assertEquals(score(n(65, 2), pickup = Duration.QUARTER), w.score)
        w.grow(HALF)
        assertEquals("past the pickup it runs over the bar line", score(n(65, 8), pickup = Duration.QUARTER), w.score)
    }

    @Test
    fun `with a short note after it the pickup comes back too`() {
        val w = ScoreWriter(score(n(64, 4), n(67, 2), pickup = Duration.QUARTER))
        w.choose(0)
        w.press(3, 0) // a sixteenth and an eighth: for a moment the line ends inside the pickup
        w.release(quarter)
        assertEquals(score(n(65, 4), n(67, 2), pickup = Duration.QUARTER), w.score)
    }

    /** What the hold made is what counts: a tune that ends inside its pickup has as pickup what it holds (`Engraver.write`). */
    @Test
    fun `a quick tap in the pickup's place leaves the pickup as short as the tune`() {
        val w = ScoreWriter(score(n(64, 4), pickup = Duration.QUARTER))
        w.choose(0)
        w.press(3, 0)
        w.release(hold(SIXTEENTH))
        assertEquals(Duration.SIXTEENTH, w.score.pickup)
        assertEquals(listOf(note(65, SIXTEENTH)), w.tune)
    }

    @Test
    fun `a bounce of that key goes on under the pickup the hold began with`() {
        val w = ScoreWriter(score(n(64, 4), pickup = Duration.QUARTER))
        w.choose(0)
        w.press(3, 0)
        w.release(20) // the touch screen split the hold: a sixteenth for a moment
        w.press(3, 40)
        w.release(quarter)
        assertEquals(score(n(65, 4), pickup = Duration.QUARTER), w.score)
    }

    @Test
    fun `the rest key going on after a new beat does not bring a dropped pickup back`() {
        val w = ScoreWriter(score(n(62, 8), pickup = Duration.HALF))
        w.press(null, 0)
        w.release(quarter)
        w.retime(TimeSignature.TWO_FOUR) // a half is a whole bar now: no pickup
        w.retime(TimeSignature.FOUR_FOUR)
        assertEquals(Duration.ZERO, w.score.pickup)
        w.press(null, quarter + 30) // a bounce: the same hold goes on, under the pickup the new beat set
        w.release(quarter + 30 + quarter)
        assertEquals(Duration.ZERO, w.score.pickup)
        assertEquals("it went on: one rest, longer", 2, w.tune.size)
    }

    // ---- The join key (2026-11-16): ⌒ joins the next note to the last one, one tap per pair ----

    @Test
    fun `the join key joins the next note to the last one`() {
        tap(60, at = 0, heldMs = quarter)
        assertTrue(writer.join())
        assertTrue(writer.joinWaiting)
        tap(62, at = 1000, heldMs = quarter)
        assertEquals(note(62, QUARTER, joined = true), writer.tune[1])
        assertFalse(writer.joinWaiting)
        tap(64, at = 2000, heldMs = quarter)
        assertFalse("one tap joins one pair", (writer.tune[2] as Sounding).slurred)
    }

    @Test
    fun `a second tap cancels the join`() {
        tap(60, at = 0, heldMs = quarter)
        assertTrue(writer.join())
        assertFalse(writer.join())
        assertFalse(writer.joinWaiting)
        tap(62, at = 1000, heldMs = quarter)
        assertFalse((writer.tune[1] as Sounding).slurred)
    }

    @Test
    fun `the rest key cancels a waiting join`() {
        tap(60, at = 0, heldMs = quarter)
        writer.join()
        assertEquals("the press says it dropped the join", ScoreWriter.Dropped(join = true), writer.press(null, 1000)!!.dropped)
        writer.release(1000 + quarter)
        assertFalse(writer.joinWaiting)
        assertEquals("a note key spends a join, it drops nothing", ScoreWriter.Dropped(), writer.press(writer.key(62), 2000)!!.dropped)
        writer.release(2000 + quarter)
        assertFalse((writer.tune[2] as Sounding).slurred)
    }

    @Test
    fun `the breath cancels a waiting join`() {
        tap(60, at = 0, heldMs = quarter)
        writer.join()
        assertEquals("the breath says it dropped the join", ScoreWriter.Dropped(join = true), writer.breath().dropped)
        assertFalse(writer.joinWaiting)
    }

    @Test
    fun `erase while a join waits cancels the join and erases nothing, the next erase erases`() {
        tap(60, at = 0, heldMs = quarter)
        writer.join()
        assertEquals(ScoreWriter.Erase(ScoreWriter.Dropped(join = true), erased = false), writer.erase())
        assertEquals(1, writer.tune.size)
        assertFalse(writer.joinWaiting)
        assertEquals(ScoreWriter.Erase(ScoreWriter.Dropped(), erased = true), writer.erase())
        assertTrue(writer.tune.isEmpty())
    }

    @Test
    fun `nothing to join from refuses the key`() {
        assertFalse(ScoreWriter.canJoin(writer.tune, null, writer.caret))
        assertFalse(writer.join())
        assertFalse(writer.joinWaiting)
        tap(60, at = 0, heldMs = quarter)
        writer.breath()
        assertFalse(ScoreWriter.canJoin(writer.tune, null, writer.caret))
        assertFalse(writer.join())
        tap(null, at = 1000, heldMs = quarter)
        assertFalse(writer.join())
    }

    @Test
    fun `a join while a key is held joins the held note to the next`() {
        writer.press(writer.key(60), 0)
        assertTrue(writer.join())
        writer.press(writer.key(62), 200) // ends 60
        assertEquals(note(60, EIGHTH), writer.tune[0])
        assertEquals(note(62, SIXTEENTH, joined = true), writer.tune[1])
    }

    @Test
    fun `a join ends the rejoin window, so the same key again is a tie, the one note growing`() {
        tap(60, at = 0, heldMs = quarter)
        writer.join()
        val press = writer.press(writer.key(60), quarter + 20) // 20 ms after the release: inside HOLD_REJOIN_MS, but the join came between
        assertNull("a press, not the hold going on", press?.rejoinGapMs)
        assertEquals(listOf(n(60, 5)), writer.tune) // the quarter and the sixteenth the press begins with
        assertEquals(Held(60, index = 0, base = Duration(4)), writer.held)
    }

    @Test
    fun `dropWaiting says whether a join waited, and another book drops it`() {
        tap(60, at = 0, heldMs = quarter)
        writer.join()
        assertEquals(ScoreWriter.Dropped(join = true), writer.dropWaiting())
        assertEquals(ScoreWriter.Dropped(), writer.dropWaiting())
        writer.join()
        writer.open(Score())
        assertFalse(writer.joinWaiting)
    }

    @Test
    fun `a key that bounces while a join waits keeps the join for the next note`() {
        // The final review of 2026-11-16: a touch screen reporting one hold as two (HOLD_REJOIN_MS) spent the join.
        writer.press(writer.key(60), 0)
        writer.join()
        writer.release(quarter)
        writer.press(writer.key(60), quarter + 20) // the same hold going on
        assertTrue(writer.joinWaiting)
        writer.press(writer.key(62), 800)
        assertTrue((writer.tune[1] as Sounding).slurred)
    }

    // ---- The ♯♭ key (2026-11-17): the next note its letter's sharp or flat, one tap per note ----

    @Test
    fun `the sign key makes the next note its letter's sharp or flat, once`() {
        assertTrue(writer.sign())
        assertTrue(writer.signWaiting)
        assertEquals(63, writer.writes(writer.key(64)))
        writer.press(writer.key(64), 0)
        assertEquals(listOf(note(63, SIXTEENTH)), writer.tune)
        assertEquals(Held(63, index = 0, key = 2), writer.held)
        assertFalse("spent by the note", writer.signWaiting)
        assertEquals(64, writer.writes(writer.key(64)))
        writer.release(quarter)
        assertEquals(listOf(note(63, QUARTER)), writer.tune)
        writer.press(writer.key(64), 1000)
        assertEquals(note(64, SIXTEENTH), writer.tune[1])
    }

    @Test
    fun `a second tap drops the sign`() {
        assertTrue(writer.sign())
        assertFalse(writer.sign())
        assertFalse(writer.signWaiting)
        assertEquals(64, writer.writes(writer.key(64)))
    }

    @Test
    fun `while the sign waits D and A write nothing and do not end a held key`() {
        writer.press(writer.key(60), 0)
        writer.sign()
        assertNull(writer.writes(writer.key(62)))
        assertNull(writer.writes(writer.key(69)))
        assertEquals("C6 takes its sharp since the range runs to C7", 85, writer.writes(writer.key(84)))
        assertNull(writer.press(writer.key(62), 100))
        assertEquals(Held(60, index = 0), writer.held)
        assertEquals(listOf(note(60, SIXTEENTH)), writer.tune)
        assertTrue(writer.signWaiting)
    }

    @Test
    fun `the rest and the breath leave the sign waiting`() {
        tap(60, at = 0, heldMs = quarter)
        writer.sign()
        tap(null, at = 1000, heldMs = quarter)
        assertTrue(writer.signWaiting)
        writer.breath()
        assertTrue(writer.signWaiting)
        tap(65, at = 2000, heldMs = quarter)
        assertEquals(note(66, QUARTER), writer.tune.last())
    }

    @Test
    fun `erase drops a waiting sign and a waiting join together and erases nothing`() {
        tap(60, at = 0, heldMs = quarter)
        writer.join()
        writer.sign()
        assertEquals(ScoreWriter.Erase(ScoreWriter.Dropped(join = true, sign = true), erased = false), writer.erase())
        assertEquals(1, writer.tune.size)
        assertFalse(writer.joinWaiting)
        assertFalse(writer.signWaiting)
        assertTrue(writer.erase().erased)
        assertTrue(writer.tune.isEmpty())
    }

    @Test
    fun `erase drops a waiting sign alone and erases nothing`() {
        tap(60, at = 0, heldMs = quarter)
        writer.sign()
        assertEquals(ScoreWriter.Erase(ScoreWriter.Dropped(sign = true), erased = false), writer.erase())
        assertEquals(1, writer.tune.size)
        assertFalse(writer.signWaiting)
    }

    @Test
    fun `dropWaiting says whether a sign waited, and another book drops it`() {
        writer.sign()
        assertEquals(ScoreWriter.Dropped(sign = true), writer.dropWaiting())
        assertEquals(ScoreWriter.Dropped(), writer.dropWaiting())
        writer.sign()
        writer.open(Score())
        assertFalse(writer.signWaiting)
    }

    @Test
    fun `a bounce on a signed key goes on with the signed note`() {
        writer.sign()
        writer.press(writer.key(64), 0)
        writer.release(quarter)
        val press = writer.press(writer.key(64), quarter + 30) // 30 ms after the release: the same hold going on, the key white again
        assertEquals(30L, press?.rejoinGapMs)
        assertEquals(listOf(note(63, QUARTER)), writer.tune)
        assertEquals(Held(63, index = 0, key = 2), writer.held)
    }

    @Test
    fun `a tap on the sign while a key is held keeps the hold and the sign waits for the next press`() {
        writer.press(writer.key(60), 0)
        assertTrue(writer.sign())
        assertEquals(Held(60, index = 0), writer.held)
        writer.press(writer.key(65), quarter)
        assertEquals(listOf(note(60, QUARTER), note(66, SIXTEENTH)), writer.tune)
    }

    @Test
    fun `the sign ends the rejoin window, so the same key again is a new signed note`() {
        tap(64, at = 0, heldMs = 200)
        writer.sign()
        writer.press(writer.key(64), 220) // 20 ms after the release: inside HOLD_REJOIN_MS, but the sign came between
        assertEquals(listOf(note(64, EIGHTH), note(63, SIXTEENTH)), writer.tune)
    }

    @Test
    fun `a sign and a join together write a signed joined note`() {
        tap(60, at = 0, heldMs = quarter)
        writer.join()
        writer.sign()
        tap(67, at = 1000, heldMs = quarter)
        assertEquals(note(68, QUARTER, joined = true), writer.tune[1])
        assertFalse(writer.joinWaiting)
        assertFalse(writer.signWaiting)
    }

    @Test
    fun `a signed press at the cap sounds, adds nothing and spends the sign`() {
        val full = ScoreWriter(score(*Array(ScoreWriter.MAX_ITEMS) { note(60, EIGHTH) }))
        full.sign()
        full.press(6, 0) // the B key
        assertEquals(Held(70, index = null, key = 6), full.held)
        assertFalse(full.signWaiting)
        assertEquals(ScoreWriter.MAX_ITEMS, full.tune.size)
    }

    @Test
    fun `a bounce on a key held when the sign was tapped goes on with its note and keeps the sign`() {
        // The final review of 2026-11-17: D held, ♯♭ tapped (D writes nothing now), the screen splits the hold.
        writer.press(writer.key(62), 0)
        writer.sign()
        writer.release(quarter)
        assertTrue("the same hold going on is taken", writer.takes(writer.key(62), quarter + 20))
        assertFalse("a fresh press of D is not", writer.takes(writer.key(62), quarter + 200))
        val press = writer.press(writer.key(62), quarter + 20)
        assertEquals(20L, press?.rejoinGapMs)
        assertEquals(Held(62, index = 0), writer.held)
        assertTrue("the sign still waits for the next note", writer.signWaiting)
        assertEquals(listOf(note(62, QUARTER)), writer.tune)
    }

    // ---- The octave pills (2026-11-18): the letter keys write in the chosen octave until another is chosen ----

    @Test
    fun `the keys write in the chosen octave until another is chosen`() {
        assertEquals(1, writer.octave)
        assertTrue(writer.chooseOctave(2))
        writer.press(0, 0)
        writer.release(quarter)
        writer.press(1, 1000)
        writer.release(1000 + quarter)
        assertEquals(listOf(note(72, QUARTER), note(74, QUARTER)), writer.tune)
        assertTrue(writer.chooseOctave(1))
        writer.press(6, 2000)
        assertEquals(Held(71, index = 2), writer.held)
    }

    @Test
    fun `the chosen pill again changes nothing`() {
        writer.press(0, 0)
        writer.release(quarter)
        assertFalse(writer.chooseOctave(1))
        assertEquals("the same hold goes on", 60L, writer.press(0, quarter + 60)?.rejoinGapMs)
        assertFalse(writer.chooseOctave(0))
        assertFalse(writer.chooseOctave(5))
        assertEquals(1, writer.octave)
    }

    @Test
    fun `a pill ends the rejoin window`() {
        writer.press(0, 0)
        writer.release(quarter)
        writer.chooseOctave(2)
        assertNull("a new note, not the hold going on", writer.press(0, quarter + 60)?.rejoinGapMs)
        assertEquals(listOf(60, 72), writer.tune.map { (it as Sounding).midi })
    }

    @Test
    fun `a pill leaves a held note and a waiting sign and join`() {
        writer.press(0, 0)
        writer.join()
        writer.sign()
        writer.chooseOctave(3)
        assertEquals(Held(60, index = 0), writer.held)
        assertTrue(writer.joinWaiting)
        assertTrue(writer.signWaiting)
        assertEquals(60, writer.release(quarter)?.midi)
    }

    @Test
    fun `a bounce on a key held when a pill was tapped goes on with its note`() {
        // The pill's twin of the ♯♭ rule: C held, pill 2 tapped, the screen splits the hold.
        writer.press(0, 0)
        writer.chooseOctave(2)
        writer.release(quarter)
        assertEquals(20L, writer.press(0, quarter + 20)?.rejoinGapMs)
        assertEquals(Held(60, index = 0), writer.held)
        assertEquals(listOf(note(60, QUARTER)), writer.tune)
    }

    @Test
    fun `in octave four only c writes`() {
        writer.chooseOctave(4)
        assertEquals(96, writer.writes(0))
        for (letter in 1..6) assertNull("$letter", writer.writes(letter))
        writer.sign()
        assertNull("cis4 is past the range", writer.writes(0))
    }

    @Test
    fun `another book keeps the octave`() {
        writer.chooseOctave(3)
        writer.open(score(note(67, QUARTER)))
        assertEquals(3, writer.octave)
    }

    // A step chosen on the staff, for the keys to change (since 2026-11-24, spec 2026-11-24-flute-edit-a-note-design.md).

    /** Writes c¹ d¹ e¹, each a quarter, a second apart. */
    private fun cde() {
        tap(60, at = 0, heldMs = quarter)
        tap(62, at = 1000, heldMs = quarter)
        tap(64, at = 2000, heldMs = quarter)
    }

    @Test
    fun `a key pressed on the selected step changes it in place, its length from the hold, and ends the choice`() {
        cde()
        writer.choose(1)
        writer.press(writer.key(67), 3000)
        assertEquals(Held(67, index = 1, replaces = true), writer.held)
        assertEquals("chosen while the key is held", 1, writer.selected)
        val ended = writer.release(3000 + hold(HALF))!!
        assertTrue(ended.replaced)
        assertEquals(listOf(note(60, QUARTER), note(67, HALF), note(64, QUARTER)), writer.tune)
        assertNull("the key that changed it let the choice go", writer.selected)
        writer.press(writer.key(69), 4000)
        writer.release(4000 + hold(EIGHTH))
        // Since the user's C (2026-12-12) the caret stays after the step changed; the next key wrote at the end until then.
        assertEquals(
            "the next key writes right after it",
            listOf(note(60, QUARTER), note(67, HALF), note(69, EIGHTH), note(64, QUARTER)),
            writer.tune,
        )
    }

    @Test
    fun `a bounce of the key goes on with the chosen step's note`() {
        cde()
        writer.choose(1)
        writer.press(writer.key(67), 3000)
        writer.release(3000 + quarter)
        assertNull(writer.selected)
        writer.press(writer.key(67), 3000 + quarter + 30) // the touch screen split one hold in two
        assertEquals(Held(67, index = 1, replaces = true), writer.held)
        assertEquals("chosen again while it goes on", 1, writer.selected)
        writer.release(3000 + hold(HALF))
        assertEquals(listOf(note(60, QUARTER), note(67, HALF), note(64, QUARTER)), writer.tune)
        assertNull(writer.selected)
    }

    @Test
    fun `the rest key and the breath key change the selected step too`() {
        tap(60, at = 0, heldMs = quarter)
        tap(62, at = 1000, heldMs = quarter)
        writer.choose(0)
        writer.press(null, 2000)
        writer.release(2000 + quarter)
        assertEquals(listOf(rest(QUARTER), note(62, QUARTER)), writer.tune)
        assertNull("the rest key let the choice go", writer.selected)
        // A breath belongs to the step before it (2026-11-26): it takes the second step's place, never the first's.
        writer.choose(1)
        val breath = writer.breath()
        assertTrue(breath.added)
        assertTrue(breath.replaced)
        assertEquals(listOf(rest(QUARTER), Breath), writer.tune)
        assertNull("so did the breath key", writer.selected)
    }

    @Test
    fun `a selected step is changed at the cap, where nothing can be added`() {
        repeat(ScoreWriter.MAX_ITEMS) { tap(60, at = it * 1000L, heldMs = quarter) }
        writer.choose(5)
        writer.press(writer.key(62), 999_000)
        writer.release(999_000 + quarter)
        assertEquals(note(62, QUARTER), writer.tune[5])
        assertEquals(ScoreWriter.MAX_ITEMS, writer.tune.size)
    }

    @Test
    fun `the sign and the octave apply to the replacement, and a join only when the key waits`() {
        tap(60, at = 0, heldMs = quarter)
        writer.join()
        tap(62, at = 1000, heldMs = quarter) // d joined to c
        writer.choose(1)
        writer.press(writer.key(64), 2000)
        writer.release(2000 + quarter)
        assertEquals("a replacement made without ⌒ is not joined", note(64, QUARTER), writer.tune[1])
        writer.choose(1)
        writer.sign()
        writer.chooseOctave(2)
        assertTrue(writer.join())
        writer.press(3, 3000) // F, with the sign, in octave 2
        writer.release(3000 + quarter)
        assertEquals(note(78, QUARTER, joined = true), writer.tune[1]) // F♯5, joined to the c before it
    }

    @Test
    fun `the join key needs a note before the selected step`() {
        tap(null, at = 0, heldMs = quarter)
        tap(62, at = 1000, heldMs = quarter)
        writer.choose(1)
        assertFalse(ScoreWriter.canJoin(writer.tune, writer.selected, writer.caret))
        assertFalse(writer.join())
        writer.choose(0)
        assertFalse(ScoreWriter.canJoin(writer.tune, 0, writer.caret))
        writer.unselect()
        assertFalse("the caret stays after the rest (the user's C, 2026-12-12)", ScoreWriter.canJoin(writer.tune, null, writer.caret))
        writer.placeCaret(2)
        assertTrue(ScoreWriter.canJoin(writer.tune, null, writer.caret))
    }

    @Test
    fun `erase with a selection removes the selected step, after a waiting join or sign goes first`() {
        cde()
        writer.choose(1)
        writer.sign()
        assertEquals(ScoreWriter.Erase(ScoreWriter.Dropped(sign = true), erased = false), writer.erase())
        assertEquals(ScoreWriter.Erase(ScoreWriter.Dropped(), erased = true, selected = true), writer.erase())
        assertEquals(listOf(note(60, QUARTER), note(64, QUARTER)), writer.tune)
        assertNull(writer.selected)
        // The last step until the user's C (2026-12-12); now a backspace from where the chosen step was.
        assertTrue("no selection: the step before the caret", writer.erase().erased)
        assertEquals(listOf(note(64, QUARTER)), writer.tune)
    }

    @Test
    fun `the note after a removed or silenced step loses its join`() {
        tap(60, at = 0, heldMs = quarter)
        writer.join()
        tap(62, at = 1000, heldMs = quarter)
        writer.join()
        tap(64, at = 2000, heldMs = quarter) // c ⌒ d ⌒ e
        writer.choose(1)
        writer.press(writer.key(65), 3000)
        writer.release(3000 + quarter)
        assertEquals("a note in its place keeps the next note's join", note(64, QUARTER, joined = true), writer.tune[2])
        writer.choose(1)
        writer.press(null, 4000) // the chosen step becomes a rest
        writer.release(4000 + quarter)
        assertEquals(note(64, QUARTER), writer.tune[2])
        writer.placeCaret(writer.tune.size) // the caret stood after the rest (the user's C, 2026-12-12)
        tap(60, at = 5000, heldMs = quarter)
        writer.join()
        tap(62, at = 6000, heldMs = quarter) // … c ⌒ d at the end
        writer.choose(3)
        writer.erase() // removes the c the last d is joined to
        assertEquals(note(62, QUARTER), writer.tune.last())
    }

    @Test
    fun `a tap while a key is held selects nothing`() {
        tap(60, at = 0, heldMs = quarter)
        writer.press(writer.key(62), 1000)
        assertFalse(writer.tapStep(0))
        assertNull(writer.selected)
    }

    @Test
    fun `the selection never points outside the tune`() {
        tap(60, at = 0, heldMs = quarter)
        tap(62, at = 1000, heldMs = quarter)
        assertFalse(writer.tapStep(2))
        assertFalse(writer.tapStep(-1))
        writer.choose(1)
        writer.open(score(note(60, QUARTER)))
        assertNull(writer.selected)
        writer.choose(0)
        writer.erase()
        assertNull(writer.selected)
        assertTrue(writer.tune.isEmpty())
    }

    @Test
    fun `choosing a step drops a waiting join, which then runs from the note before the chosen step`() {
        cde()
        assertTrue(writer.join())
        writer.tapStep(0)
        assertFalse("the note it would join from changed", writer.joinWaiting)
        writer.choose(0)
        writer.press(writer.key(65), 3000)
        writer.release(3000 + quarter)
        assertEquals(note(65, QUARTER), writer.tune[0])
        assertNull("no note before the first step", ScoreWriter.joinFrom(writer.tune, 0, caret = 1))
        assertEquals(0, ScoreWriter.joinFrom(writer.tune, 1, caret = 2))
        assertEquals("nothing chosen: the note before the caret", 2, ScoreWriter.joinFrom(writer.tune, null, caret = 3))
        assertEquals(0, ScoreWriter.joinFrom(writer.tune, null, caret = 1))
        writer.choose(1)
        assertTrue(writer.join())
        writer.tapStep(1) // let go: the join would now run from the note before the caret
        assertFalse(writer.joinWaiting)
    }

    /**
     * Until the user's C (2026-12-12) the rest key pressed again wrote a new rest at the end; the caret now stands after
     * the rest written in the chosen step's place, and past the rejoin window a press adds to that silence.
     */
    @Test
    fun `the rest key again after changing the chosen step adds to that silence at the caret`() {
        cde()
        writer.choose(1)
        writer.press(null, 3000)
        writer.release(3000 + hold(HALF))
        assertEquals(rest(HALF), writer.tune[1])
        writer.press(null, 5000)
        writer.release(5000 + quarter)
        assertEquals(listOf(note(60, QUARTER), rest(DOTTED_HALF), note(64, QUARTER)), writer.tune)
    }

    @Test
    fun `the card beside the notes puts the caret at the end, where the rest key then writes`() {
        cde()
        writer.choose(1)
        writer.press(null, 3000)
        writer.release(3000 + quarter)
        writer.placeCaret(writer.tune.size)
        writer.press(null, 5000)
        writer.release(5000 + quarter)
        assertEquals(
            listOf(note(60, QUARTER), rest(QUARTER), note(64, QUARTER), rest(QUARTER)),
            writer.tune,
        )
    }

    @Test
    fun `no two breaths side by side, by a breath on the chosen step or by erasing between two`() {
        tap(60, at = 0, heldMs = quarter)
        writer.breath()
        tap(62, at = 1000, heldMs = quarter)
        writer.breath()
        tap(64, at = 2000, heldMs = quarter) // c , d , e
        writer.choose(2)
        assertFalse(writer.breath().added)
        assertEquals(note(62, QUARTER), writer.tune[2])
        writer.erase() // d goes, and the two breaths would meet
        assertEquals(listOf(note(60, QUARTER), Breath, note(64, QUARTER)), writer.tune)
    }

    @Test
    fun `letting the chosen step go drops a waiting join`() {
        cde()
        writer.choose(1)
        assertTrue(writer.join())
        assertTrue(writer.unselect())
        assertFalse("the note it would join from changed", writer.joinWaiting)
    }

    // The review of 2026-11-24.

    @Test
    fun `the join key does nothing while a key is held on the chosen step`() {
        // The join it set outlived the choice, and the next note, written at the end, came out joined to the last
        // step, even a rest.
        tap(60, at = 0, heldMs = quarter)
        tap(62, at = 1000, heldMs = quarter)
        tap(null, at = 2000, heldMs = quarter) // c d 💤
        writer.choose(1)
        writer.press(writer.key(64), 3000)
        assertFalse("faded", ScoreWriter.canJoin(writer.tune, writer.selected, writer.caret, writer.held))
        assertFalse("the step before the chosen one is not what the next note follows", writer.join())
        assertFalse(writer.joinWaiting)
        writer.release(3000 + quarter)
        tap(65, at = 4000, heldMs = quarter)
        // Since the user's C (2026-12-12) the next note goes right after the held one, at the caret, and is not joined;
        // it was written at the end until then.
        assertEquals(
            listOf(note(60, QUARTER), note(64, QUARTER), note(65, QUARTER), rest(QUARTER)),
            writer.tune,
        )
    }

    @Test
    fun `a key held at the end still joins its note to the next`() {
        tap(60, at = 0, heldMs = quarter)
        writer.press(writer.key(62), 1000)
        assertTrue(ScoreWriter.canJoin(writer.tune, writer.selected, writer.caret, writer.held))
        assertTrue(writer.join())
        writer.press(writer.key(64), 1000 + quarter)
        assertEquals(note(64, SIXTEENTH, joined = true), writer.tune.last())
    }

    @Test
    fun `a key held on the chosen step keeps the choice until it is let go`() {
        cde()
        writer.choose(1)
        writer.press(writer.key(65), 3000)
        assertFalse("nothing while a key is held, as a tap on a step", writer.unselect())
        assertEquals(1, writer.selected)
        writer.release(3000 + quarter)
        assertNull(writer.selected)
    }

    @Test
    fun `a press writes a sixteenth that becomes an eighth at 174 ms`() {
        tap(60, at = 0, heldMs = 173)
        assertEquals(note(60, SIXTEENTH), writer.tune.last())
        tap(62, at = 1000, heldMs = 174)
        assertEquals(note(62, EIGHTH), writer.tune.last())
    }

    @Test
    fun `a quick tap on the rest key writes a sixteenth rest`() {
        tap(null, at = 0, heldMs = 90)
        assertEquals(listOf(rest(SIXTEENTH)), writer.tune)
    }

    @Test
    fun `a bounce within the rejoin window grows the sixteenth on, not a second note`() {
        // A touch screen reports one hold as two: up at 80 ms, down again 40 ms later, inside HOLD_REJOIN_MS.
        writer.press(writer.key(60), 0)
        writer.release(80)
        assertEquals(listOf(note(60, SIXTEENTH)), writer.tune)
        writer.press(writer.key(60), 120)
        writer.release(400)
        assertEquals(listOf(note(60, QUARTER)), writer.tune)
    }

    // ---- Part 3 (2026-11-25, "acts as one note"): since 2026-11-26 a tie is one note, so it is chosen, changed and erased as one ----

    /** d¹, then c¹ slurred to from it and tied on as an eighth (one note, step 1), then e¹ slurred on from it. */
    private val tied = score(note(62, QUARTER), note(60, QUARTER, joined = true), note(60, EIGHTH, joined = true), note(64, QUARTER, joined = true))

    @Test
    fun `a tied note is one step`() {
        writer.open(tied)
        assertEquals(listOf(n(62, 4), n(60, 6, slurred = true), n(64, 4, slurred = true)), writer.tune)
        writer.choose(1)
        assertEquals(1, writer.selected)
    }

    @Test
    fun `a key replaces the whole tie with the one note it writes`() {
        writer.open(tied)
        writer.choose(1)
        writer.press(writer.key(64), 0)
        // The replacement joins nothing (no ⌒ waited); e¹ after it was slurred to it, the same note: one note with it.
        assertEquals(Held(64, index = 1, replaces = true, base = Duration(4)), writer.held)
        writer.release(500)
        assertEquals(listOf(n(62, 4), n(64, 8)), writer.tune)
        assertNull(writer.selected)
    }

    @Test
    fun `a rest written over the tie drops the join of the note after it`() {
        writer.open(tied)
        writer.choose(1)
        writer.press(null, 0)
        writer.release(500)
        assertEquals(listOf(note(62, QUARTER), rest(QUARTER), note(64, QUARTER)), writer.tune)
    }

    @Test
    fun `a breath written over the tie takes its place whole`() {
        writer.open(tied)
        writer.choose(1)
        writer.breath()
        assertEquals(listOf(note(62, QUARTER), Breath, note(64, QUARTER)), writer.tune)
    }

    @Test
    fun `the sponge erases the whole tie`() {
        writer.open(tied)
        writer.choose(1)
        assertTrue(writer.erase().erased)
        assertEquals(listOf(note(62, QUARTER), note(64, QUARTER)), writer.tune)
        assertNull(writer.selected)
    }

    @Test
    fun `a tie at the tune's end is erased whole`() {
        writer.open(score(note(62, QUARTER), note(60, QUARTER, joined = true), note(60, EIGHTH, joined = true)))
        writer.choose(1)
        writer.erase()
        assertEquals(listOf(note(62, QUARTER)), writer.tune)
    }

    // ---- The score (2026-11-26, the MusicXML stage): the spec's list of what the keys do otherwise ----

    private val g = NoteSpelling.letterOf(67)

    /** Presses the letter key [key] (null: the rest key) at [at] and lets go after [ScoreWriter.TAP_MS], a quarter. */
    private fun ScoreWriter.tap(key: Int?, at: Long) {
        press(key, at)
        release(at + ScoreWriter.TAP_MS)
    }

    /**
     * A score from elsewhere with a slur left open over a rest (the final review of 2026-11-26): a note of the pitch before
     * the rest pressed after it grows as its own note, and its index stays the line's.
     */
    @Test
    fun `a note pressed after a slur left open over a rest grows as its own note`() {
        val foreign = Score(
            TimeSignature.FOUR_FOUR, 100,
            listOf(
                Measure(listOf(Pitched(Pitch.of(67), NoteValue.QUARTER, slurStart = true), Rest(NoteValue.QUARTER), Rest(NoteValue.HALF))),
                Measure(listOf(Pitched(Pitch.of(69), NoteValue.QUARTER))),
            ),
        )
        val writer = ScoreWriter(foreign)
        writer.press(writer.key(69), 0)
        assertEquals(3, writer.held?.index)
        writer.grow(EIGHTH)
        writer.release(hold(EIGHTH))
        assertEquals(listOf(n(67, 4), s(12), n(69, 4), n(69, 2)), writer.tune)
    }

    /**
     * ⌒ with a step chosen, and the key of the step before it (a gap the final review found untested): the note written
     * in the chosen step's place is a tie onto the step before, so the key holds that note on, from its length; a bounce
     * of the finger goes on with it.
     */
    @Test
    fun `a chosen step joined to the note before by its own pitch makes that note longer`() {
        writer.tap(NoteSpelling.letterOf(60), 0)
        writer.tap(NoteSpelling.letterOf(62), 1_000)
        writer.tap(NoteSpelling.letterOf(64), 2_000) // C D E, quarters
        writer.choose(2)
        writer.join()
        writer.press(NoteSpelling.letterOf(62), 3_000)
        assertEquals(listOf(n(60, 4), n(62, 5)), writer.tune)
        assertEquals(Held(62, index = 1, replaces = true, base = Duration(4)), writer.held)
        assertEquals(1, writer.selected)
        writer.release(3_050)
        writer.press(NoteSpelling.letterOf(62), 3_080) // the finger bounced: the same hold goes on
        assertEquals(1, writer.held?.index)
        writer.release(3_000 + ScoreWriter.TAP_MS)
        assertEquals(listOf(n(60, 4), n(62, 8)), writer.tune)
    }

    @Test
    fun `a tie press makes the last note longer and adds nothing`() {
        writer.tap(g, 0)
        writer.join()
        writer.press(g, 5_000)
        assertEquals(Held(67, index = 0, key = g, base = Duration(4)), writer.held)
        assertEquals(listOf(n(67, 5)), writer.tune) // a quarter and the sixteenth a press begins with
        writer.release(5_000 + ScoreWriter.TAP_MS)
        assertEquals(listOf(n(67, 8)), writer.tune)
    }

    @Test
    fun `the sponge takes a tied note whole`() {
        writer.tap(g, 0)
        writer.join()
        writer.tap(g, 5_000)
        assertEquals(ScoreWriter.Erase(ScoreWriter.Dropped(), erased = true), writer.erase())
        assertEquals(emptyList<LineItem>(), writer.tune)
    }

    @Test
    fun `the rest key after something else happened makes the silence longer`() {
        writer.tap(null, 0)
        writer.forget()
        writer.press(null, 9_000)
        assertEquals(Held(null, index = 0, key = null, base = Duration(4)), writer.held)
        writer.release(9_000 + ScoreWriter.TAP_MS)
        assertEquals(listOf(s(8)), writer.tune)
    }

    @Test
    fun `a rest written beside a silence joins it, and the held key follows`() {
        writer.tap(g, 0)
        writer.tap(null, 1_000)
        writer.tap(g, 2_000)
        writer.tap(null, 3_000) // G rest G rest
        writer.choose(2)
        writer.press(null, 9_000) // the second G becomes a rest
        assertEquals(listOf(n(67, 4), s(9)), writer.tune)
        assertEquals(1, writer.held?.index)
        assertEquals(8, writer.held?.base?.sixteenths)
        assertEquals(1, writer.selected)
    }

    @Test
    fun `a breath does nothing on an empty staff and does not take the first step's place`() {
        assertEquals(ScoreWriter.BreathTap(added = false, dropped = ScoreWriter.Dropped()), writer.breath())
        writer.tap(g, 0)
        writer.choose(0)
        assertFalse(writer.breath().added)
        assertEquals(listOf(n(67, 4)), writer.tune)
    }

    @Test
    fun `a press that only makes the last silence longer is taken at the cap, a new note is not`() {
        repeat(ScoreWriter.MAX_ITEMS - 1) { writer.tap(g, it * 1_000L) }
        writer.tap(null, 800_000)
        writer.forget()
        writer.press(null, 900_000)
        assertEquals(ScoreWriter.MAX_ITEMS - 1, writer.held?.index)
        assertEquals(ScoreWriter.MAX_ITEMS, writer.tune.size)
        writer.release(900_000 + ScoreWriter.TAP_MS)
        writer.press(g, 950_000)
        assertNull(writer.held?.index)
        assertEquals(ScoreWriter.MAX_ITEMS, writer.tune.size)
    }

    @Test
    fun `a new beat rewrites the bars and keeps the line, the choice and what waits`() {
        writer.tap(g, 0)
        writer.tap(g, 1_000)
        writer.tap(g, 2_000)
        writer.choose(1)
        writer.sign()
        val line = writer.tune
        assertTrue(writer.retime(TimeSignature.TWO_FOUR))
        assertEquals(TimeSignature.TWO_FOUR, writer.score.time)
        assertEquals(listOf(8, 4), writer.score.measures.map { it.duration.sixteenths })
        assertEquals(line, writer.tune)
        assertEquals(1, writer.selected)
        assertTrue(writer.signWaiting)
    }

    @Test
    fun `the bars before a change stay the objects they were`() {
        repeat(9) { writer.tap(g, it * 1_000L) } // 4/4: two full bars and a quarter
        val first = writer.score.measures[0]
        writer.tap(0, 20_000)
        assertSame(first, writer.score.measures[0])
    }

    // ---- The caret (2026-12-12, the user's pick C, spec `2026-12-12-flute-writing-caret-and-length-round-design.md`): a
    // tap puts it after a step, a key adds at it, a tap on the step it stands after chooses that step ----

    @Test
    fun `a new writer's caret is at the end, and so is an opened book's`() {
        assertEquals(0, writer.caret)
        cde()
        assertEquals(3, writer.caret)
        writer.tapStep(0)
        writer.open(score(n(60, 4), n(62, 4), n(64, 4), n(65, 4), n(67, 4)))
        assertEquals(5, writer.caret)
    }

    @Test
    fun `a tap puts the caret after a step, a second tap chooses it, a third lets it go`() {
        cde()
        assertTrue(writer.tapStep(0))
        assertEquals(1, writer.caret)
        assertNull(writer.selected)
        writer.tapStep(0)
        assertEquals(0, writer.selected)
        assertEquals(1, writer.caret)
        writer.tapStep(0)
        assertNull(writer.selected)
        assertEquals(1, writer.caret)
    }

    @Test
    fun `a tap on the step just written chooses it at once`() {
        cde()
        writer.tapStep(2)
        assertEquals(2, writer.selected)
    }

    @Test
    fun `a tap on another step while one is chosen moves the caret and chooses nothing`() {
        cde()
        writer.tapStep(2)
        writer.tapStep(0)
        assertNull(writer.selected)
        assertEquals(1, writer.caret)
    }

    @Test
    fun `a tap off the tune or while a key is held changes nothing`() {
        cde()
        assertFalse(writer.tapStep(3))
        assertFalse(writer.tapStep(-1))
        assertEquals(3, writer.caret)
        writer.press(writer.key(65), 3_000)
        assertFalse(writer.tapStep(0))
        assertEquals(4, writer.caret)
        assertNull(writer.selected)
    }

    @Test
    fun `a tap drops a waiting join and closes the sticker face`() {
        cde()
        writer.join()
        writer.tapStep(0)
        assertFalse(writer.joinWaiting)
        writer.stickers()
        writer.tapStep(1)
        assertFalse(writer.stickersOpen)
    }

    @Test
    fun `the clef and the card place the caret`() {
        cde()
        writer.tapStep(2) // chosen
        assertTrue(writer.placeCaret(0))
        assertEquals(0, writer.caret)
        assertNull(writer.selected)
        writer.placeCaret(2)
        assertEquals(2, writer.caret)
        writer.placeCaret(writer.tune.size)
        assertEquals(3, writer.caret)
        writer.placeCaret(9)
        assertEquals("never past the end", 3, writer.caret)
        writer.placeCaret(-1)
        assertEquals("never before the start", 0, writer.caret)
        writer.press(writer.key(65), 3_000)
        assertFalse("refused while a key is held", writer.placeCaret(3))
    }

    @Test
    fun `a breath takes the caret and the choice like a note, and a tap on the bar line after it is its tap`() {
        cde()
        writer.breath()
        assertEquals(Breath, writer.tune[3])
        writer.tapStep(2)
        assertEquals(3, writer.caret)
        assertTrue(writer.tapStep(3)) // the breath is the step before a bar line: a bar line's tap is this one
        assertEquals("the caret right after the breath", 4, writer.caret)
        assertNull(writer.selected)
        writer.tapStep(3)
        assertEquals("a second tap chooses the breath", 3, writer.selected)
        assertEquals(4, writer.caret)
    }

    @Test
    fun `placing the caret ends the rejoin window and drops a waiting join`() {
        cde()
        writer.press(null, 3_000)
        writer.release(3_100)
        writer.placeCaret(1)
        writer.press(null, 3_120) // inside the window, but the caret moved: a silence of its own
        writer.release(3_120 + quarter)
        assertEquals(listOf(note(60, QUARTER), rest(QUARTER), note(62, QUARTER), note(64, QUARTER), rest(SIXTEENTH)), writer.tune)
        writer.placeCaret(3) // after D
        assertTrue(writer.join())
        writer.placeCaret(1)
        assertFalse(writer.joinWaiting)
        writer.stickers()
        assertTrue(writer.stickersOpen)
        writer.placeCaret(2)
        assertFalse(writer.stickersOpen)
    }

    @Test
    fun `with the caret in the middle the sponge drops what waits first`() {
        cde()
        writer.tapStep(1)
        assertTrue(writer.join())
        assertEquals(ScoreWriter.Erase(ScoreWriter.Dropped(join = true), erased = false), writer.erase())
        writer.sign()
        assertEquals(ScoreWriter.Erase(ScoreWriter.Dropped(sign = true), erased = false), writer.erase())
        writer.stickers()
        assertEquals(ScoreWriter.Erase(ScoreWriter.Dropped(stickers = true), erased = false), writer.erase())
        assertEquals(3, writer.tune.size)
        assertEquals(2, writer.caret)
        assertTrue(writer.erase().erased)
        assertEquals(listOf(note(60, QUARTER), note(64, QUARTER)), writer.tune)
    }

    @Test
    fun `a press over a held key in the middle ends it and adds after it`() {
        cde()
        writer.tapStep(0)
        writer.press(writer.key(67), 3_000)
        val press = writer.press(writer.key(69), 3_000 + quarter) // the newest press wins
        assertTrue(press!!.ended!!.inserted)
        assertEquals(2, writer.held?.index)
        assertEquals(3, writer.caret)
        writer.release(3_000 + 2 * quarter)
        assertEquals(listOf(note(60, QUARTER), note(67, QUARTER), note(69, QUARTER), note(62, QUARTER), note(64, QUARTER)), writer.tune)
    }

    @Test
    fun `a tie or a longer silence written in the middle is told as inserted, at the end it is not`() {
        cde()
        writer.tapStep(0)
        writer.join()
        writer.press(writer.key(60), 3_000)
        assertTrue("a tie in the middle", writer.release(3_000 + quarter)!!.inserted)
        tap(null, at = 4_000, heldMs = quarter) // C rest D E, the caret after the rest
        writer.press(null, 5_000)
        assertTrue("a silence made longer in the middle", writer.release(5_000 + quarter)!!.inserted)
        writer.placeCaret(writer.tune.size)
        tap(null, at = 6_000, heldMs = quarter)
        writer.forget()
        writer.press(null, 7_000)
        assertFalse("the last silence made longer", writer.release(7_000 + quarter)!!.inserted)
    }

    @Test
    fun `a key with nothing chosen adds its note at the caret, and the caret follows it`() {
        cde()
        writer.tapStep(0)
        writer.press(writer.key(67), 3_000)
        assertEquals(2, writer.caret)
        writer.grow(EIGHTH)
        assertEquals("it stays after the note as it grows", 2, writer.caret)
        val ended = writer.release(3_000 + quarter)!!
        assertTrue(ended.inserted)
        assertEquals(listOf(note(60, QUARTER), note(67, QUARTER), note(62, QUARTER), note(64, QUARTER)), writer.tune)
        assertEquals(2, writer.caret)
    }

    @Test
    fun `a key at the end is not inserted`() {
        cde()
        writer.press(writer.key(67), 3_000)
        assertFalse(writer.release(3_000 + quarter)!!.inserted)
    }

    @Test
    fun `a bounce of a key added in the middle goes on with it`() {
        cde()
        writer.tapStep(0)
        writer.press(writer.key(67), 3_000)
        writer.release(3_100)
        writer.press(writer.key(67), 3_130) // the touch screen split one hold
        assertEquals(1, writer.held?.index)
        assertEquals(2, writer.caret)
        writer.release(3_000 + hold(HALF))
        assertEquals(listOf(note(60, QUARTER), note(67, HALF), note(62, QUARTER), note(64, QUARTER)), writer.tune)
    }

    @Test
    fun `a key on a chosen step replaces it and leaves the caret after it`() {
        cde()
        writer.tapStep(1)
        writer.tapStep(1)
        tap(67, at = 3_000, heldMs = quarter)
        assertEquals(listOf(note(60, QUARTER), note(67, QUARTER), note(64, QUARTER)), writer.tune)
        assertNull(writer.selected)
        assertEquals(2, writer.caret)
    }

    @Test
    fun `a note added inside a slur joins it on both sides`() {
        tap(60, at = 0, heldMs = quarter)
        writer.join()
        tap(62, at = 1_000, heldMs = quarter) // C ⌒ D
        writer.tapStep(0)
        tap(64, at = 2_000, heldMs = quarter)
        assertEquals(listOf(note(60, QUARTER), note(64, QUARTER, joined = true), note(62, QUARTER, joined = true)), writer.tune)
    }

    @Test
    fun `a note added inside a slur with a neighbour's pitch stays a note of its own`() {
        tap(60, at = 0, heldMs = quarter)
        writer.join()
        tap(62, at = 1_000, heldMs = quarter) // C ⌒ D
        writer.tapStep(0)
        tap(60, at = 2_000, heldMs = quarter)
        assertEquals(
            "the step before's pitch: not joined to it, the slur goes on after it",
            listOf(note(60, QUARTER), note(60, QUARTER), note(62, QUARTER, joined = true)),
            writer.tune,
        )
        val other = ScoreWriter(score(note(60, QUARTER), note(62, QUARTER, joined = true)))
        other.tapStep(0)
        other.press(other.key(62), 0)
        other.release(quarter)
        assertEquals(
            "the step after's pitch: joined to the step before, the step after on its own",
            listOf(note(60, QUARTER), note(62, QUARTER, joined = true), note(62, QUARTER)),
            other.tune,
        )
    }

    @Test
    fun `a rest or a breath added inside a slur ends it`() {
        tap(60, at = 0, heldMs = quarter)
        writer.join()
        tap(62, at = 1_000, heldMs = quarter) // C ⌒ D
        writer.tapStep(0)
        tap(null, at = 2_000, heldMs = quarter)
        assertEquals(listOf(note(60, QUARTER), rest(QUARTER), note(62, QUARTER)), writer.tune)
        val breathed = ScoreWriter(score(note(60, QUARTER), note(62, QUARTER, joined = true)))
        breathed.tapStep(0)
        breathed.breath()
        assertEquals(listOf(note(60, QUARTER), Breath, note(62, QUARTER)), breathed.tune)
    }

    @Test
    fun `with a join waiting the step before's note ties to it`() {
        cde()
        writer.tapStep(0)
        writer.join()
        tap(60, at = 3_000, heldMs = quarter)
        assertEquals(listOf(note(60, HALF), note(62, QUARTER), note(64, QUARTER)), writer.tune)
        assertEquals(1, writer.caret)
    }

    @Test
    fun `with a join waiting another note added in the middle is joined to the step before`() {
        cde()
        writer.tapStep(0)
        writer.join()
        tap(67, at = 3_000, heldMs = quarter)
        assertEquals(listOf(note(60, QUARTER), note(67, QUARTER, joined = true), note(62, QUARTER), note(64, QUARTER)), writer.tune)
    }

    @Test
    fun `the rest key beside a silence at the caret makes it longer`() {
        tap(60, at = 0, heldMs = quarter)
        tap(null, at = 1_000, heldMs = quarter)
        tap(62, at = 2_000, heldMs = quarter) // C 💤 D
        writer.tapStep(1)
        assertEquals(2, writer.caret)
        tap(null, at = 3_000, heldMs = quarter)
        assertEquals(listOf(note(60, QUARTER), rest(HALF), note(62, QUARTER)), writer.tune)
        assertEquals(2, writer.caret)
        writer.tapStep(0)
        tap(null, at = 4_000, heldMs = quarter) // just before the silence: one silence, the caret after it
        assertEquals(listOf(note(60, QUARTER), rest(DOTTED_HALF), note(62, QUARTER)), writer.tune)
        assertEquals(2, writer.caret)
    }

    @Test
    fun `the sponge erases the step before the caret, and nothing at the start`() {
        cde()
        writer.tapStep(1)
        val erase = writer.erase()
        assertTrue(erase.erased)
        assertFalse(erase.selected)
        assertEquals(listOf(note(60, QUARTER), note(64, QUARTER)), writer.tune)
        assertEquals(1, writer.caret)
        writer.placeCaret(0)
        assertFalse(writer.erase().erased)
        assertEquals(2, writer.tune.size)
    }

    @Test
    fun `the sponge on a chosen step erases it and leaves the caret where it was`() {
        cde()
        writer.tapStep(1)
        writer.tapStep(1)
        assertTrue(writer.erase().selected)
        assertEquals(listOf(note(60, QUARTER), note(64, QUARTER)), writer.tune)
        assertNull(writer.selected)
        assertEquals(1, writer.caret)
    }

    @Test
    fun `the sponge unjoins the note after the step it erases`() {
        tap(60, at = 0, heldMs = quarter)
        writer.join()
        tap(62, at = 1_000, heldMs = quarter)
        writer.join()
        tap(64, at = 2_000, heldMs = quarter) // C ⌒ D ⌒ E
        writer.tapStep(1)
        writer.erase()
        assertEquals(listOf(note(60, QUARTER), note(64, QUARTER)), writer.tune)
    }

    @Test
    fun `where the sponge makes two silences meet, the caret stands after the one they make`() {
        val w = ScoreWriter(score(s(4), n(62, 4), s(4), n(64, 4)))
        w.tapStep(1)
        w.erase()
        assertEquals(listOf(s(8), n(64, 4)), w.tune)
        assertEquals(1, w.caret)
    }

    @Test
    fun `the sponge again and again stops at the start`() {
        cde()
        writer.tapStep(1)
        assertTrue(writer.erase().erased)
        assertTrue(writer.erase().erased)
        assertFalse(writer.erase().erased)
        assertEquals(listOf(note(64, QUARTER)), writer.tune)
        assertEquals(0, writer.caret)
    }

    @Test
    fun `a line that becomes empty has its caret at the end`() {
        tap(60, at = 0, heldMs = quarter)
        writer.erase()
        assertEquals(0, writer.caret)
        tap(62, at = 1_000, heldMs = quarter)
        assertEquals(listOf(note(62, QUARTER)), writer.tune)
    }

    @Test
    fun `a breath goes in at the caret, never first and never beside a breath`() {
        cde()
        writer.tapStep(0)
        val breath = writer.breath()
        assertTrue(breath.added)
        assertTrue(breath.inserted)
        assertEquals(listOf(note(60, QUARTER), Breath, note(62, QUARTER), note(64, QUARTER)), writer.tune)
        assertEquals(2, writer.caret)
        assertFalse("a breath just before the caret", writer.breath().added)
        writer.placeCaret(1)
        assertFalse("a breath just after the caret", writer.breath().added)
        writer.placeCaret(0)
        assertFalse("never first", writer.breath().added)
        assertEquals(4, writer.tune.size)
        writer.placeCaret(writer.tune.size)
        val atEnd = writer.breath()
        assertTrue(atEnd.added)
        assertFalse(atEnd.inserted)
    }

    @Test
    fun `the join key joins the next note to the step before the caret`() {
        tap(60, at = 0, heldMs = quarter)
        tap(null, at = 1_000, heldMs = quarter)
        tap(62, at = 2_000, heldMs = quarter) // C 💤 D
        assertFalse(ScoreWriter.canJoin(writer.tune, null, caret = 2))
        assertTrue(ScoreWriter.canJoin(writer.tune, null, caret = 1))
        assertFalse(ScoreWriter.canJoin(writer.tune, null, caret = 0))
        assertEquals(0, ScoreWriter.joinFrom(writer.tune, null, caret = 1))
        assertEquals("a chosen step: the step before it", 0, ScoreWriter.joinFrom(writer.tune, 1, caret = 2))
        writer.tapStep(1)
        assertFalse(writer.join())
        writer.tapStep(0)
        assertTrue(writer.join())
    }

    @Test
    fun `at the cap a key adds nothing at the caret and the caret stays`() {
        repeat(ScoreWriter.MAX_ITEMS) { tap(60 + it % 2 * 2, at = it * 1_000L, heldMs = 50) }
        assertEquals(ScoreWriter.MAX_ITEMS, writer.tune.size)
        writer.placeCaret(100)
        writer.press(writer.key(64), 999_000)
        assertNull(writer.held?.index)
        assertEquals(100, writer.caret)
        val ended = writer.release(999_000 + quarter)!!
        assertFalse(ended.added)
        assertFalse(ended.inserted)
        assertEquals(ScoreWriter.MAX_ITEMS, writer.tune.size)
        assertEquals(100, writer.caret)
        assertFalse(ScoreWriter.canJoin(writer.tune, null, caret = 100))
        assertFalse(writer.breath().added)
    }

    @Test
    fun `adding at the start of a tune with a pickup keeps the pickup`() {
        writer.open(score(n(64, 4), n(65, 16), pickup = Duration.QUARTER))
        writer.placeCaret(0)
        tap(67, at = 0, heldMs = quarter)
        assertEquals(Duration.QUARTER, writer.score.pickup)
        assertEquals(note(67, QUARTER), writer.tune[0])
        assertEquals("the bars written again from the start", listOf(4, 16, 4), writer.score.measures.map { it.duration.sixteenths })
    }

    @Test
    fun `adding inside a short first bar keeps the pickup`() {
        writer.open(score(n(64, 2), n(62, 2), n(65, 16), pickup = Duration.QUARTER))
        writer.tapStep(0)
        tap(67, at = 0, heldMs = hold(EIGHTH))
        assertEquals(Duration.QUARTER, writer.score.pickup)
        assertEquals(listOf(n(64, 2), n(67, 2), n(62, 2), n(65, 16)), writer.tune)
        assertEquals(listOf(4, 16, 2), writer.score.measures.map { it.duration.sixteenths })
    }

    @Test
    fun `a letting go keeps the caret after the step`() {
        cde()
        writer.tapStep(1)
        writer.tapStep(1)
        assertTrue(writer.unselect())
        assertEquals(2, writer.caret)
    }

    @Test
    fun `the caret goes to the end for writing opened`() {
        cde()
        writer.tapStep(0)
        writer.caretToEnd()
        assertEquals(3, writer.caret)
        writer.tapStep(1)
        writer.tapStep(1)
        writer.caretToEnd()
        assertEquals(3, writer.caret)
        assertNull(writer.selected)
    }

    @Test
    fun `the caret never leaves the tune`() {
        val random = Random(12)
        var now = 0L
        repeat(3_000) { step ->
            when (random.nextInt(9)) {
                0, 1 -> {
                    val key = if (random.nextInt(5) == 0) null else writer.key(60 + random.nextInt(24))
                    if (writer.press(key, now) != null) {
                        writer.held?.index?.let { assertEquals("step $step: the caret after the held key", it + 1, writer.caret) }
                        if (random.nextInt(4) == 0) writer.press(writer.key(60 + random.nextInt(12)), now + 1 + random.nextInt(2_000))
                        writer.held?.index?.let { assertEquals("step $step: the caret after the newest key", it + 1, writer.caret) }
                        writer.release(now + 2_001 + random.nextInt(2_000))
                    }
                }
                2 -> writer.tapStep(random.nextInt(-1, writer.tune.size + 1))
                3 -> writer.placeCaret(random.nextInt(-2, writer.tune.size + 3))
                4 -> writer.erase()
                5 -> writer.breath()
                6 -> writer.join()
                7 -> writer.sign()
                else -> if (random.nextInt(20) == 0) writer.open(Score()) else writer.unselect()
            }
            now += 5_000
            assertTrue("step $step: caret ${writer.caret} of ${writer.tune.size}", writer.caret in 0..writer.tune.size)
            val chosen = writer.selected
            assertTrue("step $step: chosen $chosen, caret ${writer.caret}", chosen == null || writer.caret == chosen + 1)
        }
    }

    /**
     * A 3/4 tune at 90 in two sharps after a quarter's pickup, with a staccato and a p, and a piano: everything the first
     * screen's 🗑️ clears (spec `2026-12-17-flute-first-screen-focus-design.md`, "Clearing").
     */
    private val full: Score = score(
        n(72, 4),
        n(74, 4).copy(marks = Marks(setOf(Articulation.STACCATO))),
        n(76, 4).copy(marks = Marks(loudness = Loudness.P)),
        time = TimeSignature.THREE_FOUR,
        tempo = 90,
        key = KeySignature(2),
        pickup = Duration.QUARTER,
    ).copy(piano = PianoPart.of(listOf(PianoNote(Pitch.of(48), PianoTime.ZERO, PianoTime(PianoTime.PER_QUARTER), Hand.LOWER))))

    @Test
    fun `clearAll leaves an empty score in the same time and tempo`() {
        val w = ScoreWriter(full)
        assertTrue(w.clearAll())
        assertEquals(Score(time = TimeSignature.THREE_FOUR, tempo = 90), w.score)
    }

    @Test
    fun `clearAll puts the caret at the start and drops what is chosen and what waits`() {
        val w = ScoreWriter(full).apply { tapStep(1); tapStep(1); sign() }
        assertEquals("chosen first", 1, w.selected)
        assertTrue("a sign waits first", w.signWaiting)
        val opened = w.opened
        w.clearAll()
        assertEquals(0, w.caret)
        assertNull(w.selected)
        assertFalse(w.signWaiting)
        assertFalse(w.joinWaiting)
        assertEquals("as if another book opened, so the piano's writer resyncs", opened + 1, w.opened)
    }

    @Test
    fun `clearAll drops a waiting join`() {
        val w = ScoreWriter(full).apply { join() }
        assertTrue("a join waits first", w.joinWaiting)
        w.clearAll()
        assertFalse(w.joinWaiting)
    }

    @Test
    fun `clearAll is refused while a key is held`() {
        val w = ScoreWriter(full).apply { press(null, 0L) }
        val pressed = w.score // a press writes its sixteenth at once
        assertFalse(w.clearAll())
        assertEquals(pressed, w.score)
        assertTrue("still held", w.held != null)
    }

    @Test
    fun `removePiano empties the piano and keeps the flute's line, key, caret and choice`() {
        val w = ScoreWriter(full).apply { tapStep(1); tapStep(1) }
        val before = w.score
        val caret = w.caret
        assertTrue(w.removePiano())
        assertEquals(before.copy(piano = PianoPart.EMPTY), w.score)
        assertEquals(1, w.selected)
        assertEquals(caret, w.caret)
    }

    @Test
    fun `removePiano with no piano writes nothing`() {
        assertFalse(ScoreWriter(full.copy(piano = PianoPart.EMPTY)).removePiano())
    }
}
