// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio

import android.app.Application
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.collect.ImmutableList
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.AudioDeviceInfoBuilder

/**
 * Whether the app's sound is heard over Bluetooth (the review of 2026-11-30): the output it goes to, not any output
 * that is connected. A watch or a car kit paired for calls plays no tick, and with one beside the phone Listen to me's
 * clocks were set aside for every click. On the JVM only: Robolectric's audio service is told what is connected and
 * where media goes.
 */
@RunWith(AndroidJUnit4::class)
class OutputRouteTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val audio = shadowOf(context.getSystemService(AudioManager::class.java))
    private val route = AndroidOutputRoute(context)

    private fun device(type: Int): AudioDeviceInfo = AudioDeviceInfoBuilder.newBuilder().setType(type).build()

    private fun connected(vararg types: Int) = audio.setOutputDevices(types.map(::device))

    private fun mediaGoesTo(vararg types: Int) =
        audio.setAudioDevicesForAttributes(mediaPlaybackAttributes(), ImmutableList.copyOf(types.map(::device)))

    @Test
    fun `a watch paired for calls leaves the phone's own speaker the phone's`() {
        connected(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_BLUETOOTH_SCO)
        mediaGoesTo(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)
        assertFalse(route.bluetooth)
    }

    @Test
    fun `headphones connected that the sound does not go to are not the route`() {
        connected(AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)
        mediaGoesTo(AudioDeviceInfo.TYPE_WIRED_HEADPHONES)
        assertFalse(route.bluetooth)
    }

    @Test
    fun `sound that goes to a Bluetooth output is on Bluetooth`() {
        for (type in listOf(
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_HEARING_AID,
            AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER, AudioDeviceInfo.TYPE_BLE_BROADCAST,
        )) {
            connected(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, type)
            mediaGoesTo(type)
            assertTrue("type $type", route.bluetooth)
        }
    }

    /** The phone says nothing of where the sound goes (before Android 13 it cannot be asked): what is connected decides. */
    @Test
    fun `with no route told the connected outputs decide`() {
        connected(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)
        assertTrue(route.bluetooth)
        connected(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_WIRED_HEADSET)
        assertFalse(route.bluetooth)
    }

    /** Of the connected outputs a headset for calls (SCO) plays the app's sound only while its link is up. */
    @Test
    fun `of the connected outputs a headset for calls counts only while its link carries sound`() {
        val withWatch = listOf(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_BLUETOOTH_SCO)
        assertFalse(bluetoothAmong(withWatch, scoOn = false))
        assertTrue(bluetoothAmong(withWatch, scoOn = true))
        assertTrue(bluetoothAmong(listOf(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_BLUETOOTH_A2DP), scoOn = false))
        assertTrue(bluetoothAmong(listOf(AudioDeviceInfo.TYPE_HEARING_AID), scoOn = false))
        assertFalse(bluetoothAmong(listOf(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_WIRED_HEADSET), scoOn = true))
    }
}
