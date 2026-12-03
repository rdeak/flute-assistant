// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.notes

import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.listen.TestFrames
import hr.bertlab.fluteassistant.domain.notes.HoldFrames.quiet
import hr.bertlab.fluteassistant.domain.notes.HoldFrames.tone
import hr.bertlab.fluteassistant.domain.notes.ScaleFrames.G_MAJOR
import hr.bertlab.fluteassistant.domain.notes.ScaleFrames.game
import hr.bertlab.fluteassistant.domain.notes.ScaleFrames.hops
import hr.bertlab.fluteassistant.domain.notes.ScaleFrames.slurred
import hr.bertlab.fluteassistant.domain.notes.ScaleFrames.tongued
import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.scales.Scale
import hr.bertlab.fluteassistant.domain.scales.ScaleNotes
import hr.bertlab.fluteassistant.domain.scales.Shape
import hr.bertlab.fluteassistant.domain.scales.Span
import hr.bertlab.fluteassistant.domain.score.Letter
import hr.bertlab.fluteassistant.domain.score.Pitch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The scales game's rules on hand-made frames: G major from G4 over one octave (G A B C D E F♯ G F♯ E D C B A G, fifteen
 * notes) unless named otherwise. A stray's window is counted from its onset frame, which the tracker reports on the
 * note's third frame.
 */
class ScaleGameTest {

    private val notes = ScaleNotes.of(G_MAJOR)
    private val g4 = notes[0]
    private val a4 = notes[1]
    private val b4 = notes[2]
    private val fSharp5 = notes[6]

    /** E5: no neighbour of A4, the note wanted after the tonic, so a wrong note there. */
    private val wrong = 76

    /** One frame of [midi] whose quietest stretch falls to [minLevel]: a tongue with no silence, or a breath's dip. */
    private fun stop(midi: Int, level: Float = 0.75f, minLevel: Float = 0.2f) =
        listOf(PitchFrame(TestFrames.hz(midi, 0.0), 1.0, level, minLevel = minLevel))

    /** A round with its tonic played, tongued: A4 is wanted. */
    private fun afterTonic(rules: ScaleRules = ScaleRules()) = game(rules = rules).also { it.hear(tongued(listOf(g4))) }

    // ---- The scale played right ----

    @Test
    fun `the scale played through, each note tongued once, is all first tries`() {
        val state = game().hear(tongued(notes))
        assertEquals(15, notes.size)
        assertEquals(notes, state.played.map { it.pitch })
        assertEquals(notes.map { it.midi }, state.played.map { it.heard })
        assertTrue(state.played.all { it.mark == ScaleMark.FIRST })
        assertTrue(state.roundOver)
        assertEquals(ScaleLine.DONE, state.line)
        assertEquals(15, state.score)
        assertFalse(state.anyShown)
    }

    @Test
    fun `slurred with no gap, all first tries too`() {
        val state = game().hear(slurred(notes))
        assertEquals(notes, state.played.map { it.pitch })
        assertTrue(state.played.all { it.mark == ScaleMark.FIRST })
        assertTrue(state.roundOver)
        assertEquals(15, state.score)
    }

    @Test
    fun `the line says start before the first note and next after a right note`() {
        val game = game()
        assertEquals(ScaleLine.START, game.state.line)
        assertEquals(0, game.state.index)
        assertEquals(g4, game.state.wanted)
        assertTrue("the tonic is given", game.state.headGiven)
        val state = game.hear(tone(67, 300.0))
        assertEquals(ScaleLine.NEXT, state.line)
        assertEquals(1, state.index)
        assertEquals(a4, state.wanted)
        assertFalse(state.headGiven)
        assertEquals(PlayedNote(g4, 67, ScaleMark.FIRST), state.played.single())
    }

    // ---- What a right note is ----

    @Test
    fun `a note an octave too high is a miss`() {
        // After the tonic: before it, nothing is a miss (the ruling of 2026-12-03, pinned below).
        val state = afterTonic().hear(tone(81, 400.0))
        assertEquals(1, state.misses)
        assertEquals(ScaleLine.TRY_AGAIN, state.line)
        assertEquals(1, state.index)
    }

