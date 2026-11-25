// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui

import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A press on a tab shows on its pill from the pill's centre (the review of 2026-11-25): the press's place is the cell's,
 * which would start the pill's ripple off to one side, or under the pill for a press on the word.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TabPressesTest {

    private val centre = Offset(30f, 20f)

    private fun forwarded(emit: suspend (MutableInteractionSource) -> Unit): List<Interaction> {
        val shown = mutableListOf<Interaction>()
        runTest {
            val cell = MutableInteractionSource()
            val pill = MutableInteractionSource()
            val eager = UnconfinedTestDispatcher(testScheduler)
            val forwarding = launch(eager) { showPressesOnPill(cell, pill) { centre } }
            val collecting = launch(eager) { pill.interactions.collect { shown += it } }
            emit(cell)
            forwarding.cancel()
            collecting.cancel()
        }
        return shown
    }

    @Test
    fun a_press_on_the_word_shows_on_the_pill_from_its_centre() {
        val press = PressInteraction.Press(Offset(36f, 55f))
        val shown = forwarded { it.emit(press); it.emit(PressInteraction.Release(press)) }
        assertEquals(2, shown.size)
        val onPill = shown[0] as PressInteraction.Press
        assertEquals(centre, onPill.pressPosition)
        assertSame("the release lets go of the press the pill shows", onPill, (shown[1] as PressInteraction.Release).press)
    }

    @Test
    fun a_cancelled_press_is_cancelled_on_the_pill() {
        val press = PressInteraction.Press(Offset(2f, 3f))
        val shown = forwarded { it.emit(press); it.emit(PressInteraction.Cancel(press)) }
        assertSame(shown[0], (shown[1] as PressInteraction.Cancel).press)
    }

    @Test
    fun focus_passes_as_it_is() {
        val focus = FocusInteraction.Focus()
        val shown = forwarded { it.emit(focus) }
        assertEquals(listOf<Interaction>(focus), shown)
    }

    @Test
    fun a_release_of_a_press_the_pill_never_showed_shows_nothing() {
        val shown = forwarded { it.emit(PressInteraction.Release(PressInteraction.Press(Offset.Zero))) }
        assertTrue("$shown", shown.isEmpty())
    }
}
