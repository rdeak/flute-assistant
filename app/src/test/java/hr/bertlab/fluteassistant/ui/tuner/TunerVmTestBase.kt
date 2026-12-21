// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.tuner

import hr.bertlab.fluteassistant.domain.listen.ListenRules
import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.fakes.FakeLogger
import hr.bertlab.fluteassistant.fakes.FakeReferenceTonePlayer
import hr.bertlab.fluteassistant.fakes.FakeSettingsStore
import hr.bertlab.fluteassistant.fakes.FakeTunerEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Before

/**
 * A tuner view model's fakes and the frames its microphone hears, for the tests of what it shows ([TunerViewModelTest])
 * and of what it writes to the log ([TunerViewModelLoggingTest]).
 */
@OptIn(ExperimentalCoroutinesApi::class)
abstract class TunerVmTestBase {

    protected val dispatcher = StandardTestDispatcher()
    protected val engine = FakeTunerEngine()
    protected val settings = FakeSettingsStore()
    protected val tonePlayer = FakeReferenceTonePlayer()
    protected val logger = FakeLogger()

    protected var micJob: kotlinx.coroutines.Job? = null

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() {
        micJob?.cancel()
        Dispatchers.resetMain()
    }

    protected fun pitched(freq: Double, probability: Double = 0.97) = PitchFrame(freq, probability, level = 0.4f)

    /** A held note: enough agreeing frames for the tuner to trust it. */
    protected fun steady(freq: Double) = repeat(ListenRules.LOCK_FRAMES) { engine.frames.tryEmit(pitched(freq)) }

    protected fun simulateUiVisible(vm: TunerViewModel) {
        if (micJob?.isActive == true) {
            micJob?.cancel()
            dispatcher.scheduler.runCurrent()
        }
        micJob = kotlinx.coroutines.CoroutineScope(dispatcher).launch { vm.activeMicFlow.collect {} }
    }

    protected fun simulateUiHidden() {
        micJob?.cancel()
        micJob = null
        dispatcher.scheduler.runCurrent()
    }

    /** A model that may listen, listening. */
    protected fun listeningViewModel(): TunerViewModel = TunerViewModel(engine, settings, tonePlayer, logger).apply {
        onPermissionResult(true)
        simulateUiVisible(this)
    }
}