    @Test
    fun `the semitone above locked within 75 cents is the note blown high`() {
        val high = game().hear(tone(68, 300.0, cents = -40.0)) // 60 cents over G4
        assertEquals(PlayedNote(g4, 68, ScaleMark.FIRST), high.played.single())
        val tooHigh = afterTonic().hear(tone(70, 400.0, cents = -20.0)) // 80 cents over A4
        assertEquals(1, tooHigh.index)
        assertEquals(1, tooHigh.misses)
    }

    @Test
    fun `a wrong note that holds the window is a miss, one that moves to the wanted note within it is none`() {
        val held = afterTonic().hear(tone(wrong, 400.0))
        assertEquals(1, held.misses)
        assertEquals(1, held.missCount)
        val right = afterTonic().hear(tone(wrong, 400.0) + tone(69, 300.0))
        assertEquals(PlayedNote(a4, 69, ScaleMark.SECOND), right.played[1])
        val moved = afterTonic().hear(tone(wrong, hops(3)) + tone(69, 300.0))
        assertEquals(0, moved.missCount)
        assertEquals(PlayedNote(a4, 69, ScaleMark.FIRST), moved.played[1])
    }

    @Test
    fun `the detector's lower octave at an onset is no miss`() {
        // On the top note: its octave below, G4, is the round's own lowest, so the window judges it (a lower octave
        // further under the round is no note at all, the low-onset rule).
        val g5 = notes[7]
        val state = game().hear(tongued(notes.take(7)) + tone(g5.midi - 12, hops(3)) + tone(g5.midi, 300.0))
        assertEquals(0, state.missCount)
        assertEquals(PlayedNote(g5, 79, ScaleMark.FIRST), state.played[7])
    }

    @Test
    fun `a stray that is the scale's next note does not skip the wanted one`() {
        val scale = Scale(Pitch(Letter.C, 0, 5), Mode.MAJOR, Span.OCTAVE, Shape.SCALE)
        val cMajor = ScaleNotes.of(scale)
        val (e5, f5) = cMajor[2] to cMajor[3]
        val state = game(scale).hear(tongued(cMajor.take(2)) + tone(f5.midi, hops(3)) + tone(e5.midi, 300.0))
        assertEquals(PlayedNote(e5, 76, ScaleMark.FIRST), state.played[2])
        assertEquals(3, state.index)
        assertEquals(f5, state.wanted)
        assertTrue(state.played.none { it.heard == null })
        assertEquals(0, state.missCount)
    }

    // ---- The window runs out only on a frame that shows the stray holding (fix round 1) ----
    // A slurred change gives two unsteady frames before the wanted note locks on its third, 128 ms after the stray's last
    // frame at the earliest: the window must not run out while the tracker is between notes, or hears nothing.

    @Test
    fun `a stray of four or five hops that moves to the wanted note is no miss`() {
        for (n in 4..5) {
            val state = afterTonic().hear(tone(wrong, hops(n)) + tone(69, 300.0))
            assertEquals("stray of $n hops", PlayedNote(a4, 69, ScaleMark.FIRST), state.played[1])
            assertEquals("stray of $n hops", 0, state.missCount)
        }
    }

    @Test
    fun `a stray of the next note for four or five hops does not skip the wanted one`() {
        val scale = Scale(Pitch(Letter.C, 0, 5), Mode.MAJOR, Span.OCTAVE, Shape.SCALE)
        val cMajor = ScaleNotes.of(scale)
        val (e5, f5) = cMajor[2] to cMajor[3]
        for (n in 4..5) {
            val state = game(scale).hear(tongued(cMajor.take(2)) + tone(f5.midi, hops(n)) + tone(e5.midi, 300.0) + tone(f5.midi, 300.0))
            assertEquals("stray of $n hops", PlayedNote(e5, 76, ScaleMark.FIRST), state.played[2])
            assertEquals("stray of $n hops", PlayedNote(f5, 77, ScaleMark.FIRST), state.played[3])
            assertTrue(state.played.none { it.heard == null })
            assertEquals("stray of $n hops", 0, state.missCount)
        }
    }

