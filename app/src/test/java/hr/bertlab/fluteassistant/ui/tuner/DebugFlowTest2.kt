package hr.bertlab.fluteassistant.ui.tuner

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.fakes.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import kotlinx.coroutines.flow.onEach

@RunWith(AndroidJUnit4::class)
class DebugFlowTest2 {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun testFlow() {
        val engine = FakeTunerEngine()
        val viewModel = TunerViewModel(engine, FakeSettingsStore(), FakeReferenceTonePlayer(), FakeLogger())
        
        compose.setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            println("UI STATE MIC GRANTED: " + state.mic.granted)
            TunerScreen(state = state, viewModel = viewModel)
        }
        compose.waitForIdle()
        
        println("SUBSCRIPTIONS: " + engine.subscriptions)
    }
}
