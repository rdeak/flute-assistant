// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.flute.ChosenPart
import hr.bertlab.fluteassistant.domain.flute.FirstTune
import hr.bertlab.fluteassistant.domain.tour.TourStop
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** At a stop of the tour the tab can do that stop's one thing and nothing else ([tourActions]). */
@OptIn(ExperimentalCoroutinesApi::class)
class FluteTourActionsTest : FluteVmTestBase() {

    private val told = mutableListOf<TourStop>()

    /** The names of what does something: a default action is one object a class, so what is not it was given. */
    private fun live(actions: FluteActions): Set<String> {
        val none = FluteActions()
        return FluteActions::class.java.declaredFields.filter { !java.lang.reflect.Modifier.isStatic(it.modifiers) }
            .onEach { it.isAccessible = true }
            .filter { it.get(actions) !== it.get(none) }
            .map { it.name }
            .toSet()
    }

    @Test
    fun `each stop has its own actions alone`() = runTest(dispatcher) {
        val vm = loaded()
        val own = mapOf(
            TourStop.HEAR to setOf("onTogglePlayback"),
            TourStop.HEAR_PART to setOf("onTogglePlayback"),
            TourStop.CHOOSE to setOf("onPartMove", "onPartSettled"),
            TourStop.ADD_NOTE to setOf("onKeyPressed", "onKeyReleased", "onKeyActivated"),
            TourStop.PIANO_NAP to setOf("onNap"),
            TourStop.PIANO_WAKE to setOf("onNap"),
            TourStop.FLUTE_NAP to setOf("onNap"),
        )
        for (stop in TourStop.entries) assertEquals("$stop", own[stop].orEmpty(), live(vm.tourActions(stop) { told += it }))
    }

    @Test
    fun `a slide that chose moves the tour on`() = runTest(dispatcher) {
        val vm = loaded(FirstTune.score)
        vm.beginTour(first = false)
        val actions = vm.tourActions(TourStop.CHOOSE) { told += it }
        actions.onPartSettled(PartHow.HOLD)
        assertTrue("nothing chosen yet", told.isEmpty())
        actions.onPartMove(4, 1)
        assertTrue("the finger is still down", told.isEmpty())
        actions.onPartSettled(PartHow.HOLD)
        assertEquals(listOf(TourStop.CHOOSE), told)
        assertEquals(ChosenPart(1, 4), vm.state.value.chosenPart)
    }

    @Test
    fun `only the lit key writes`() = runTest(dispatcher) {
        val vm = loaded(FirstTune.score)
        vm.beginTour(first = false)
        vm.openWritingOnG()
        val actions = vm.tourActions(TourStop.ADD_NOTE) { told += it }
        actions.onKeyPressed(3)
        assertNull(vm.state.value.held)
        actions.onKeyPressed(4)
        after(300)
        actions.onKeyReleased(4)
        assertEquals(43, vm.state.value.score.line.items.size)
    }
}