    @Test
    fun `the detector's lower octave for four or five hops is no miss`() {
        val g5 = notes[7] // the top note, its octave below the round's own lowest
        for (n in 4..5) {
            val state = game().hear(tongued(notes.take(7)) + tone(g5.midi - 12, hops(n)) + tone(g5.midi, 300.0))
            assertEquals("stray of $n hops", PlayedNote(g5, 79, ScaleMark.FIRST), state.played[7])
            assertEquals("stray of $n hops", 0, state.missCount)
        }
    }

    @Test
    fun `a wrong note that really holds is a miss on its own steady frame`() {
        val game = afterTonic()
        game.hear(tone(wrong, hops(5))) // its onset on the third frame, two more: 85 ms of the window
        assertEquals(0, game.state.missCount)
        game.hear(tone(wrong, hops(1))) // 128 ms past its onset, a steady frame of its own
        assertEquals(1, game.state.missCount)
        assertEquals(ScaleLine.TRY_AGAIN, game.state.line)
    }

    @Test
    fun `a stray then silence is dropped`() {
        for (n in 3..5) {
            // A voice after the silence begins no note of hers, and its steady frames do not run the stray's window out.
            val state = afterTonic().hear(tone(wrong, hops(n)) + quiet(300.0) + tone(52, 600.0))
            assertEquals("stray of $n hops", 0, state.missCount)
            assertEquals(1, state.index)
        }
    }

    @Test
    fun `the attack settled onto the wanted note with no new start is the wanted note`() {
        // A sharp onset that drifts onto the wanted note: the tracker moves the sounding note after its switch frames
        // with no onset. Only a window longer than the drift reaches it; the sweep of 2026-12-03 over the recorded runs left the window at 120 ms (`ScaleRules`).
        val state = afterTonic(ScaleRules(strayMs = 2000.0)).hear(tone(70, 300.0) + tone(70, 800.0, cents = -60.0))
        assertEquals(PlayedNote(a4, 69, ScaleMark.FIRST), state.played[1])
    }

    // ---- A note the phone did not hear ----

    @Test
    fun `a note the phone did not hear - the next note held past the window takes the wanted one as played`() {
        val state = afterTonic().hear(tone(71, 400.0))
        assertEquals(PlayedNote(a4, null, ScaleMark.SECOND), state.played[1])
        assertEquals(PlayedNote(b4, 71, ScaleMark.FIRST), state.played[2])
        assertEquals(3, state.index)
        assertEquals(0, state.missCount)
        assertEquals(ScaleLine.NEXT, state.line)
    }

    @Test
    fun `a note not heard after a miss is a second try, after two misses a shown one, and the next note is a first try`() {
        val once = afterTonic().hear(tone(wrong, 400.0) + quiet(200.0) + tone(71, 400.0))
        assertEquals(PlayedNote(a4, null, ScaleMark.SECOND), once.played[1])
        assertEquals(PlayedNote(b4, 71, ScaleMark.FIRST), once.played[2])
        val twice = afterTonic().hear(tone(wrong, 400.0) + quiet(200.0) + tone(wrong, 400.0) + quiet(200.0) + tone(71, 400.0))
        assertEquals(PlayedNote(a4, null, ScaleMark.SHOWN), twice.played[1])
        assertEquals(PlayedNote(b4, 71, ScaleMark.FIRST), twice.played[2])
        assertEquals(0, twice.misses)
    }

    // ---- Where the notes before and after collide ----

    @Test
    fun `at the top the note below played again does not take the top note as played`() {
        val top = slurred(notes.take(7)) // up to F♯5: G5 is wanted, and F♯5 is both the note before and the note after
        val retongued = game().hear(top + stop(fSharp5.midi) + tone(fSharp5.midi, 400.0))
        assertEquals(7, retongued.index)
        assertEquals(0, retongued.misses)
        assertEquals(0, retongued.missCount)
        val again = game().hear(top + quiet(200.0) + tone(fSharp5.midi, 400.0))
        assertEquals(7, again.index)
        assertEquals(0, again.missCount)
    }

    @Test
    fun `coming down a semitone the wanted note blown high is the wanted note, not the note before`() {
        val state = game().hear(tongued(notes.take(8)) + tone(79, 300.0, cents = -40.0)) // F♯5 wanted after G5
        assertEquals(PlayedNote(fSharp5, 79, ScaleMark.FIRST), state.played[8])
    }

    // ---- Sound carried over ----

