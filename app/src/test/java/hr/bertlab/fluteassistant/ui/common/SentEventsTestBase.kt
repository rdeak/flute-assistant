// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import android.accessibilityservice.AccessibilityServiceInfo
import android.view.View
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import org.junit.Rule
import org.robolectric.Shadows.shadowOf

/**
 * A test of what Compose tells a screen reader, read from the events themselves: the tree tests see the words a node holds,
 * never whether their coming was told. A screen reader is on (the shadow of the accessibility manager) and what is shown
 * ([showRecording]) stands in a view that keeps every event Compose sends up ([sent]).
 */
abstract class SentEventsTestBase {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    /** An event as sent: its type, what changed, the description it carries and its text. */
    protected data class Sent(val type: Int, val changes: Int, val description: String?, val text: List<String>)

    protected val sent = mutableListOf<Sent>()

    /** Shows [content] with the screen reader on and every event it sends kept. */
    @Suppress("UsePropertyAccessSyntax") // the shadow's getters are protected
    protected fun showRecording(content: @Composable () -> Unit) {
        compose.activityRule.scenario.onActivity { activity ->
            shadowOf(activity.getSystemService(AccessibilityManager::class.java)).apply {
                setEnabled(true)
                setTouchExplorationEnabled(true)
                setEnabledAccessibilityServiceList(listOf(AccessibilityServiceInfo()))
            }
            val recorder = object : FrameLayout(activity) {
                override fun requestSendAccessibilityEvent(child: View, event: AccessibilityEvent): Boolean {
                    sent += Sent(event.eventType, event.contentChangeTypes, event.contentDescription?.toString(), event.text.map { it.toString() })
                    return true
                }
            }
            recorder.addView(ComposeView(activity).apply { setContent(content) })
            activity.setContentView(recorder)
        }
        compose.waitForIdle()
    }

    /** [millis] pass, for a line's own waits and for Compose's sending, which is at most every 100 ms. */
    protected fun pass(millis: Long) {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(millis)
        compose.waitForIdle()
    }

    /** Whether a screen reader was told [words]: a change of description carrying them. */
    protected fun told(words: String) = sent.any {
        it.type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
            it.changes and AccessibilityEvent.CONTENT_CHANGE_TYPE_CONTENT_DESCRIPTION != 0 &&
            it.description == words
    }
}
