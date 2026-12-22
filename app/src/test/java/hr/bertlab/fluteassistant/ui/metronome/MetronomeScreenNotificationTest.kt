// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.metronome

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.settings.MetronomeSettings
import hr.bertlab.fluteassistant.fakes.FakeBackgroundPlayback
import hr.bertlab.fluteassistant.fakes.FakeMetronomePlayer
import hr.bertlab.fluteassistant.fakes.FakeSettingsStore
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The stateful [MetronomeScreen] and the phone's question about notifications (Android 13 and later): asked on the
 * first start, and not again by a tab that was left and opened again. JVM only: it needs the fakes, which the
 * instrumented build does not see.
 */
@RunWith(AndroidJUnit4::class)
class MetronomeScreenNotificationTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val viewModel = MetronomeViewModel(FakeMetronomePlayer(), MetronomeSettings(FakeSettingsStore()), FakeBackgroundPlayback())

    /** How often the screen asked the phone for a permission: the registry only counts, and no answer comes. */
    private var asked = 0
    private val phone = object : ActivityResultRegistryOwner {
        override val activityResultRegistry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
                asked++
            }
        }
    }

    private var tabOpen by mutableStateOf(true)

    private fun openApp() {
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides phone) {
                if (tabOpen) {
                    val state by viewModel.state.collectAsStateWithLifecycle()
                    MetronomeScreen(state = state, viewModel = viewModel)
                }
            }
        }
        compose.waitForIdle()
    }

    private fun toggle() {
        compose.runOnUiThread { viewModel.togglePlayback() }
        compose.waitForIdle()
    }

    @Test
    fun `the first start asks the phone about notifications`() {
        openApp()
        assertEquals(0, asked)
        toggle()
        assertEquals(1, asked)
    }

    /** The tab's own saved state goes when another tab is opened (the review of 2026-12-22): the question came again. */
    @Test
    fun `a tab left and opened again while ticking does not ask again`() {
        openApp()
        toggle()
        tabOpen = false
        compose.waitForIdle()
        tabOpen = true
        compose.waitForIdle()
        assertEquals(1, asked)
    }

    @Test
    fun `a start after a visit to another tab does not ask again`() {
        openApp()
        toggle()
        toggle()
        tabOpen = false
        compose.waitForIdle()
        tabOpen = true
        compose.waitForIdle()
        toggle()
        assertEquals(1, asked)
    }
}
