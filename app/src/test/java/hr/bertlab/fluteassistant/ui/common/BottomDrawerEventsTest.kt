// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import android.accessibilityservice.AccessibilityServiceInfo
import android.view.View
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/**
 * What Compose tells a screen reader as a [BottomDrawer] opens, read from the events themselves, as
 * `AnnouncedLineEventsTest` reads a line's: the tree holds the drawer's title, and this checks that its coming is told
 * (the final review of stage 2, m6: the drawer said nothing as it opened; the user's yes to a spoken name, 2026-12-10).
 */
@RunWith(AndroidJUnit4::class)
class BottomDrawerEventsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    /** An event as sent: its type, what changed and the words it carries. */
    private data class Sent(val type: Int, val changes: Int, val words: List<String>)

    private val sent = mutableListOf<Sent>()
    private var open by mutableStateOf(false)

    private fun show() {
        compose.activityRule.scenario.onActivity { activity ->
            shadowOf(activity.getSystemService(AccessibilityManager::class.java)).apply {
                setEnabled(true)
                setTouchExplorationEnabled(true)
                setEnabledAccessibilityServiceList(listOf(AccessibilityServiceInfo()))
            }
            val recorder = object : FrameLayout(activity) {
                override fun requestSendAccessibilityEvent(child: View, event: AccessibilityEvent): Boolean {
                    sent += Sent(event.eventType, event.contentChangeTypes, event.text.map { it.toString() })
                    return true
                }
            }
            recorder.addView(
                ComposeView(activity).apply {
                    setContent {
                        Box(Modifier.fillMaxSize()) {
                            Text("The screen under it")
                            if (open) BottomDrawer(title = TITLE, onDismiss = { open = false }) { Text("Six tiles") }
                        }
                    }
                },
            )
            activity.setContentView(recorder)
        }
        compose.waitForIdle()
    }

    /** [millis] pass for Compose's sending, which is at most every 100 ms. */
    private fun pass(millis: Long) {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(millis)
        compose.waitForIdle()
    }

    private fun told(change: Int) = sent.any {
        it.type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && it.changes and change != 0 && TITLE in it.words
    }

    @Test
    fun `a screen reader is told the drawer's title as it opens`() {
        show()
        pass(500)
        assertTrue("nothing is told before it opens: $sent", !told(AccessibilityEvent.CONTENT_CHANGE_TYPE_PANE_APPEARED))
        open = true
        pass(500)
        assertTrue("the drawer's coming, with its title: $sent", told(AccessibilityEvent.CONTENT_CHANGE_TYPE_PANE_APPEARED))
    }

    private companion object {
        const val TITLE = "Books"
    }
}
