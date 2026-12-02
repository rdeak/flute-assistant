// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Where the phone's sound goes (since 2026-11-27, Listen to me on the beat). */
interface OutputRoute {
    /** True when the app's sound goes to a Bluetooth output: its clocks are not to be trusted for when a click is heard. */
    val bluetooth: Boolean
}

/**
 * The phone's own answer, asked of its audio service each time: the outputs media is routed to, which Android 13 and
 * later tell (since the review of 2026-11-30). Before that, and when the phone names none, the connected outputs decide
 * ([bluetoothAmong]). Asked of every connected output, as it was, a watch or a car kit paired for calls was "Bluetooth"
 * though the tick came from the phone's own speaker.
 */
@Singleton
class AndroidOutputRoute @Inject constructor(@ApplicationContext private val context: Context) : OutputRoute {
    override val bluetooth: Boolean
        get() {
            val audio = context.getSystemService(AudioManager::class.java) ?: return false
            val routed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                audio.getAudioDevicesForAttributes(mediaPlaybackAttributes())
            } else {
                emptyList()
            }
            if (routed.isNotEmpty()) return routed.any { it.type in BLUETOOTH }
            @Suppress("DEPRECATION") // what replaced it, the communication device, came with Android 12; from 13 on this is the way round only
            val scoOn = audio.isBluetoothScoOn
            return bluetoothAmong(audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).map { it.type }, scoOn)
        }
}

/**
 * Whether sound is heard over Bluetooth when all that is known is which outputs are [connected] (their types): one of
 * them is a Bluetooth output, a headset for calls (SCO) counting only while its link carries sound ([scoOn]): paired
 * and idle, a watch or a car kit plays nothing of the app's.
 */
internal fun bluetoothAmong(connected: List<Int>, scoOn: Boolean): Boolean =
    connected.any { it in BLUETOOTH && (it != AudioDeviceInfo.TYPE_BLUETOOTH_SCO || scoOn) }

/** The Bluetooth outputs the phone's Android knows: hearing aids came with Android 9, LE audio with 12, its broadcast with 13. */
private val BLUETOOTH: Set<Int> = buildSet {
    add(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)
    add(AudioDeviceInfo.TYPE_BLUETOOTH_SCO)
    // A hearing aid streams over Bluetooth too (the final review's nit), since Android 9.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) add(AudioDeviceInfo.TYPE_HEARING_AID)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        add(AudioDeviceInfo.TYPE_BLE_HEADSET)
        add(AudioDeviceInfo.TYPE_BLE_SPEAKER)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(AudioDeviceInfo.TYPE_BLE_BROADCAST)
}
