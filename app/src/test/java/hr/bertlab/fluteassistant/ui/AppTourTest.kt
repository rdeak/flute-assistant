// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.flute.BookStore
import hr.bertlab.fluteassistant.domain.flute.ChosenPart
import hr.bertlab.fluteassistant.domain.flute.FirstTune
import hr.bertlab.fluteassistant.domain.flute.Opened
import hr.bertlab.fluteassistant.domain.flute.TuneInbox
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.domain.settings.MetronomeSettings
import hr.bertlab.fluteassistant.domain.tour.TourKind
import hr.bertlab.fluteassistant.domain.tour.TourStop
import hr.bertlab.fluteassistant.fakes.FakeBackgroundPlayback
import hr.bertlab.fluteassistant.fakes.FakeBookStore
import hr.bertlab.fluteassistant.fakes.FakeClock
import hr.bertlab.fluteassistant.fakes.FakeFluteTonePlayer
import hr.bertlab.fluteassistant.fakes.FakeHoldRecorder
import hr.bertlab.fluteassistant.fakes.FakeListenRecorder
import hr.bertlab.fluteassistant.fakes.FakeLogger
import hr.bertlab.fluteassistant.fakes.FakeMetronomePlayer
import hr.bertlab.fluteassistant.fakes.FakeOutputRoute
import hr.bertlab.fluteassistant.fakes.FakeReferenceTonePlayer
import hr.bertlab.fluteassistant.fakes.FakeScaleRecorder
import hr.bertlab.fluteassistant.fakes.FakeSettingsStore
import hr.bertlab.fluteassistant.fakes.FakeTunerEngine
import hr.bertlab.fluteassistant.ui.common.BackKey
import hr.bertlab.fluteassistant.ui.common.LocalTourTargets
import hr.bertlab.fluteassistant.ui.common.TourTargets
import hr.bertlab.fluteassistant.ui.fingers.FingersViewModel
import hr.bertlab.fluteassistant.ui.flute.FluteScreen
import hr.bertlab.fluteassistant.ui.flute.FluteView
import hr.bertlab.fluteassistant.ui.flute.FluteViewModel
import hr.bertlab.fluteassistant.ui.metronome.MetronomeUiState
import hr.bertlab.fluteassistant.ui.metronome.MetronomeViewModel
import hr.bertlab.fluteassistant.ui.notes.NotesViewModel
import hr.bertlab.fluteassistant.ui.theme.FluteAssistantTheme
import hr.bertlab.fluteassistant.ui.tour.TOUR_LIT_TAG
import hr.bertlab.fluteassistant.ui.tour.TOUR_TAG
import hr.bertlab.fluteassistant.ui.tour.TourStage
import hr.bertlab.fluteassistant.ui.tour.TourViewModel
import hr.bertlab.fluteassistant.ui.tour.target
import hr.bertlab.fluteassistant.ui.tuner.TunerViewModel
import kotlinx.coroutines.delay
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.AbstractLongTimeSource
import kotlin.time.DurationUnit

