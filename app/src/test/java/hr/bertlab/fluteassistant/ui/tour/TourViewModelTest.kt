// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.tour

import hr.bertlab.fluteassistant.domain.tour.TourKind
import hr.bertlab.fluteassistant.domain.tour.TourStop
import hr.bertlab.fluteassistant.fakes.FakeLogger
import hr.bertlab.fluteassistant.fakes.FakeSettingsStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The tour's own model: what stands, when the first one is stored as seen, and its log lines. */
class TourViewModelTest {

    private val settings = FakeSettingsStore().apply { tourSeen = false }
    private val logger = FakeLogger()
    private val vm = TourViewModel(settings, logger)

    private fun stop() = vm.tour.value?.stop

    private fun lines() = logger.lines

    private fun play(until: TourStop?) {
        while (stop() != until) vm.done(stop()!!)
    }

    @Test
    fun `the first tour played to its end is seen, and not before`() {
        vm.start(TourKind.TUNES, first = true)
        play(TourStop.HELP)
        assertFalse(settings.tourSeen)
        vm.done(TourStop.HELP)
        assertNull(vm.tour.value)
        assertTrue(settings.tourSeen)
        assertEquals("tour.start tab=tunes how=first", lines().first())
        assertEquals("tour.end how=done", lines().last())
    }

    @Test
    fun `the first tour left by its cross goes to the robot, and is seen after it`() {
        vm.start(TourKind.TUNES, first = true)
        vm.close("x")
        assertEquals(TourStop.HELP, stop())
        assertFalse(settings.tourSeen)
        vm.done(TourStop.HELP)
        assertTrue(settings.tourSeen)
        assertEquals("tour.end how=x", lines().last())
    }

    @Test
    fun `Back twice leaves the first tour`() {
        vm.start(TourKind.TUNES, first = true)
        vm.close("back")
        vm.close("back")
        assertNull(vm.tour.value)
        assertTrue(settings.tourSeen)
        assertEquals("tour.end how=back", lines().last())
    }

    @Test
    fun `a file ends a tour outright`() {
        vm.start(TourKind.TUNES, first = true)
        vm.leave("file")
        assertNull(vm.tour.value)
        assertTrue(settings.tourSeen)
        assertEquals("tour.end how=file", lines().last())
        vm.leave("file")
        assertEquals("nothing with no tour", 1, lines().count { it.startsWith("tour.end") })
    }

    @Test
    fun `one played again stores nothing and says who asked`() {
        vm.start(TourKind.TUNES)
        vm.close("x")
        assertNull(vm.tour.value)
        assertFalse(settings.tourSeen)
        assertEquals(listOf("tour.start tab=tunes how=robot", "tour.stop name=hear", "tour.end how=x"), lines())
    }

    @Test
    fun `each stop is logged once`() {
        vm.start(TourKind.TUNES)
        vm.done(TourStop.HEAR)
        vm.done(TourStop.HEAR)
        vm.done(TourStop.LISTEN)
        assertEquals(listOf("tour.stop name=hear", "tour.stop name=listen", "tour.stop name=choose"), lines().drop(1))
    }

    @Test
    fun `a tour that stands is not begun over`() {
        vm.start(TourKind.TUNES, first = true)
        vm.done(TourStop.HEAR)
        vm.start(TourKind.TUNES)
        assertEquals(TourStop.LISTEN, stop())
        assertTrue(vm.tour.value!!.first)
    }

    @Test
    fun `a view's help is logged by its view, and ends when the app is put away`() {
        val names = mapOf(
            TourKind.PLAY to "play", TourKind.WRITING to "writing", TourKind.LISTEN to "listen", TourKind.SLOTS to "slots",
            TourKind.LOAD to "load", TourKind.SPEED to "speed",
        )
        for ((kind, name) in names) {
            vm.start(kind)
            assertEquals("tour.start tab=$name how=robot", lines()[lines().size - 2])
            vm.interrupted()
            assertNull(vm.tour.value)
            assertEquals("tour.end how=away", lines().last())
        }
    }

    @Test
    fun `a stop left out never stands`() {
        vm.start(TourKind.LISTEN, without = setOf(TourStop.MARKS))
        vm.done(TourStop.LAND)
        assertNull(vm.tour.value)
    }
}
