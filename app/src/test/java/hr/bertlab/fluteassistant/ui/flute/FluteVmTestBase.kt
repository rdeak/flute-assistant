// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.lifecycle.viewModelScope
import hr.bertlab.fluteassistant.domain.flute.Opened
import hr.bertlab.fluteassistant.domain.flute.TuneInbox
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.settings.MetronomeSettings
import hr.bertlab.fluteassistant.fakes.FakeBookStore
import hr.bertlab.fluteassistant.fakes.FakeClock
import hr.bertlab.fluteassistant.fakes.FakeFluteTonePlayer
import hr.bertlab.fluteassistant.fakes.FakeListenRecorder
import hr.bertlab.fluteassistant.fakes.FakeLogger
import hr.bertlab.fluteassistant.fakes.FakeMetronomePlayer
import hr.bertlab.fluteassistant.fakes.FakeOutputRoute
import hr.bertlab.fluteassistant.fakes.FakeSettingsStore
import hr.bertlab.fluteassistant.fakes.FakeTunerEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import kotlin.coroutines.CoroutineContext
import kotlin.time.AbstractLongTimeSource
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.DurationUnit

/**
 * [kotlinx.coroutines.test.runTest], stopping the work of every model in [made] when the body ends, passed or failed. A held
 * key's length goes round for as long as it is held (since 2026-12-12), so its timer never ends by itself, and the test's
 * last drain of the scheduler would run it forever: a test that ended with a key down, or failed with one down, hung instead
 * of passing or failing.
 */
internal fun runTestStoppingModels(
    made: List<FluteViewModel>,
    context: CoroutineContext,
    body: suspend TestScope.() -> Unit,
): TestResult = kotlinx.coroutines.test.runTest(context) {
    try {
        body()
    } finally {
        made.forEach { it.viewModelScope.cancel() }
    }
}

/** Taps Play and waits out its count-in: when it returns the tune's first moment has just been played. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun TestScope.play(vm: FluteViewModel) {
    vm.togglePlayback()
    runCurrent()
    var waited = 0
    while (vm.state.value.playing?.stone != null) {
        advanceTimeBy(1.milliseconds)
        runCurrent()
        check(++waited < 60_000) { "Play's count-in never ended" }
    }
}

/**
 * [ms] of the test's time pass, and what was due at their end is done. A [FluteVmTestBase] test has its own `after`, which
 * moves its key clock too.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun TestScope.after(ms: Long) {
    advanceTimeBy(ms.milliseconds)
    runCurrent()
}

/**
 * A flute view model with every fake, for the tests of writing the piano (plan `2026-12-09-flute-piano-write-it.md`): the
 * key clock ([clock]) and Play's clock move with the test's own time through [after].
 */
@OptIn(ExperimentalCoroutinesApi::class)
abstract class FluteVmTestBase {

    protected val dispatcher = StandardTestDispatcher()
    protected val settings = FakeSettingsStore().apply { listenTick = false }
    protected val store = FakeBookStore()
    protected val tonePlayer = FakeFluteTonePlayer()
    protected val logger = FakeLogger()
    protected val engine = FakeTunerEngine()
    protected val inbox = TuneInbox()
    protected val clock = FakeClock(10_000L)

    /** The session recorder of every model made here: what a run started with ([FakeListenRecorder.beatStarted]). */
    protected val recorder = FakeListenRecorder()

    /** A new install, or one that was updated on this phone ([FluteFirstTuneTest]). */
    protected var neverUpdated = true

    /** The metronome's player, which Play's count-in ticks through ([FakeMetronomePlayer.started] says what it was asked). */
    protected val player = FakeMetronomePlayer()
    protected val metronome by lazy { MetronomeSettings(settings) }

    private inner class PlayClock : AbstractLongTimeSource(DurationUnit.MILLISECONDS) {
        override fun read(): Long = dispatcher.scheduler.currentTime
    }

    private val playClock = PlayClock()

    /** Every model this test made, for [runTest] to stop. */
    protected val made = mutableListOf<FluteViewModel>()

    /** The test's `runTest`, which stops every model it made when the body ends: [runTestStoppingModels]. */
    protected fun runTest(context: CoroutineContext, body: suspend TestScope.() -> Unit): TestResult =
        runTestStoppingModels(made, context, body)

    @Before
    fun setUpMain() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDownMain() = Dispatchers.resetMain()

    protected fun viewModel() = FluteViewModel(
        settings, store, metronome, tonePlayer, engine, clock, logger, recorder, inbox,
        player, FakeOutputRoute(), playClock, { neverUpdated },
    ).also { made += it }

    /** A model whose open book holds [tune], loaded. */
    protected fun TestScope.loaded(tune: Score = Score()): FluteViewModel {
        store.scores[0] = tune
        return viewModel().also { runCurrent() }
    }

    /** A file opened with the app comes to the flute: [opened], as `OpenedFile` checked it. */
    protected fun TestScope.fileComes(opened: Opened) {
        inbox.offer(opened)
        runCurrent()
    }

    /** [ms] go by, on the key clock and the test's. */
    protected fun TestScope.after(ms: Long) {
        clock.now += ms
        advanceTimeBy(ms.milliseconds)
        runCurrent()
    }
}