/**
 * The tour of Tunes played as a child plays it: the real flute screen and view model under the real layer, touched by
 * coordinates. JVM only: it needs the fakes, which the instrumented build does not see.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class AppTourTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val dispatcher = StandardTestDispatcher()
    private val settings = FakeSettingsStore().apply { tourSeen = false }
    private val store = FakeBookStore()
    private val inbox = TuneInbox()
    private val back = BackKey()
    private var targets: TourTargets? = null

    private inner class PlayClock : AbstractLongTimeSource(DurationUnit.MILLISECONDS) {
        override fun read(): Long = dispatcher.scheduler.currentTime
    }

    /** A shelf that takes a moment to read, as the phone's does. */
    private inner class SlowShelf : BookStore by store {
        override suspend fun loadScores(): List<Score> {
            delay(200)
            return store.loadScores()
        }
    }

    private lateinit var flute: FluteViewModel
    private lateinit var tour: TourViewModel
    private lateinit var app: AppTour

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    /** Time passes for the view model and the screen alike, in steps small enough for a held key. */
    private fun after(ms: Long) {
        var left = ms
        do {
            val step = minOf(left, 50L)
            compose.runOnUiThread {
                dispatcher.scheduler.advanceTimeBy(step)
                dispatcher.scheduler.runCurrent()
            }
            compose.mainClock.advanceTimeBy(step)
            compose.waitForIdle()
            left -= step
        } while (left > 0)
    }

    /** The app opened on [tune] and the tour begun, once the books are read or, with [early], before. */
    private fun open(first: Boolean = true, tune: Score = FirstTune.score, early: Boolean = false) {
        store.scores[0] = tune
        val metronome = MetronomeSettings(settings)
        metronome.update { it.withBpm(100) }
        flute = FluteViewModel(
            settings, if (early) SlowShelf() else store, metronome, FakeFluteTonePlayer(), FakeTunerEngine(), FakeClock(10_000L), FakeLogger(), FakeListenRecorder(),
            inbox, FakeMetronomePlayer(), FakeOutputRoute(), PlayClock(), { true },
        )
        tour = TourViewModel(settings, FakeLogger())
        app = AppTour(
            tour, flute, MetronomeViewModel(FakeMetronomePlayer(), metronome, FakeBackgroundPlayback()),
            TunerViewModel(FakeTunerEngine(), settings, FakeReferenceTonePlayer(), FakeLogger()),
            NotesViewModel(
                settings, FakeReferenceTonePlayer(), FakeClock(), FakeLogger(), FakeTunerEngine(), FakeMetronomePlayer(), FakeHoldRecorder(),
                FakeScaleRecorder(), Random(1),
            ),
            FingersViewModel(FakeLogger()),
        )
        compose.setContent {
            FluteAssistantTheme(darkTheme = false) {
                val state by flute.state.collectAsStateWithLifecycle()
                val now by tour.tour.collectAsStateWithLifecycle()
                TourStage(now, sideways = false, onTap = app::act, onReader = app::act, onQuickTap = app::quickTap, onClose = app::close) {
                    targets = LocalTourTargets.current
                    back.Watch()
                    Column(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f)) {
                            FluteScreen(state, flute, MetronomeUiState(), onOpenFile = {}, tourStop = now?.stop, onTourDone = app::done)
                        }
                        TabBar(selected = AppTab.FLUTE, onSelect = {}, drumBeating = false, beatPulse = 0L)
                    }
                }
            }
        }
        after(50)
        compose.runOnUiThread { if (first) app.beginFirst() else app.begin(AppTab.FLUTE) }
        after(50)
    }

    private fun stop() = tour.tour.value?.stop

    private fun assertStop(stop: TourStop?) = assertEquals(stop, stop())

    /** A tap in the middle of the light, or at [x] of its width. */
    private fun tap(x: Float = 0.5f, y: Float = 0.5f) {
        val lit = checkNotNull(targets!!.boundsOf(stop()!!.target)) { "nothing lit at ${stop()}" }
        compose.onNodeWithTag(TOUR_TAG).performTouchInput { click(Offset(lit.left + lit.width * x, lit.top + lit.height * y)) }
        after(50)
    }

    /** What plays plays out. */
    private fun playOut() {
        var waited = 0
        while (flute.state.value.isPlaying) {
            after(500)
            check(++waited < 60) { "it never ended" }
        }
        after(50)
    }

    private fun slide() {
        val lit = targets!!.boundsOf(TourStop.CHOOSE.target)!!
        compose.onNodeWithTag(TOUR_TAG).performTouchInput {
            down(Offset(lit.left + lit.width * 0.45f, lit.top + lit.height * 0.3f))
            advanceEventTime(700)
            moveBy(Offset(lit.width * 0.1f, 0f))
            advanceEventTime(50)
            moveBy(Offset(lit.width * 0.1f, 0f))
            advanceEventTime(50)
        }
        after(100)
        compose.onNodeWithTag(TOUR_TAG).performTouchInput { up() }
        after(100)
    }

    @Test
    fun `the whole first tour is played`() {
        open()
        assertStop(TourStop.HEAR)
        tap()
        assertStop(TourStop.LISTEN)
        assertTrue(flute.state.value.isPlaying)
        playOut()
        assertStop(TourStop.CHOOSE)
        slide()
        assertStop(TourStop.HEAR_PART)
        assertNotNull(flute.state.value.chosenPart)
        tap()
        assertStop(TourStop.PART)
        playOut()
        assertStop(TourStop.SLOWER)
        assertNull(flute.state.value.chosenPart)
        tap()
        assertEquals("the speed panel stays shut", FluteView.FIRST, flute.state.value.view)
        assertStop(TourStop.CHANGE)
        tap(y = 0.95f)
        assertStop(TourStop.ADD_NOTE)
        assertEquals(FluteView.WRITING, flute.state.value.view)
        tap()
        after(400)
        assertEquals(43, flute.state.value.score.line.items.size)
        assertStop(TourStop.ADD_NOTE)
        after(1500)
        assertStop(TourStop.YOUR_TURN)
        assertEquals(FluteView.FIRST, flute.state.value.view)
        tap()
        assertStop(TourStop.MORE_TABS)
        assertFalse(settings.tourSeen)
        tap()
        assertStop(TourStop.HELP)
        after(1000)
        compose.onNodeWithTag(TOUR_TAG).performTouchInput { click(center) }
        after(50)
        assertStop(null)
        assertTrue(settings.tourSeen)
        assertEquals("the note is the child's", 43, store.scores[0].line.items.size)
    }

    @Test
    fun `two quick taps on Play leave it playing`() {
        open()
        val lit = targets!!.boundsOf(stop()!!.target)!!
        compose.onNodeWithTag(TOUR_TAG).performTouchInput {
            click(lit.center)
            advanceEventTime(60)
            click(lit.center)
        }
        after(200)
        assertStop(TourStop.LISTEN)
        assertTrue(flute.state.value.isPlaying)
    }

    @Test
    fun `a second quick tap makes the robot choose`() {
        open()
        tap()
        playOut()
        tap(y = 0.3f)
        assertStop(TourStop.CHOOSE)
        assertEquals("no writing", FluteView.FIRST, flute.state.value.view)
        tap(y = 0.3f)
        assertStop(TourStop.HEAR_PART)
        assertEquals(ChosenPart(2, 4), flute.state.value.chosenPart)
    }

    @Test
    fun `a screen reader can play it all`() {
        open(first = false)
        var steps = 0
        while (stop() != null) {
            if (stop() == TourStop.LISTEN || stop() == TourStop.PART) {
                playOut()
            } else {
                compose.onNodeWithTag(TOUR_LIT_TAG).performSemanticsAction(SemanticsActions.OnClick)
                after(if (stop() == TourStop.ADD_NOTE && flute.state.value.held == null) 100 else 50)
                if (flute.state.value.view == FluteView.WRITING && flute.state.value.score.line.items.size > 42 || flute.state.value.held != null) after(3000)
            }
            check(++steps < 20) { "stuck at ${stop()}" }
        }
        assertEquals("only shown", 42, store.scores[0].line.items.size)
    }

    @Test
    fun `Back leaves it at every stop, whatever the screen under it opened`() {
        for (at in TourKind.TUNES.stops) {
            if (at == TourKind.TUNES.stops.first()) open(first = false) else compose.runOnUiThread { app.begin(AppTab.FLUTE) }
            after(50)
            while (stop() != at) {
                when (stop()) {
                    TourStop.LISTEN, TourStop.PART -> playOut()
                    TourStop.CHOOSE -> { tap(y = 0.3f); tap(y = 0.3f) }
                    TourStop.ADD_NOTE -> { tap(); after(2000) }
                    else -> tap()
                }
            }
            back.press(compose)
            after(50)
            assertNull("$at", stop())
            assertFalse("$at", flute.state.value.isRunning)
            assertEquals("$at", FluteView.FIRST, flute.state.value.view)
            assertNull("$at", flute.state.value.chosenPart)
        }
    }

    @Test
    fun `the cross stops the tune and shows the robot, with the child's tune back`() {
        val own = score(n(72, 4), n(74, 4), tempo = 100)
        open(first = true, tune = own)
        assertEquals(FirstTune.score, flute.state.value.score)
        tap()
        compose.onNodeWithContentDescription("Close the tour").performTouchInput { click() }
        after(50)
        assertStop(TourStop.HELP)
        assertFalse(flute.state.value.isPlaying)
        assertEquals(own, flute.state.value.score)
        // The second tap of an eager finger does not send the robot away unread.
        compose.onNodeWithTag(TOUR_TAG).performTouchInput { click(center) }
        after(50)
        assertStop(TourStop.HELP)
    }

    @Test
    fun `put away while it plays, it asks for Play again`() {
        open()
        tap()
        compose.runOnUiThread {
            flute.leaveTab()
            app.interrupted()
        }
        after(100)
        assertStop(TourStop.HEAR)
        assertFalse(flute.state.value.isPlaying)
    }

    /** To the stop where the chosen part plays, with half a beat of it heard. */
    private fun toPart() {
        assertStop(TourStop.HEAR)
        tap()
        playOut()
        tap(y = 0.3f)
        tap(y = 0.3f)
        assertStop(TourStop.HEAR_PART)
        tap()
        assertStop(TourStop.PART)
        after(300)
        assertTrue(flute.state.value.isPlaying)
    }

    @Test
    fun `put away while the part plays, its Play has the part still`() {
        open()
        toPart()
        compose.runOnUiThread {
            flute.leaveTab()
            app.interrupted()
        }
        after(100)
        assertStop(TourStop.HEAR_PART)
        assertEquals(ChosenPart(2, 4), flute.state.value.chosenPart)
    }

    @Test
    fun `left while the part plays, the child's own part is back`() {
        open(first = false, tune = score(n(72, 4), n(74, 4), n(76, 4), n(77, 4), n(79, 4), tempo = 100))
        back.press(compose)
        after(50)
        assertStop(null)
        compose.runOnUiThread { flute.chooseTricky() }
        after(50)
        val chosen = flute.state.value.chosenPart
        assertNotNull(chosen)
        compose.runOnUiThread { app.begin(AppTab.FLUTE) }
        after(50)
        assertNull(flute.state.value.chosenPart)
        toPart()
        back.press(compose)
        after(100)
        assertStop(null)
        assertEquals(chosen, flute.state.value.chosenPart)
    }

    @Test
    fun `the robot tapped before the books are read starts nothing over the child's tune`() {
        val own = score(n(72, 4), n(74, 4), tempo = 100)
        open(first = false, tune = own, early = true)
        assertStop(null)
        after(300)
        assertEquals(own, flute.state.value.score)
        compose.runOnUiThread { app.begin(AppTab.FLUTE) }
        after(50)
        assertStop(TourStop.HEAR)
    }

    @Test
    fun `a file ends it and stands in the slot`() {
        open(first = false, tune = score(n(72, 4), tempo = 100))
        val file = score(n(67, 4), n(69, 4), tempo = 90)
        compose.runOnUiThread { inbox.offer(Opened.Tune(file)) }
        after(50)
        compose.runOnUiThread { app.fileCame() }
        after(50)
        assertStop(null)
        assertEquals(file, flute.state.value.score)
        assertEquals(file, store.scores[0])
    }
}
