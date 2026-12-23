// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.tour

import hr.bertlab.fluteassistant.domain.tour.TourStop.ADD_NOTE
import hr.bertlab.fluteassistant.domain.tour.TourStop.CHANGE
import hr.bertlab.fluteassistant.domain.tour.TourStop.CHOOSE
import hr.bertlab.fluteassistant.domain.tour.TourStop.HEAR
import hr.bertlab.fluteassistant.domain.tour.TourStop.HEAR_PART
import hr.bertlab.fluteassistant.domain.tour.TourStop.HELP
import hr.bertlab.fluteassistant.domain.tour.TourStop.LISTEN
import hr.bertlab.fluteassistant.domain.tour.TourStop.MORE_TABS
import hr.bertlab.fluteassistant.domain.tour.TourStop.PART
import hr.bertlab.fluteassistant.domain.tour.TourStop.SLOWER
import hr.bertlab.fluteassistant.domain.tour.TourStop.YOUR_TURN
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The order of the tours' stops (spec `2026-12-22-onboarding-tour-design.md`). */
class TourTest {

    private val tunes = listOf(HEAR, LISTEN, CHOOSE, HEAR_PART, PART, SLOWER, CHANGE, ADD_NOTE, YOUR_TURN, MORE_TABS)

    private fun walk(from: Tour): List<TourStop> = generateSequence(from) { it.done(it.stop) }.map { it.stop }.toList()

    private fun at(stop: TourStop, first: Boolean = true): Tour =
        generateSequence(Tour(TourKind.TUNES, first)) { it.done(it.stop) }.first { it.stop == stop }

    @Test
    fun `the first tour of Tunes ends at the robot, one played again after the tabs`() {
        assertEquals(tunes + HELP, walk(Tour(TourKind.TUNES, first = true)))
        assertEquals(tunes, walk(Tour(TourKind.TUNES)))
    }

    @Test
    fun `the other tours are one or two stops`() {
        assertEquals(listOf(TourStop.SPEED, TourStop.BEAT), walk(Tour(TourKind.METRONOME)))
        assertEquals(listOf(TourStop.NAME_NOTE, TourStop.IN_TUNE), walk(Tour(TourKind.TUNER)))
        assertEquals(listOf(TourStop.LET_ME_HEAR), walk(Tour(TourKind.MIC_CARD)))
        assertEquals(listOf(TourStop.BY_FINGER, TourStop.BY_FLUTE), walk(Tour(TourKind.GAMES)))
        assertEquals(listOf(TourStop.GAME_LINE), walk(Tour(TourKind.GAME)))
        assertEquals(listOf(TourStop.PICK_ONE), walk(Tour(TourKind.SCALE_PAGE)))
        assertEquals(listOf(TourStop.LETTERS, TourStop.CHART), walk(Tour(TourKind.FINGERS)))
    }

    @Test
    fun `closing the first tour goes to the robot, and from there out`() {
        for (stop in tunes) assertEquals(HELP, at(stop).close()?.stop)
        assertNull(at(HELP).close())
        for (stop in tunes) assertNull(at(stop, first = false).close())
    }

    @Test
    fun `a stop is done once, and only the one that stands`() {
        val listening = Tour(TourKind.TUNES).done(HEAR)
        assertEquals(LISTEN, listening?.stop)
        assertEquals(listening, listening?.done(HEAR))
    }

    @Test
    fun `the second quick tap makes the robot choose, and only where it can`() {
        val choosing = at(CHOOSE)
        assertFalse(choosing.quickTap().choosesItself)
        assertTrue(choosing.quickTap().quickTap().choosesItself)
        val hearing = Tour(TourKind.TUNES)
        assertEquals(hearing, hearing.quickTap().quickTap())
        assertEquals("the count starts anew", 0, choosing.quickTap().done(CHOOSE)?.quickTaps)
    }

    @Test
    fun `an app put away in the middle of Play stands at that Play again`() {
        assertEquals(HEAR, at(LISTEN).interrupted()?.stop)
        assertEquals(HEAR_PART, at(PART).interrupted()?.stop)
        for (stop in tunes - LISTEN - PART + HELP) assertEquals(stop, at(stop).interrupted()?.stop)
    }

    private val views = mapOf(
        TourKind.PLAY to listOf(TourStop.FOLLOW, TourStop.PIANO_NAP, TourStop.PIANO_WAKE, TourStop.FLUTE_NAP),
        TourKind.WRITING to listOf(TourStop.HOLD_KEY, TourStop.FIX_NOTE, TourStop.WRITE_OK),
        TourKind.LISTEN to listOf(TourStop.LAND, TourStop.MARKS),
        TourKind.SLOTS to listOf(TourStop.SIX_TUNES),
        TourKind.LOAD to listOf(TourStop.NEW_TUNES),
        TourKind.SPEED to listOf(TourStop.RING),
    )

    @Test
    fun `an open view of Tunes has its own stops`() {
        for ((kind, stops) in views) assertEquals("$kind", stops, walk(Tour(kind)))
        assertEquals(views.keys, TourKind.entries.filter { it.ofView }.toSet())
    }

    @Test
    fun `a stop with nothing to point at is left out`() {
        val alone = Tour(TourKind.PLAY, without = setOf(TourStop.PIANO_NAP, TourStop.PIANO_WAKE, TourStop.FLUTE_NAP))
        assertEquals(listOf(TourStop.FOLLOW), walk(alone))
        assertEquals(listOf(TourStop.LAND), walk(Tour(TourKind.LISTEN, without = setOf(TourStop.MARKS))))
        assertEquals("the first of them too", listOf(TourStop.FIX_NOTE, TourStop.WRITE_OK), walk(Tour(TourKind.WRITING, without = setOf(TourStop.HOLD_KEY))))
    }

    @Test
    fun `a view's help is over when it is closed or the app put away`() {
        for (kind in views.keys) for (tour in generateSequence(Tour(kind)) { it.done(it.stop) }) {
            assertNull("$tour", tour.close())
            assertNull("$tour", tour.interrupted())
        }
    }
}
