// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.perform.Performance
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.rest
import hr.bertlab.fluteassistant.domain.score.score
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the flute row keeps of its place ([LetGoPlace]): since stage 3 of 2026-12-10, the place a run ended at too. */
class LetGoPlaceTest {
    private val tune = score(listOf(note(60, HoldLength.QUARTER), note(62, HoldLength.QUARTER))).line.items
    private val other = score(listOf(note(64, HoldLength.QUARTER))).line.items
    private val at = RunPlace(target = 1, into = 3f)

    @Test
    fun `a run's place stays when the run ends, until the tune changes`() {
        val place = LetGoPlace()
        assertFalse("at rest the staff stands at its own place", place.holds(null, following = false, tune))
        assertFalse("a run follows its animal", place.holds(null, following = true, tune, at))
        assertNull("no end while it runs", place.ended)
        assertTrue("the run ended: its place stays", place.holds(null, following = false, tune))
        assertSame("where the animal kept the row last", at, place.ended)
        assertTrue("and stays while nothing changes", place.holds(null, following = false, tune))
        assertSame(at, place.ended)
        assertFalse("another tune: its own place", place.holds(null, following = false, other))
        assertNull(place.ended)
        assertEquals("a run's end is not the child's move", 0, place.moves)
    }

    @Test
    fun `a new tune in the frame the run ends is not held`() {
        // A file ends the run and changes the tune in one step (the final review of stage 3, I1).
        val place = LetGoPlace()
        place.holds(null, following = true, tune, at)
        assertFalse(place.holds(null, following = false, other))
        assertNull(place.ended)
    }

    @Test
    fun `Play's line with a rest to the piano's end and the child's line are one tune`() {
        val child = score(List(5) { note(60 + it, HoldLength.QUARTER) })
            .copy(piano = PianoPart.of(listOf(PianoNote(Pitch.of(48), PianoTime.ZERO, PianoTime(PianoTime.PER_QUARTER * 7), Hand.LOWER))))
        val play = Performance.scoreToPlay(child).line.items
        assertEquals("Play's line goes on with a rest", child.line.items.size + 1, play.size)
        val place = LetGoPlace()
        place.holds(null, following = true, play, at)
        assertTrue("Play ended: the child's line is the same tune", place.holds(null, following = false, child.line.items))
        assertSame(at, place.ended)
        // A child's line that ends with a rest: Play's rest joins it, the same steps but the last.
        val resting = score(List(5) { note(60 + it, HoldLength.QUARTER) } + rest(HoldLength.QUARTER)).copy(piano = child.piano)
        val playResting = Performance.scoreToPlay(resting).line.items
        assertEquals("Play's rest joins the child's", resting.line.items.size, playResting.size)
        val again = LetGoPlace()
        again.holds(null, following = true, playResting, at)
        assertTrue(again.holds(null, following = false, resting.line.items))
    }

    @Test
    fun `a drag or a step chosen after the run is the child's place`() {
        val place = LetGoPlace()
        place.holds(null, following = true, tune, at)
        place.holds(null, following = false, tune)
        place.dragged(tune)
        assertNull("a drag", place.ended)
        assertTrue(place.holds(null, following = false, tune))
        val chosen = LetGoPlace()
        chosen.holds(null, following = true, tune, at)
        chosen.holds(null, following = false, tune)
        assertTrue(chosen.holds(selectedIndex = 0, following = false, tune))
        assertNull("a step chosen", chosen.ended)
    }

    @Test
    fun `the child's place goes with any change of the child's line, a rest at its end too`() {
        // The first screen keeps the place on the child's own line (`TuneStaff`'s `placeLine`, since 2026-12-16), never on the
        // rest its page draws to the piano's end, so the match is exact: a rest written, sponged or made longer at the end is a
        // change of the tune (the review of 2026-12-16, its finding 1).
        val withRest = score(listOf(note(60, HoldLength.QUARTER), note(62, HoldLength.QUARTER), rest(HoldLength.QUARTER))).line.items
        val longerRest = score(listOf(note(60, HoldLength.QUARTER), note(62, HoldLength.QUARTER), rest(HoldLength.HALF))).line.items
        for ((placed, shown) in listOf(tune to withRest, withRest to tune, withRest to longerRest)) {
            val place = LetGoPlace()
            place.placed(placed)
            assertTrue("the same line keeps it", place.holds(null, following = false, placed))
            assertFalse("a rest written, sponged or made longer lets it go", place.holds(null, following = false, shown))
        }
    }

    @Test
    fun `a lit step that goes is not a run that ends`() {
        val place = LetGoPlace()
        assertFalse(place.holds(null, following = true, tune))
        assertFalse("the writing staff goes on to its own place", place.holds(null, following = false, tune))
        assertNull(place.ended)
    }
}
