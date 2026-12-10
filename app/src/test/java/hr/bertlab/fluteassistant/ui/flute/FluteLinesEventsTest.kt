// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import android.accessibilityservice.AccessibilityServiceInfo
import android.view.View
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.flute.Often
import hr.bertlab.fluteassistant.domain.flute.Refusal
import hr.bertlab.fluteassistant.ui.common.SAY_ANEW_MS
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/**
 * What a screen reader is told of the flute's lines that come as news (plan, Task 7 and call 15), read from the events
 * themselves, as `AnnouncedLineEventsTest` reads them: a line that comes is a new node, of which Compose tells nothing by
 * itself, so a refused file's line ([RefusalLine]) and, since stage 3, the ended run's ([EndedLine]) are said on arrival.
 */
@RunWith(AndroidJUnit4::class)
class FluteLinesEventsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    /** An event as sent: its type, what changed and the words it carries. */
    private data class Sent(val type: Int, val changes: Int, val words: String?)

    private val sent = mutableListOf<Sent>()
    private var refused by mutableStateOf<Refusal?>(null)
    private var ended by mutableStateOf<Often?>(null)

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
                        refused?.let { RefusalLine(it) }
                        ended?.let { EndedLine(it) }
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
    fun a_refusals_line_is_said_when_it_comes() {
        show()
        pass(500)
        refused = Refusal.TOO_LONG
        pass(SAY_ANEW_MS + 300)
        assertTrue("told \"This tune is too long\" as it came: $sent", told("This tune is too long"))
    }

    /** Stage 3: the ended run's line stands under the tab, a line of its own that comes, so it is said as it comes. */
    @Test
    fun the_ended_line_is_said_when_it_comes() {
        show()
        pass(500)
        ended = Often.LATE
        pass(SAY_ANEW_MS + 300)
        assertTrue("told \"Often late. Try a slower speed\" as it came: $sent", told("Often late. Try a slower speed"))
    }
}