    @Test
    fun `the note held on, a breath's dip and a tongued repeat of the note before are no miss`() {
        val held = game().hear(tone(67, 300.0) + tone(67, 1000.0))
        val dip = game().hear(tone(67, 300.0) + stop(67, level = 0.6f, minLevel = 0.4f) + tone(67, 600.0))
        val repeat = game().hear(tone(67, 300.0) + quiet(100.0) + tone(67, 600.0))
        for (state in listOf(held, dip, repeat)) {
            assertEquals(1, state.index)
            assertEquals(0, state.missCount)
            assertEquals(ScaleLine.NEXT, state.line)
        }
    }

    @Test
    fun `a wrong note held through a dip or re-tongued with no silence is one miss, not two`() {
        val game = afterTonic()
        game.hear(tone(wrong, 400.0))
        assertEquals(1, game.state.misses)
        game.hear(stop(wrong, level = 0.6f, minLevel = 0.4f) + tone(wrong, 400.0))
        assertEquals(1, game.state.misses)
        game.hear(stop(wrong) + tone(wrong, 400.0))
        assertEquals(1, game.state.misses)
        assertEquals(1, game.state.missCount)
        game.hear(quiet(200.0) + tone(wrong, 400.0))
        assertEquals(2, game.state.misses)
        assertEquals(2, game.state.missCount)
    }

    @Test
    fun `the wrong note again after a right note is judged afresh`() {
        val state = afterTonic().hear(tone(wrong, 400.0) + tone(69, 300.0) + tone(wrong, 400.0)) // B4 wanted, E5 again
        assertEquals(PlayedNote(a4, 69, ScaleMark.SECOND), state.played[1])
        assertEquals(1, state.misses)
        assertEquals(2, state.missCount)
    }

    @Test
    fun `a short blip of another note that ends inside the window is no miss`() {
        val state = afterTonic().hear(tone(wrong, hops(3)) + quiet(300.0))
        assertEquals(0, state.missCount)
        assertEquals(1, state.index)
        assertEquals(ScaleLine.NEXT, state.line)
    }

    // ---- Misses ----

    @Test
    fun `a second miss shows the note - this one, then a faint star`() {
        val game = afterTonic()
        game.hear(tone(wrong, 400.0))
        assertFalse(game.state.revealed)
        assertFalse(game.state.headGiven)
        assertEquals(ScaleLine.TRY_AGAIN, game.state.line)
        game.hear(quiet(200.0) + tone(wrong, 400.0))
        assertTrue(game.state.revealed)
        assertTrue(game.state.headGiven)
        assertEquals(ScaleLine.THIS_ONE, game.state.line)
        val state = game.hear(quiet(200.0) + tone(69, 300.0))
        assertEquals(PlayedNote(a4, 69, ScaleMark.SHOWN), state.played[1])
        assertEquals(0, state.misses)
        assertEquals(ScaleLine.NEXT, state.line)
        assertTrue(state.anyShown)
        assertFalse(state.revealed)
        assertEquals(1, state.score)
    }

    @Test
    fun `a third miss changes nothing but the shake`() {
        val state = afterTonic().hear(List(3) { tone(wrong, 400.0) + quiet(200.0) }.flatten())
        assertEquals(3, state.missCount)
        assertTrue(state.misses >= 2)
        assertTrue(state.revealed)
        assertEquals(ScaleLine.THIS_ONE, state.line)
        assertEquals(1, state.index)
    }

    // ---- Before the tonic, and sounds that are no note ----

    @Test
    fun `nothing before the tonic is a miss`() {
        val dMajor = Scale(Pitch(Letter.D, 0, 4), Mode.MAJOR, Span.OCTAVE, Shape.SCALE)
        val d4 = dMajor.tonic
        val game = game(dMajor)
        // A stray G, an A and a B: warming up (the tonic's letter in another octave is the exception, pinned below).
        game.hear(tone(67, 400.0) + quiet(200.0) + tone(69, 400.0) + quiet(200.0) + tone(71, 400.0) + quiet(200.0))
        assertEquals(0, game.state.misses)
        assertEquals(0, game.state.missCount)
        assertEquals(ScaleLine.START, game.state.line)
        assertEquals(0, game.state.index)
        val state = game.hear(tone(62, 300.0))
        assertEquals(PlayedNote(d4, 62, ScaleMark.FIRST), state.played.single())
        assertEquals(ScaleLine.NEXT, state.line)
    }

