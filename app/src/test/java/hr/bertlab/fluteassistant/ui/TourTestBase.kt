// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui

import android.Manifest
import android.app.Application
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.annotation.StringRes
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.flute.TuneInbox
import hr.bertlab.fluteassistant.domain.settings.MetronomeSettings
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
import hr.bertlab.fluteassistant.ui.fingers.FingersViewModel
import hr.bertlab.fluteassistant.ui.flute.FluteViewModel
import hr.bertlab.fluteassistant.ui.metronome.MetronomeViewModel
import hr.bertlab.fluteassistant.ui.notes.NotesViewModel
import hr.bertlab.fluteassistant.ui.theme.ThemeViewModel
import hr.bertlab.fluteassistant.ui.tour.OVER_MS
import hr.bertlab.fluteassistant.ui.tour.TOUR_LIT_TAG
import hr.bertlab.fluteassistant.ui.tour.TOUR_TAG
import hr.bertlab.fluteassistant.ui.tour.TourViewModel
import hr.bertlab.fluteassistant.ui.tuner.TunerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.robolectric.Shadows.shadowOf
import kotlin.random.Random
import kotlin.time.AbstractLongTimeSource
import kotlin.time.DurationUnit

/**
 * The whole app ([MainScreen]) over the hand-written fakes, for the robot's tours of the tabs: opened on a tab, the robot tapped,
 * the light touched by coordinates. JVM only: it needs the fakes, which the instrumented build does not see.
 */
@OptIn(ExperimentalCoroutinesApi::class)
abstract class TourTestBase {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val dispatcher = StandardTestDispatcher()
    protected val settings = FakeSettingsStore()
    protected val books = FakeBookStore()
    protected val inbox = TuneInbox()
    protected val player = FakeMetronomePlayer()
    protected val reference = FakeReferenceTonePlayer()

    /** The flute's own microphone and tick. */
    protected val ear = FakeTunerEngine()
    protected val tick = FakeMetronomePlayer()

    protected lateinit var metronome: MetronomeViewModel
    protected lateinit var tuner: TunerViewModel
    protected lateinit var notes: NotesViewModel
    protected lateinit var flute: FluteViewModel
    protected lateinit var fingers: FingersViewModel
    private lateinit var tour: TourViewModel

    /** What the screens asked the phone for, in order. */
    protected val asked = mutableListOf<Any?>()
    private val phone = object : ActivityResultRegistryOwner {
        override val activityResultRegistry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
                asked += input
            }
        }
    }

    private inner class PlayClock : AbstractLongTimeSource(DurationUnit.MILLISECONDS) {
        override fun read(): Long = dispatcher.scheduler.currentTime
    }

    @Before
    fun setUpMain() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDownMain() = Dispatchers.resetMain()

    protected fun allowMicrophone() =
        shadowOf(ApplicationProvider.getApplicationContext<Application>()).grantPermissions(Manifest.permission.RECORD_AUDIO)

    /** Time passes for the view models and the screen alike. */
    protected fun after(ms: Long) {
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

    protected fun openApp(tab: AppTab) {
        val pulse = MetronomeSettings(settings)
        metronome = MetronomeViewModel(player, pulse, FakeBackgroundPlayback())
        tuner = TunerViewModel(FakeTunerEngine(), settings, reference, FakeLogger())
        notes = NotesViewModel(
            settings, FakeReferenceTonePlayer(), FakeClock(), FakeLogger(), FakeTunerEngine(), FakeMetronomePlayer(), FakeHoldRecorder(),
            FakeScaleRecorder(), Random(1),
        )
        flute = FluteViewModel(
            settings, books, pulse, FakeFluteTonePlayer(), ear, FakeClock(10_000L), FakeLogger(), FakeListenRecorder(), inbox,
            tick, FakeOutputRoute(), PlayClock(), { true },
        )
        fingers = FingersViewModel(FakeLogger())
        tour = TourViewModel(settings, FakeLogger())
        val theme = ThemeViewModel(settings)
        val interactions = mutableIntStateOf(0)
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides phone) {
                MainScreen(
                    interactions = interactions, metronomeViewModel = metronome, tunerViewModel = tuner, notesViewModel = notes,
                    fluteViewModel = flute, themeViewModel = theme, fingersViewModel = fingers, tourViewModel = tour,
                )
            }
        }
        after(100)
        compose.onNode(hasText(word(tab.labelRes)) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
            .performSemanticsAction(SemanticsActions.OnClick)
        after(1000) // past the grid's wait for a double tap
    }

    protected fun word(@StringRes id: Int): String = compose.activity.getString(id)

    /** Does [move] on the screen's thread and lets it show. */
    protected fun does(move: () -> Unit) {
        compose.runOnUiThread(move)
        after(100)
    }

    private var toured = false

    protected fun tapRobot() {
        if (toured) after(OVER_MS + 50) // the tour before has let the screen go
        toured = true
        compose.onNodeWithContentDescription(word(R.string.tour_open)).performTouchInput { click() }
        after(100)
    }

    protected fun assertStop(stop: TourStop?) = assertEquals(stop, tour.tour.value?.stop)

    protected fun placeOf(node: SemanticsNodeInteraction): Rect = node.fetchSemanticsNode().boundsInRoot

    /** The light is round [part] (a place taken before the tour, which hides the screen under it) and little more. */
    protected fun assertLit(part: Rect) {
        val lit = placeOf(compose.onNodeWithTag(TOUR_LIT_TAG))
        val most = 24 * compose.density.density
        assertTrue("$lit is not round $part", lit.inflate(2f).contains(part.topLeft) && lit.inflate(2f).contains(part.bottomRight - Offset(1f, 1f)))
        assertTrue("$lit is much more than $part", lit.width <= part.width + most && lit.height <= part.height + most)
    }

    /** The light is over the lines [part], give or take the room about them: they are lit clear of the strip under them. */
    protected fun assertOver(part: Rect) {
        val lit = placeOf(compose.onNodeWithTag(TOUR_LIT_TAG))
        assertTrue("$lit is not over $part", lit.intersect(part).let { it.width >= part.width * 0.95f && it.height >= part.height * 0.95f })
    }

    protected fun touch(gesture: TouchInjectionScope.(Rect) -> Unit) {
        val lit = placeOf(compose.onNodeWithTag(TOUR_LIT_TAG))
        compose.onNodeWithTag(TOUR_TAG).performTouchInput { gesture(lit) }
        after(100)
    }

    /** A tap in the light, in its middle or at [x] and [y] of it. */
    protected fun tapLight(x: Float = 0.5f, y: Float = 0.5f) = touch { click(Offset(it.left + it.width * x, it.top + it.height * y)) }

    /** What a screen reader's double tap on the lit part does. */
    protected fun pressLight() {
        compose.onNodeWithTag(TOUR_LIT_TAG).performSemanticsAction(SemanticsActions.OnClick)
        after(100)
    }

    protected fun closeTour() {
        compose.onNodeWithContentDescription(word(R.string.tour_close)).performTouchInput { click() }
        after(100)
    }
}
