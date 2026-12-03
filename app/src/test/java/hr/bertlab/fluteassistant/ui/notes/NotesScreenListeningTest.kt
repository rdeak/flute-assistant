// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import android.Manifest
import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.notes.NotesGame
import hr.bertlab.fluteassistant.fakes.FakeClock
import hr.bertlab.fluteassistant.fakes.FakeHoldRecorder
import hr.bertlab.fluteassistant.fakes.FakeLogger
import hr.bertlab.fluteassistant.fakes.FakeMetronomePlayer
import hr.bertlab.fluteassistant.fakes.FakeReferenceTonePlayer
import hr.bertlab.fluteassistant.fakes.FakeScaleRecorder
import hr.bertlab.fluteassistant.fakes.FakeSettingsStore
import hr.bertlab.fluteassistant.fakes.FakeTunerEngine
import hr.bertlab.fluteassistant.ui.common.SidewaysHost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import kotlin.random.Random

/**
 * The stateful [NotesScreen] with a real [NotesViewModel] over the hand-written fakes, on the JVM under Robolectric: how the
 * screen's lifecycle effects and the view model open the scales game's microphone together (the review of 2026-12-03). The
 * scales screen reports its staff on screen from a `LaunchedEffect`, as Hold's balloon does (`OpenGame`); the fake engine
 * counts each collection of its frames, one microphone opened.
 */
@RunWith(AndroidJUnit4::class)
class NotesScreenListeningTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val engine = FakeTunerEngine()

    @Before
    fun allowTheMicrophone() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>()).grantPermissions(Manifest.permission.RECORD_AUDIO)
    }

    private fun viewModel() = NotesViewModel(
        FakeSettingsStore(), FakeReferenceTonePlayer(), FakeClock(), FakeLogger(), engine, FakeMetronomePlayer(),
        FakeHoldRecorder(), FakeScaleRecorder(), Random(1),
    )

    /** The tab as `MainScreen` hosts it, its states collected: the scales screen reports its staff on screen itself. */
    private fun show(vm: NotesViewModel) {
        compose.setContent {
            val state by vm.state.collectAsState()
            val hold by vm.hold.collectAsState()
            val scales by vm.scales.collectAsState()
            NotesScreen(state = state, hold = hold, scales = scales, viewModel = vm)
        }
    }

    private var sideways by mutableStateOf(false)

    /** [show] on a phone that can turn: the window is the 915 x 411 dp phone's whichever way [sideways] says it lies. */
    private fun showTurning(vm: NotesViewModel) {
        compose.setContent {
            val state by vm.state.collectAsState()
            val hold by vm.hold.collectAsState()
            val scales by vm.scales.collectAsState()
            SidewaysHost(sideways = sideways) {
                NotesScreen(state = state, hold = hold, scales = scales, viewModel = vm)
            }
        }
    }

    /**
     * A turn of the phone with the staff on screen leaves the microphone as it was: the staff is on screen on its side as it is
     * upright (until 2026-12-03 the sideways page drew none, so a turn closed the microphone and the turn back opened a second
     * one), so the view model hears nothing of the turn and the engine is subscribed once.
     */
    @Test
    fun the_scales_microphone_opens_once_across_a_turn_on_the_question() {
        val vm = viewModel()
        showTurning(vm)
        compose.waitForIdle()
        vm.openGame(NotesGame.SCALES)
        compose.waitForIdle()
        assertTrue(vm.scales.value.listening)
        assertEquals("one microphone, opened once as the staff came", 1, engine.subscriptions)

        compose.runOnIdle { sideways = true }
        compose.waitForIdle()
        assertTrue("the turn left it open", vm.scales.value.listening)
        assertEquals("a turn on its side opened no second microphone", 1, engine.subscriptions)

        compose.runOnIdle { sideways = false }
        compose.waitForIdle()
        assertTrue(vm.scales.value.listening)
        assertEquals("and the turn back none either", 1, engine.subscriptions)
    }

    @Test
    fun the_scales_staff_coming_on_screen_opens_the_microphone_once() {
        val vm = viewModel()
        show(vm)
        compose.waitForIdle()
        assertEquals("nothing opens on the grid, which shows no staff", 0, engine.subscriptions)

        // A tile of the grid opens the game: the staff is on screen as the screen shows it, and the microphone opens with it.
        vm.openGame(NotesGame.SCALES)
        compose.waitForIdle()
        assertTrue("the phone's yes reached the game", vm.scales.value.permissionGranted)
        assertTrue(vm.scales.value.listening)
        assertEquals("one microphone, opened once as the staff came", 1, engine.subscriptions)

        // The app goes away and comes back, the staff still on screen: closed, then opened once more.
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.waitForIdle()
        assertFalse(vm.scales.value.listening)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        assertTrue(vm.scales.value.listening)
        assertEquals(2, engine.subscriptions)

        // The game goes back to the grid: the staff leaves the screen, the microphone closes, and nothing opens it again.
        vm.closeGame("back_key")
        compose.waitForIdle()
        assertFalse(vm.scales.value.listening)
        assertEquals(2, engine.subscriptions)
    }
}