    @Test
    fun `before the tonic its letter in another octave is a miss, shown on a second`() {
        // C major over a twelfth starts on C4; she starts on C5, the scale an octave off (the final review's ruling).
        val scale = Scale(Pitch(Letter.C, 0, 4), Mode.MAJOR, Span.TWELFTH, Shape.SCALE)
        val game = game(scale)
        game.hear(tone(72, 400.0))
        assertEquals(1, game.state.misses)
        assertEquals(ScaleLine.TRY_AGAIN, game.state.line)
        assertEquals(0, game.state.index)
        game.hear(quiet(200.0) + tone(72, 400.0))
        assertTrue(game.state.revealed)
        assertEquals(ScaleLine.THIS_ONE, game.state.line)
        val state = game.hear(quiet(200.0) + tone(60, 300.0))
        assertEquals(PlayedNote(scale.tonic, 60, ScaleMark.SHOWN), state.played.single())
    }

    @Test
    fun `the tonic's octave attack strays are forgiven`() {
        for (n in 3..5) {
            val low = game().hear(tone(55, hops(n)) + tone(67, 300.0)) // G3: the detector's octave below at the onset
            assertEquals("G3 for $n hops", PlayedNote(g4, 67, ScaleMark.FIRST), low.played.single())
            assertEquals(0, low.missCount)
            val high = game().hear(tone(79, hops(n)) + tone(67, 300.0)) // G5 popping out at the attack
            assertEquals("G5 for $n hops", PlayedNote(g4, 67, ScaleMark.FIRST), high.played.single())
            assertEquals(0, high.missCount)
        }
    }

    @Test
    fun `noodling on other notes before the tonic is no miss`() {
        val state = game().hear(listOf(74, 72, 74, 76).flatMap { tone(it, 400.0) + quiet(200.0) }) // D5 C5 D5 E5 before G4
        assertEquals(0, state.missCount)
        assertEquals(ScaleLine.START, state.line)
        assertEquals(0, state.index)
    }

    @Test
    fun `a note filtered as none of hers ends the stray before it`() {
        // Case A: B4 wanted, C5 next. C5 for three to five hops (B4's attack a semitone sharp, and the scale's next note),
        // then B3 or D4 (no note of hers: under the range, or more than a whole tone under the round), then B4.
        for (n in 3..5) for (low in listOf(59, 62)) {
            val state = game().hear(tongued(notes.take(2)) + tone(72, hops(n)) + tone(low, hops(4)) + tone(71, 300.0))
            assertEquals("C5 for $n hops, then $low", PlayedNote(b4, 71, ScaleMark.FIRST), state.played[2])
            assertEquals("C5 for $n hops, then $low", 3, state.index)
            assertEquals("C5 for $n hops, then $low", 0, state.missCount)
        }
        // The wrong note held on is not ended by it (the residual ruling of 2026-12-03): played again after a hum, with no silence
        // between, it is the same wrong note going on, one miss. Silence still ends it.
        val again = afterTonic().hear(tone(wrong, 400.0) + tone(62, 400.0) + tone(wrong, 400.0))
        assertEquals(1, again.missCount)
    }

    @Test
    fun `a held wrong note with a flicker of its lower octave in its middle is one miss`() {
        for (n in 3..4) {
            // E5 held where A4 is wanted, the detector speaking its octave below (E4, under the round: no note of hers) for a few frames.
            val state = afterTonic().hear(tone(wrong, 400.0) + tone(wrong - 12, hops(n)) + tone(wrong, 400.0))
            assertEquals("a flicker of $n frames", 1, state.missCount)
            assertFalse("the note is not shown for it", state.revealed)
        }
    }

    @Test
    fun `a hum after a blip does not run the blip's window out`() {
        // Case B of the final review: an E5 blip where A4 is wanted, a hum at D4 (no note of hers), silence, then A4.
        val hum = afterTonic().hear(tone(wrong, hops(3)) + tone(62, 400.0) + quiet(200.0) + tone(69, 300.0))
        assertEquals(PlayedNote(a4, 69, ScaleMark.FIRST), hum.played[1])
        assertEquals(0, hum.missCount)
    }

