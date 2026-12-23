// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.tuner

import android.Manifest
import android.provider.Settings
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.tour.TourStop
import hr.bertlab.fluteassistant.domain.tuner.TunerMode
import hr.bertlab.fluteassistant.ui.AppTab
import hr.bertlab.fluteassistant.ui.TourTestBase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** The robot's tour of the tuner: the window and the Tune pill, only shown; or the microphone card, whose tap is the real one. */
@RunWith(AndroidJUnit4::class)
class TunerTourTest : TourTestBase() {

    @Test
    fun `the window and the Tune pill are shown and nothing changes`() {
        allowMicrophone()
        openApp(AppTab.TUNER)
        val window = placeOf(compose.onNodeWithContentDescription(word(R.string.pitch_listening)))
        val word = placeOf(compose.onNodeWithText(word(R.string.mode_target)))
        tapRobot()
        assertStop(TourStop.NAME_NOTE)
        assertLit(window)
        tapLight()
        assertStop(TourStop.IN_TUNE)
        assertLit(word)
        tapLight()
        assertStop(null)
        assertEquals(TunerMode.IDENTIFY, tuner.state.value.mode)
    }

    @Test
    fun `in Tune mode the tap plays no note`() {
        allowMicrophone()
        settings.tunerMode = TunerMode.TARGET
        openApp(AppTab.TUNER)
        tapRobot()
        tapLight()
        assertStop(TourStop.IN_TUNE)
        assertEquals(0, reference.played.size)
    }

    @Test
    fun `an open guide closes first`() {
        allowMicrophone()
        openApp(AppTab.TUNER)
        does { tuner.openGuide(GuideCard.entries.first()) }
        tapRobot()
        assertNull(tuner.state.value.guideCard)
        assertStop(TourStop.NAME_NOTE)
        tapLight()
        assertStop(TourStop.IN_TUNE)
    }

    @Test
    fun `without the microphone the card's Yes is lit and asks the phone`() {
        openApp(AppTab.TUNER)
        does { tuner.onPermissionAnswer(granted = false, canAskAgain = true) }
        asked.clear() // the tab asks once by itself
        val yes = placeOf(compose.onNodeWithText(word(R.string.allow_microphone)))
        tapRobot()
        assertStop(TourStop.LET_ME_HEAR)
        assertLit(yes)
        tapLight()
        assertStop(null)
        assertEquals(listOf<Any?>(Manifest.permission.RECORD_AUDIO), asked)
    }

    @Test
    fun `a screen reader's press on Yes asks the phone too`() {
        openApp(AppTab.TUNER)
        does { tuner.onPermissionAnswer(granted = false, canAskAgain = true) }
        asked.clear()
        tapRobot()
        pressLight()
        assertStop(null)
        assertEquals(1, asked.size)
    }

    /** Allowed in the phone's own settings while the app was away: the card is gone, and the light had nothing to stand on. */
    @Test
    fun `the microphone allowed meanwhile ends the card's tour`() {
        openApp(AppTab.TUNER)
        tapRobot()
        assertStop(TourStop.LET_ME_HEAR)
        allowMicrophone()
        does { tuner.onPermissionResult(true) }
        assertStop(null)
    }

    @Test
    fun `once the phone will not ask again Settings is lit and opens`() {
        openApp(AppTab.TUNER)
        does { tuner.onPermissionAnswer(granted = false, canAskAgain = false) }
        val word = placeOf(compose.onNodeWithText(word(R.string.open_settings)))
        tapRobot()
        assertStop(TourStop.LET_ME_HEAR)
        assertLit(word)
        tapLight()
        assertStop(null)
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, shadowOf(compose.activity).nextStartedActivity?.action)
    }
}
