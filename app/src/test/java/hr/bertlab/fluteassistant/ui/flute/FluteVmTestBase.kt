// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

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
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import kotlin.time.AbstractLongTimeSource
import kotlin.time.DurationUnit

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
    protected val metronome by lazy { MetronomeSettings(settings) }

    private inner class PlayClock : AbstractLongTimeSource(DurationUnit.MILLISECONDS) {
        override fun read(): Long = dispatcher.scheduler.currentTime
    }

    private val playClock = PlayClock()

    @Before
    fun setUpMain() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDownMain() = Dispatchers.resetMain()

    protected fun viewModel() = FluteViewModel(
        settings, store, metronome, tonePlayer, engine, clock, logger, FakeListenRecorder(), inbox,
        FakeMetronomePlayer(), FakeOutputRoute(), playClock,
    )

    /** A model whose open book holds [tune], loaded. */
    protected fun TestScope.loaded(tune: Score = Score()): FluteViewModel {
        store.scores[0] = tune
        return viewModel().also { runCurrent() }
    }

    /** [ms] go by, on the key clock and the test's. */
    protected fun TestScope.after(ms: Long) {
        clock.now += ms
        advanceTimeBy(ms)
        runCurrent()
    }
}