    @Test
    fun `the tonic the phone did not hear is taken as played when the second note holds`() {
        val scale = Scale(Pitch(Letter.D, 0, 4), Mode.MAJOR, Span.OCTAVE, Shape.SCALE)
        val dMajor = ScaleNotes.of(scale)
        val state = game(scale).hear(tone(64, 400.0))
        assertEquals(listOf(PlayedNote(dMajor[0], null, ScaleMark.SECOND), PlayedNote(dMajor[1], 64, ScaleMark.FIRST)), state.played)
        assertEquals(0, state.missCount)
    }

    @Test
    fun `a voice talking plays no note`() {
        val state = afterTonic().hear(tone(52, 600.0) + quiet(200.0) + tone(100, 600.0) + quiet(200.0))
        assertEquals(1, state.played.size)
        assertEquals(0, state.misses)
        assertEquals(0, state.missCount)
    }

    // ---- Onsets far below the round (the low-onset rule, from the sweep of 2026-12-03 over the recorded runs) ----
    // The recorded runs named C4 to D4 in breath, humming or a voice, held long enough to pass the window, in music that
    // never went below E4: an onset more than a whole tone under the round's lowest note cannot be a slip of this scale.

    @Test
    fun `a voice more than a whole tone below the round is no note`() {
        val game = afterTonic() // G major from G4: its lowest note G4 (67)
        game.hear(tone(60, 1000.0)) // a steady C4, a voice or humming
        assertEquals(0, game.state.missCount)
        assertEquals(1, game.state.played.size)
        // A sweep that widens the slip by a fourth judges it again.
        assertEquals(1, afterTonic(ScaleRules(lowestSlip = 7)).hear(tone(60, 1000.0)).missCount)
        val state = game.hear(quiet(200.0) + tone(69, 300.0))
        assertEquals(PlayedNote(a4, 69, ScaleMark.FIRST), state.played[1])
        assertEquals(0, state.missCount)
    }

    @Test
    fun `a note a whole tone or a semitone below the round is a wrong note`() {
        for (midi in listOf(65, 66)) { // F4, a whole tone under G4, and F♯4: either may be a slip
            val state = afterTonic().hear(tone(midi, 400.0))
            assertEquals("MIDI $midi", 1, state.missCount)
            assertEquals(ScaleLine.TRY_AGAIN, state.line)
        }
    }

    @Test
    fun `on D major from D4 a C4 is a whole tone below and still judged`() {
        val scale = Scale(Pitch(Letter.D, 0, 4), Mode.MAJOR, Span.OCTAVE, Shape.SCALE)
        val state = game(scale).hear(tongued(listOf(scale.tonic)) + tone(60, 1000.0)) // E4 wanted
        assertEquals(1, state.missCount)
        assertEquals(1, state.index)
    }

    @Test
    fun `after the last note frames change nothing`() {
        val game = game()
        val done = game.hear(tongued(notes))
        assertTrue(done.roundOver)
        val after = game.hear(tone(wrong, 600.0) + quiet(200.0) + tone(67, 600.0))
        assertEquals(done, after)
    }

    @Test
    fun `sounding follows the tracker`() {
        val game = game()
        assertNull(game.state.sounding)
        game.hear(tone(wrong, 300.0))
        assertEquals(wrong, game.state.sounding)
        assertNotNull(game.result)
        game.hear(quiet(200.0))
        assertNull(game.state.sounding)
    }

    // ---- The numbers ----

    @Test
    fun `rules are named for a session's log and a sweep moves one`() {
        val fields = ScaleRules().fields()
        assertTrue(fields.toString(), "strayMs" to "120.0" in fields)
        assertTrue(fields.toString(), "highCents" to "75.0" in fields)
        assertTrue(fields.toString(), "lowestSlip" to "2" in fields)
        assertEquals(setOf("highCents", "strayMs", "lowestSlip"), ScaleRules.NAMES)
        assertEquals(90.0, ScaleRules().with("strayMs", 90.0).strayMs, 0.0)
        assertEquals(3, ScaleRules().with("lowestSlip", 3.0).lowestSlip)
        assertThrows(IllegalArgumentException::class.java) { ScaleRules().with("nothing", 1.0) }
    }
}
