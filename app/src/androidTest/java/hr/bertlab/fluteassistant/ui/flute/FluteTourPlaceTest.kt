// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.flute.ChosenPart
import hr.bertlab.fluteassistant.domain.flute.FirstTune
import hr.bertlab.fluteassistant.domain.tour.TourStop
import hr.bertlab.fluteassistant.ui.common.UprightHost
import hr.bertlab.fluteassistant.ui.common.change
import hr.bertlab.fluteassistant.ui.metronome.MetronomeUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Where the page stands as the tour goes on: what the robot speaks of is in view. */
@RunWith(AndroidJUnit4::class)
class FluteTourPlaceTest {

    @get:Rule
    val compose = createComposeRule()

    private var state by mutableStateOf(FluteUiState(score = FirstTune.score))
    private var stop by mutableStateOf<TourStop?>(null)

    private fun place(): Float = compose
        .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange) and hasAnyAncestor(hasTestTag(FIRST_FLUTE_TAG)))
        .onFirst().fetchSemanticsNode().config[SemanticsProperties.HorizontalScrollAxisRange].value()

    private fun playedFirstLine() {
        compose.setContent {
            UprightHost(DpSize(360.dp, 640.dp)) { FluteContent(state, MetronomeUiState(), FluteActions(), tourStop = stop) }
        }
        for (step in 0..6) compose.change { state = state.copy(playing = Playing(step)) }
        compose.change { state = state.copy(playing = null) }
        assertTrue("the run left the page along the line", place() > 0f)
    }

    @Test
    fun the_line_just_heard_is_in_view_to_choose_from() {
        playedFirstLine()
        compose.change { stop = TourStop.CHOOSE }
        assertEquals(0f, place(), 0.5f)
    }

    @Test
    fun the_part_the_robot_chose_is_in_view() {
        playedFirstLine()
        val end = place()
        compose.change { stop = TourStop.CHOOSE }
        compose.change {
            state = state.copy(chosenPart = ChosenPart(2, 4))
            stop = TourStop.HEAR_PART
        }
        assertTrue("at the part's first step: ${place()} of $end", place() > 0f && place() < end)
    }
}
