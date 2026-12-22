// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.notes

import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.listen.TestFrames
import hr.bertlab.fluteassistant.domain.notes.HoldFrames.game
import hr.bertlab.fluteassistant.domain.notes.HoldFrames.quiet
import hr.bertlab.fluteassistant.domain.notes.HoldFrames.tone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class HoldGameTest {

    // ---- One balloon, one unbroken stretch (Task 2) ----

    @Test
    fun `a balloon waits with its note, its length and Play`() {
        val state = game(67).state
        assertEquals(67, state.midi)
        assertEquals(2, state.beats)
        assertEquals(2000.0, state.fullMs, 0.0)
        assertEquals(HoldPhase.WAITING, state.phase)
        assertEquals(HoldLine.PLAY, state.line)
    }

    @Test
    fun `it grows while its note sounds`() {
        val state = game(67).hear(tone(67, 1200.0))
        assertEquals(HoldPhase.GROWING, state.phase)
        assertEquals(HoldLine.STEADY, state.line)
        assertTrue("held ${state.heldMs}", state.heldMs in 900.0..1200.0)
    }

    @Test
    fun `held to its length it is let go`() {
        val state = game(67).hear(tone(67, 2400.0))
        assertEquals(HoldPhase.FLOWN, state.phase)
        assertEquals(HoldLine.DONE, state.line)
        assertEquals(2000.0, state.heldMs, 0.0)
    }

    @Test
    fun `stopped short it drops and says so`() {
        val state = game(67).hear(tone(67, 1500.0) + quiet(400.0))
        assertEquals(HoldPhase.DROPPED, state.phase)
        assertEquals(HoldLine.TOO_SHORT, state.line)
        assertEquals(1, state.reached)
    }

    @Test
    fun `a breathy blink does not end it`() {
        val blink = List(2) { PitchFrame(TestFrames.hz(67, 0.0), 0.5, 0.75f) }
        val state = game(67).hear(tone(67, 1000.0) + blink + tone(67, 1300.0))
        assertEquals(HoldPhase.FLOWN, state.phase)
    }

    @Test
    fun `tongued again without a gap goes on`() {
        val tongue = listOf(PitchFrame(TestFrames.hz(67, 0.0), 1.0, 0.75f, minLevel = 0.2f))
        val state = game(67).hear(tone(67, 1000.0) + tongue + tone(67, 1300.0))
        assertEquals(HoldPhase.FLOWN, state.phase)
    }

    @Test
    fun `the octave above does not grow it and asks for gentler air`() {
        val state = game(67).hear(tone(79, 1500.0))
        assertEquals(HoldPhase.WAITING, state.phase)
        assertEquals(79, state.heard)
        assertEquals(HoldLine.GENTLER_AIR, state.line)
        assertEquals(0.0, state.heldMs, 0.0)
    }

    @Test
    fun `the octave below asks for faster air`() {
        val state = game(72).hear(tone(60, 1500.0))
        assertEquals(60, state.heard)
        assertEquals(HoldLine.FASTER_AIR, state.line)
    }

    @Test
    fun `another note asks for the fingers`() {
        val state = game(67).hear(tone(69, 1500.0))
        assertEquals(69, state.heard)
        assertEquals(HoldLine.CHECK_FINGERS, state.line)
    }

    @Test
    fun `a wrong note before anything grew is no drop`() {
        val state = game(67).hear(tone(69, 1500.0) + quiet(400.0))
        assertEquals(HoldPhase.WAITING, state.phase)
        assertFalse(state.retry)
        assertNull(state.heard)
    }

    @Test
    fun `a jump to the octave takes the air of one that was growing`() {
        val state = game(67).hear(tone(67, 1200.0) + tone(79, 600.0))
        assertEquals(HoldPhase.DROPPED, state.phase)
        assertEquals(HoldLine.GENTLER_AIR, state.line)
        assertEquals(79, state.heard)
    }

    @Test
    fun `the semitone above within 75 cents is the note blown high`() {
        val state = game(67).hear(tone(68, 2400.0, cents = -40.0))
        assertEquals(HoldPhase.FLOWN, state.phase)
    }

    @Test
    fun `the semitone above in tune is another note`() {
        val states = game(67).each(tone(68, 2400.0))
        assertTrue(states.none { it.phase == HoldPhase.GROWING })
        assertEquals(HoldLine.CHECK_FINGERS, states.last().line)
    }

    @Test
    fun `the clock is the frames' own`() {
        val hop = 46.4
        val game = game(67)
        val frames = tone(67, 1500.0, hopMs = hop)
        // The note is sure on its third frame (the tracker's lock); every frame after it adds its own hop.
        assertEquals((frames.size - 3) * hop, game.hear(frames).heldMs, 1e-6)
        val flown = game.hear(tone(67, 1000.0, hopMs = hop))
        assertEquals(HoldPhase.FLOWN, flown.phase)
        assertEquals(2000.0, flown.heldMs, 0.0)
    }

    @Test
    fun `a sagging note that drifts to the semitone above goes on`() {
        // Drifting past the halfway point without a new note is the same note (the tracker's drift): it keeps growing.
        val state = game(67).hear(tone(67, 800.0) + tone(67, 1600.0, cents = 55.0))
        assertEquals(HoldPhase.FLOWN, state.phase)
    }

    @Test
    fun `a step to the semitone above in tune takes its air`() {
        val state = game(67).hear(tone(67, 1200.0) + tone(68, 600.0))
        assertEquals(HoldPhase.DROPPED, state.phase)
        assertEquals(HoldLine.CHECK_FINGERS, state.line)
        assertEquals(68, state.heard)
    }

    // ---- The length, the round, and what is kept (Task 3) ----

    /** The balloon's note held past its length: it is let go (the note sounds on a little, as a child's does). */
    private fun HoldGame.fly(): HoldState = hear(tone(state.midi, state.fullMs + 400.0)).also {
        assertEquals("flown", HoldPhase.FLOWN, it.phase)
    }

    /** [fly], then quiet until the next balloon is up. */
    private fun HoldGame.flyAndWait(): HoldState {
        fly()
        return hear(quiet(rules.letGoMs + 300.0))
    }

    /** The balloon's note held a second and a half, then quiet: it drops (at any length asked). */
    private fun HoldGame.drop(): HoldState = hear(tone(state.midi, 1500.0) + quiet(400.0)).also {
        assertEquals("dropped", HoldPhase.DROPPED, it.phase)
    }

    @Test
    fun `every balloon asks a full bar, four beats at sixty`() {
        // The user after the child's first test (2026-11-28): "full bar should be same as 60". The climb from two went.
        val game = HoldGame(setOf(67), emptySet(), Random(1))
        assertEquals(4, game.state.beats)
        assertEquals(4000.0, game.state.fullMs, 0.0)
        assertEquals("one beat a second", 1000.0, game.rules.beatMs, 0.0)
    }

    @Test
    fun `a clean balloon leaves the next one as long`() {
        val game = game(67, beats = 4)
        game.fly()
        val next = game.hear(quiet(1400.0))
        assertEquals(HoldPhase.WAITING, next.phase)
        assertEquals(4, next.beats)
        assertEquals(4000.0, next.fullMs, 0.0)
    }

    @Test
    fun `a drop asks the same note again, as long`() {
        val state = game(67, beats = 4).drop()
        assertEquals(67, state.midi)
        assertEquals(4, state.beats)
        assertEquals(4000.0, state.fullMs, 0.0)
        assertTrue(state.retry)
    }

    // ---- The microphone closed under a balloon (the review of 2026-12-22) ----

    /**
     * The picker opened, or the app put away, closes the microphone under a growing balloon: nothing she played ended it,
     * so it waits again, empty and no retry. It stayed growing, and dropped as "too short" on the first frame the
     * microphone heard when it opened again: a retry, pale, and no first try in the round's score.
     */
    @Test
    fun `a growing balloon the microphone closed under waits again, empty and no retry`() {
        val game = game(67)
        game.hear(tone(67, 1200.0))
        val stopped = game.stopped()
        assertEquals(HoldPhase.WAITING, stopped.phase)
        assertEquals(0.0, stopped.heldMs, 0.0)
        assertEquals(HoldLine.PLAY, stopped.line)
        assertFalse(stopped.retry)
        val back = game.hear(quiet(600.0)) // the microphone open again, on silence
        assertEquals(HoldPhase.WAITING, back.phase)
        assertEquals(HoldLine.PLAY, back.line)
        assertFalse("the silence it came back to was a drop", back.retry)
        assertTrue("and it flies at the first try", game.fly().flights.single().firstTry)
    }

    /** The tracker forgets the note with the balloon: the note held on as the microphone opens again is a note begun, and grows it from empty. */
    @Test
    fun `the note held on as the microphone opens again grows the balloon from empty`() {
        val game = game(67)
        game.hear(tone(67, 1200.0))
        game.stopped()
        val state = game.hear(tone(67, 600.0))
        assertEquals(HoldPhase.GROWING, state.phase)
        assertTrue("held ${state.heldMs}", state.heldMs < 600.0)
    }

    /** Only a growing balloon is anything to the microphone's closing: one that waits, shrinks or has popped is as it was. */
    @Test
    fun `a balloon that waits, shrinks or has popped is as it was when the microphone closes`() {
        val waiting = game(67)
        assertEquals(waiting.state, waiting.stopped())
        val dropped = game(67)
        val shrinking = dropped.drop()
        assertEquals(shrinking, dropped.stopped())
        assertTrue("its rings stay lit", dropped.stopped().heldMs > 1000.0)
        val flown = game(67)
        val popped = flown.fly()
        assertEquals(popped, flown.stopped())
    }

    @Test
    fun `a second try that flies is pale`() {
        val game = game(67, beats = 2)
        game.drop()
        game.hear(quiet(600.0))
        val state = game.fly()
        assertFalse(state.flights.last().firstTry)
    }

    @Test
    fun `the rings she filled stay lit until it grows again`() {
        val game = game(67, beats = 3)
        val dropped = game.drop().heldMs
        assertTrue("held $dropped", dropped > 1000.0)
        val waiting = game.hear(quiet(1000.0))
        assertEquals(HoldPhase.WAITING, waiting.phase)
        assertEquals(dropped, waiting.heldMs, 0.0)
        val again = game.hear(tone(67, 300.0))
        assertEquals(HoldPhase.GROWING, again.phase)
        assertTrue("held ${again.heldMs}", again.heldMs < 300.0)
    }

    @Test
    fun `a note begun while it still shrinks counts`() {
        val game = game(67)
        game.drop()
        val states = game.each(quiet(300.0) + tone(67, 2400.0))
        val grew = states.indexOfFirst { it.phase == HoldPhase.GROWING }
        assertEquals("it grows straight from the drop", HoldPhase.DROPPED, states[grew - 1].phase)
        assertEquals(HoldPhase.FLOWN, states.last().phase)
    }

    @Test
    fun `the breath line stands two seconds, then Play`() {
        val game = game(67)
        game.fly()
        val breathing = game.hear(quiet(1100.0 + 1000.0))
        assertEquals(HoldPhase.WAITING, breathing.phase)
        assertEquals(HoldLine.BREATHE, breathing.line)
        assertEquals(HoldLine.PLAY, game.hear(quiet(1100.0)).line)
    }

    @Test
    fun `a note in the breath counts`() {
        val game = game(67)
        game.fly()
        assertEquals(HoldLine.BREATHE, game.hear(quiet(1200.0)).line)
        game.fly()
    }

    @Test
    fun `the next note is another one`() {
        val game = game(notes = setOf(60, 62, 64), rules = HoldRules(roundLength = 40))
        repeat(40) { game.flyAndWait() }
        val asked = game.state.flights.map { it.midi }
        assertEquals(40, asked.size)
        assertTrue("two alike in a row: $asked", asked.zipWithNext().none { (a, b) -> a == b })
        assertEquals(setOf(60, 62, 64), asked.toSet())
    }

    @Test
    fun `one chosen note comes again`() {
        val game = game(67)
        repeat(5) { game.flyAndWait() }
        assertEquals(List(5) { 67 }, game.state.flights.map { it.midi })
    }

    @Test
    fun `five balloons end the round`() {
        val game = game(67)
        repeat(4) { game.flyAndWait() }
        assertFalse(game.state.roundOver)
        game.fly()
        assertFalse("not before it has floated away", game.state.roundOver)
        val over = game.hear(quiet(1400.0))
        assertTrue(over.roundOver)
        assertEquals(5, over.flights.size)
        assertEquals(over, game.hear(tone(67, 3000.0) + quiet(400.0)))
    }

    @Test
    fun `every balloon filled gives its note its balloon, at a second try too`() {
        val game = game(67, beats = 4)
        val first = game.fly()
        assertEquals(Flight(67, 4, firstTry = true), first.flights.last())
        assertTrue(67 in first.flown)
        assertTrue(67 in first.flewThisRound)
        val again = game(60, beats = 4)
        again.drop()
        again.hear(quiet(600.0))
        assertTrue(60 in again.fly().flown)
    }

    @Test
    fun `a balloon kept before is kept`() {
        val state = game(notes = setOf(60, 62), flown = setOf(60)).state
        assertTrue(60 in state.flown)
        assertFalse(60 in state.flewThisRound)
    }

    @Test
    fun `the note still sounding does not grow the next balloon`() {
        val state = game(67).hear(tone(67, 6000.0))
        assertEquals(1, state.flights.size)
        assertEquals(HoldPhase.WAITING, state.phase)
        assertEquals(0.0, state.heldMs, 0.0)
    }

    @Test
    fun `a note begun in the let-go grows the balloon from when it appears`() {
        val game = game(67)
        game.fly()
        game.hear(quiet(300.0))
        val states = game.each(tone(67, 4000.0))
        val appeared = states.indexOfFirst { it.phase != HoldPhase.FLOWN }
        assertEquals("it grows from the frame it appears", HoldPhase.GROWING, states[appeared].phase)
        assertEquals(0.0, states[appeared].heldMs, 0.0)
        val flew = (appeared until states.size).first { states[it].phase == HoldPhase.FLOWN }
        assertEquals(kotlin.math.ceil(states[appeared].fullMs / PitchFrame.DEFAULT_HOP_MS).toInt(), flew - appeared)
    }

    @Test
    fun `the score is the first tries`() {
        val game = game(67)
        repeat(3) { game.flyAndWait() }
        repeat(2) {
            game.drop()
            game.hear(quiet(600.0))
            game.flyAndWait()
        }
        assertEquals(5, game.state.flights.size)
        assertEquals(3, game.state.score)
        assertTrue(game.state.roundOver)
    }

    // ---- Pushed, out of air, and sound with no note (Task 4) ----

    /** A note held 600 ms as it began, then 600 ms more of it [louder] and [sharper]: the states of the second part. */
    private fun pushing(louder: Float, sharper: Double, game: HoldGame = game(67, beats = 4)): List<HoldState> {
        game.hear(tone(67, 600.0))
        return game.each(tone(67, 600.0, level = 0.75f + louder, cents = sharper))
    }

    @Test
    fun `louder and sharper than it began is pushed, and it keeps growing`() {
        val game = game(67, beats = 4)
        val before = game.hear(tone(67, 600.0)).heldMs
        val state = game.hear(tone(67, 600.0, level = 0.85f, cents = 8.0))
        assertTrue(state.pushed)
        assertEquals(HoldLine.GENTLER_AIR, state.line)
        assertEquals(HoldPhase.GROWING, state.phase)
        assertTrue("held ${state.heldMs} after $before", state.heldMs > before + 500.0)
    }

    @Test
    fun `louder alone is not pushed`() {
        assertTrue(pushing(louder = 0.10f, sharper = 0.0).none { it.pushed })
    }

    @Test
    fun `sharper alone is not pushed`() {
        assertTrue(pushing(louder = 0f, sharper = 12.0).none { it.pushed })
    }

    @Test
    fun `two frames are not enough`() {
        val game = game(67, beats = 4)
        val states = game.each(tone(67, 600.0) + tone(67, 2 * PitchFrame.DEFAULT_HOP_MS, level = 0.85f, cents = 8.0) + tone(67, 600.0))
        assertTrue(states.none { it.pushed })
    }

    @Test
    fun `it ends when she eases`() {
        val game = game(67, beats = 4)
        assertTrue(pushing(louder = 0.10f, sharper = 8.0, game).last().pushed)
        val eased = game.hear(tone(67, 300.0))
        assertFalse(eased.pushed)
        assertEquals(HoldLine.STEADY, eased.line)
    }

    @Test
    fun `a pushed balloon still flies and costs nothing`() {
        val game = game(67, beats = 2)
        game.hear(tone(67, 600.0))
        val state = game.hear(tone(67, 2000.0, level = 0.85f, cents = 8.0))
        assertEquals(HoldPhase.FLOWN, state.phase)
        assertTrue(state.flights.last().firstTry)
        assertTrue("pushed ${state.pushedMs}", state.pushedMs > 0.0)
    }

    @Test
    fun `nothing is pushed in the attack`() {
        val states = game(67, beats = 4).each(tone(67, 300.0, level = 0.90f) + tone(67, 1500.0))
        assertTrue(states.none { it.pushed })
    }

    @Test
    fun `a note that faded away says out of air`() {
        // A third of a second sinking as the air runs out, then quiet.
        val sinking = listOf(0.70f, 0.66f, 0.62f, 0.58f, 0.54f, 0.50f, 0.47f, 0.45f).map { PitchFrame(TestFrames.hz(67, 0.0), 1.0, it) }
        val state = game(67).hear(tone(67, 1200.0) + sinking + quiet(400.0))
        assertEquals(HoldPhase.DROPPED, state.phase)
        assertEquals(HoldLine.OUT_OF_AIR, state.line)
    }

    @Test
    fun `a note cut off says too short`() {
        assertEquals(HoldLine.TOO_SHORT, game(67).hear(tone(67, 1300.0) + quiet(400.0)).line)
    }

    @Test
    fun `a note cut off in a ringing room says too short`() {
        // The window's last half of the note and the room's echo: two frames lower, then quiet (HoldPathTest found it).
        val tail = listOf(0.62f, 0.50f).map { PitchFrame(TestFrames.hz(67, 0.0), 1.0, it) }
        assertEquals(HoldLine.TOO_SHORT, game(67).hear(tone(67, 1300.0) + tail + quiet(400.0)).line)
    }

    /** About a second of sound with a pitch the phone is not sure of, at [level]. */
    private fun unclear(level: Float) = List(30) { PitchFrame(TestFrames.hz(67, 0.0), 0.4, level) }

    @Test
    fun `quiet sound with no note says come closer`() {
        val state = game(67).hear(unclear(0.35f))
        assertEquals(HoldPhase.WAITING, state.phase)
        assertEquals(HoldLine.COME_CLOSER, state.line)
    }

    @Test
    fun `loud sound with no note says play a clear note`() {
        assertEquals(HoldLine.CLEAR_NOTE, game(67).hear(unclear(0.70f)).line)
    }

    @Test
    fun `a rule can be moved`() {
        val rules = HoldRules().with("pushCents", 20.0)
        assertEquals(20.0, rules.pushCents, 0.0)
        val game = game(67, beats = 4, rules = rules)
        assertTrue(pushing(louder = 0.10f, sharper = 8.0, game).none { it.pushed })
    }

    @Test
    fun `every rule has a name in the log`() {
        assertEquals(HoldRules.NAMES.toList(), HoldRules().fields().map { it.first })
        assertEquals("0.075", HoldRules().fields().toMap()["pushLevel"])
    }

    // ---- Fixes of the final review (2026-11-28) ----

    @Test
    fun `a note held on past the let-go is no wrong note for the next balloon`() {
        val game = game(notes = setOf(60, 62))
        val first = game.state.midi
        game.fly()
        val states = game.each(tone(first, 2500.0))
        val next = states.last()
        assertTrue("the next balloon is up", next.midi != first && next.phase == HoldPhase.WAITING)
        assertTrue("no bubble for the note held on: ${states.map { it.heard }.toSet()}", states.none { it.heard != null })
        assertTrue("no hint for it: ${states.map { it.line }.toSet()}", states.none { it.line == HoldLine.CHECK_FINGERS })
        val after = game.hear(quiet(400.0))
        assertEquals("no hint once she stops either (the breath's two seconds are over by then)", HoldLine.PLAY, after.line)
        assertNull(after.heard)
    }

    @Test
    fun `a note held on past the let-go that changes is heard again`() {
        val game = game(notes = setOf(60, 62))
        val first = game.state.midi
        game.fly()
        game.hear(tone(first, 1500.0))
        val other = setOf(60, 62, 64).first { it != first && it != game.state.midi }
        val state = game.hear(tone(other, 600.0))
        assertEquals(other, state.heard)
        assertEquals(HoldLine.CHECK_FINGERS, state.line)
    }

    @Test
    fun `a sagging note that drifts to the semitone below goes on`() {
        // Sinking past the halfway point as the air runs out is no new note (the tracker's drift): tuning is not judged.
        val state = game(67).hear(tone(67, 800.0) + tone(67, 1600.0, cents = -55.0))
        assertEquals(HoldPhase.FLOWN, state.phase)
    }

    @Test
    fun `a breath dip in the note held on is still no wrong note`() {
        // The tracker hears a dip or a re-tongue in a held note as that note begun again: it is still the one held on.
        val game = game(notes = setOf(60, 62))
        val first = game.state.midi
        game.fly()
        val dip = listOf(PitchFrame(TestFrames.hz(first, 0.0), 1.0, 0.75f, minLevel = 0.2f))
        val states = game.each(tone(first, 1500.0) + dip + tone(first, 800.0))
        assertTrue("no bubble: ${states.map { it.heard }.toSet()}", states.none { it.heard != null })
        assertTrue("no hint: ${states.map { it.line }.toSet()}", states.none { it.line == HoldLine.CHECK_FINGERS })
    }
}
