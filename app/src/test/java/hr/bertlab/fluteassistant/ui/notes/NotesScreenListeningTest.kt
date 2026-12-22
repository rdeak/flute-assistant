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
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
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
import hr.bertlab.fluteassistant.ui.common.change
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
 * screen's lifecycle effects and the view model open the scales game's microphone together (the review of 2026-12-03), and
 * Hold's the same way since. The scales screen reports its staff on screen from a `LaunchedEffect`, as Hold's balloon does
 * (`OpenGame`); the fake engine counts each collection of its frames, one microphone opened.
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
            val microphone by vm.mic.collectAsState()
            NotesScreen(state = state, hold = hold, scales = scales, microphone = microphone, viewModel = vm)
        }
    }

    private var sideways by mutableStateOf(false)

    /** [show] on a phone that can turn: the window is the 915 x 411 dp phone's whichever way [sideways] says it lies. */
    private fun showTurning(vm: NotesViewModel) {
        compose.setContent {
            val state by vm.state.collectAsState()
            val hold by vm.hold.collectAsState()
            val scales by vm.scales.collectAsState()
            val microphone by vm.mic.collectAsState()
            SidewaysHost(sideways = sideways) {
                NotesScreen(state = state, hold = hold, scales = scales, microphone = microphone, viewModel = vm)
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

        compose.change { sideways = true }
        assertTrue("the turn left it open", vm.scales.value.listening)
        assertEquals("a turn on its side opened no second microphone", 1, engine.subscriptions)

        compose.change { sideways = false }
        assertTrue(vm.scales.value.listening)
        assertEquals("and the turn back none either", 1, engine.subscriptions)
    }

    /**
     * Hear's phrase is the screen's: the app put away (Home, another app over it) cuts it as leaving the tab does, and the
     * app back plays it again from the start (the review of 2026-12-22: only leaving the tab cut it, so it played on over
     * the phone's home screen).
     */
    @Test
    fun hears_phrase_is_cut_as_the_app_is_put_away_and_plays_again_as_it_comes_back() {
        val vm = viewModel()
        show(vm)
        compose.waitForIdle()
        vm.openGame(NotesGame.HEAR)
        compose.waitForIdle()
        assertTrue("the phrase plays as the staff shows it", vm.state.value.phrasePlaying)

        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED) // Home
        compose.waitForIdle()
        assertFalse("the phrase played on with the app put away", vm.state.value.phrasePlaying)

        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        assertTrue("the phrase cut by Home plays again as the app comes back", vm.state.value.phrasePlaying)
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
        assertTrue("the phone's yes reached the game", vm.mic.value.granted)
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

    /**
     * Hold's balloon opens its microphone the same way (since 2026-12-03): it comes on screen and the view model opens the
     * microphone, once; the screen's one effect closes it as the app goes away and opens it once more as it comes back, a
     * turn of the phone opens no second one, and the grid closes it.
     */
    @Test
    fun the_balloon_coming_on_screen_opens_holds_microphone_once() {
        val vm = viewModel()
        showTurning(vm)
        compose.waitForIdle()
        assertEquals("nothing opens on the grid, which shows no balloon", 0, engine.subscriptions)

        vm.openGame(NotesGame.HOLD)
        compose.waitForIdle()
        assertTrue("the phone's yes reached the game", vm.mic.value.granted)
        assertTrue(vm.hold.value.listening)
        assertEquals("one microphone, opened once as the balloon came", 1, engine.subscriptions)

        compose.change { sideways = true }
        compose.change { sideways = false }
        assertTrue("a turn and the turn back left it open", vm.hold.value.listening)
        assertEquals("and opened no second microphone", 1, engine.subscriptions)

        // The app goes away and comes back, the balloon still on screen: closed, then opened once more.
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.waitForIdle()
        assertFalse(vm.hold.value.listening)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        assertTrue(vm.hold.value.listening)
        assertEquals(2, engine.subscriptions)

        // The game goes back to the grid: the balloon leaves the screen, the microphone closes, and nothing opens it again.
        vm.closeGame("back_key")
        compose.waitForIdle()
        assertFalse(vm.hold.value.listening)
        assertEquals(2, engine.subscriptions)
    }
}
