// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import android.accessibilityservice.AccessibilityServiceInfo
import android.view.View
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.flute.Refusal
import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.ui.metronome.MetronomeUiState
import hr.bertlab.fluteassistant.ui.common.LocalSideways
import hr.bertlab.fluteassistant.ui.common.SAY_ANEW_MS
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/**
 * What a screen reader is told of the flute's lines that come as news (plan, Task 7 and call 15), read from the events
 * themselves, as `AnnouncedLineEventsTest` reads them: a line that comes is a new node, of which Compose tells nothing by
 * itself, so a refused file's line is said on arrival: the first screen's words row, in the knob's and the tab's place
 * (upright since 2026-12-11, on its side since stage 5 of the redesign, where `RefusalLine` said it until then). (The ended run's words were such a line from stage 3 until 2026-12-11; they
 * are the running line's again, a change to a line already known: `FluteScreenTest`.)
 */
@RunWith(AndroidJUnit4::class)
class FluteLinesEventsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    /** An event as sent: its type, what changed and the words it carries. */
    private data class Sent(val type: Int, val changes: Int, val words: String?)

    private val sent = mutableListOf<Sent>()
    private var firstScreen by mutableStateOf<FluteUiState?>(null)
    private var sideways by mutableStateOf(false)

    private fun show() {
        compose.activityRule.scenario.onActivity { activity ->
            shadowOf(activity.getSystemService(AccessibilityManager::class.java)).apply {
                setEnabled(true)
                setTouchExplorationEnabled(true)
                setEnabledAccessibilityServiceList(listOf(AccessibilityServiceInfo()))
            }
            val recorder = object : FrameLayout(activity) {
                override fun requestSendAccessibilityEvent(child: View, event: AccessibilityEvent): Boolean {
                    sent += Sent(event.eventType, event.contentChangeTypes, event.contentDescription?.toString())
                    return true
                }
            }
            recorder.addView(
                ComposeView(activity).apply {
                    setContent {
                        firstScreen?.let {
                            CompositionLocalProvider(LocalSideways provides sideways) { FluteContent(it, MetronomeUiState(), FluteActions()) }
                        }
                    }
                },
            )
            activity.setContentView(recorder)
        }
        compose.waitForIdle()
    }

    private fun pass(millis: Long) {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(millis)
        compose.waitForIdle()
    }

    /** Whether a screen reader was told [words]: a change of description carrying them. */
    private fun told(words: String) = sent.any {
        it.type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
            it.changes and AccessibilityEvent.CONTENT_CHANGE_TYPE_CONTENT_DESCRIPTION != 0 &&
            it.words == words
    }

    @Test
    fun the_first_screens_words_say_get_ready_when_a_run_starts_where_the_knob_stood() {
        firstScreen = FluteUiState(score = score(listOf(note(67, HoldLength.QUARTER))))
        show()
        pass(500)
        firstScreen = firstScreen!!.copy(playing = Playing(0, stone = 0), beatLead = 4)
        pass(SAY_ANEW_MS + 300)
        assertTrue("told \"Get ready: G4\" as the run came: $sent", told("Get ready: G4"))
    }

    /** A refusal's words, a button to a screen reader, become the run's as a run starts: "Get ready" is said (the review of 2026-12-11). */
    @Test
    fun the_first_screens_words_say_get_ready_when_a_run_takes_a_refusals_place() {
        firstScreen = FluteUiState(score = score(listOf(note(67, HoldLength.QUARTER))), refused = Refusal.TOO_LONG)
        show()
        pass(SAY_ANEW_MS + 300)
        firstScreen = firstScreen!!.copy(playing = Playing(0, stone = 0), beatLead = 4)
        pass(SAY_ANEW_MS + 300)
        assertTrue("told \"Get ready: G4\" in the refusal's place: $sent", told("Get ready: G4"))
    }

    /**
     * A turn of the phone in a run moves the words row and never makes it anew, so a screen reader is not told "Get ready"
     * a second time (the stage 5 review: the row and the page were two call sites, upright and on its side, and a turn
     * composed them again, the line said on arrival once more).
     */
    @Test
    fun a_turn_in_a_run_does_not_say_the_words_again() {
        firstScreen = FluteUiState(score = score(listOf(note(67, HoldLength.QUARTER))), playing = Playing(0, stone = 0), beatLead = 4)
        show()
        pass(SAY_ANEW_MS + 300)
        assertTrue("told \"Get ready: G4\" as the run's screen came: $sent", told("Get ready: G4"))
        sent.clear()
        sideways = true
        pass(SAY_ANEW_MS + 300)
        assertFalse("a turn onto its side told the words again: $sent", told("Get ready: G4"))
        sideways = false
        pass(SAY_ANEW_MS + 300)
        assertFalse("a turn back upright told the words again: $sent", told("Get ready: G4"))
    }

    @Test
    fun the_first_screens_words_say_a_refusal_when_it_comes() {
        firstScreen = FluteUiState(score = score(listOf(note(67, HoldLength.QUARTER))))
        show()
        pass(500)
        firstScreen = firstScreen!!.copy(refused = Refusal.TOO_LONG)
        pass(SAY_ANEW_MS + 300)
        assertTrue("told \"This tune is too long\" as it came: $sent", told("This tune is too long"))
    }
}
