// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

/**
 * The microphone permission as a screen uses it: whether it [isGranted] right now, the phone's own question
 * ([request]), and the app's page in the phone's settings ([openSettings]), the only way left once the phone will not
 * ask again. Made by [rememberMicrophonePermission]; the tuner and the flute's "Listen to me" share it, as they share
 * the [MicrophonePermissionCard].
 */
@Stable
class MicrophonePermission internal constructor(
    val isGranted: () -> Boolean,
    val request: () -> Unit,
    val openSettings: () -> Unit,
)

/**
 * The screen's [MicrophonePermission]. [onAnswer] gets the phone's answer to [MicrophonePermission.request]: whether
 * it was a yes, and after a no whether the phone would show its question again ([phoneAsksAgain]; when it would not,
 * only its settings are left). What was so when the question was asked is kept through a re-creation of the activity.
 */
@Composable
fun rememberMicrophonePermission(onAnswer: (granted: Boolean, canAskAgain: Boolean) -> Unit): MicrophonePermission {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var explainBefore by rememberSaveable { mutableStateOf(false) }
    var askedAt by rememberSaveable { mutableLongStateOf(0L) }
    fun explains() = activity?.let { ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.RECORD_AUDIO) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // Double-check the permission to guard against testing edge-cases (e.g. Robolectric auto-returning true without granting).
        val actualGranted = granted && ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val canAskAgain = explains()?.let { phoneAsksAgain(explainBefore, it, SystemClock.elapsedRealtime() - askedAt) } ?: true
        onAnswer(actualGranted, canAskAgain)
    }
    return remember(launcher, context) {
        MicrophonePermission(
            isGranted = {
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            },
            request = {
                explainBefore = explains() ?: false
                askedAt = SystemClock.elapsedRealtime()
                launcher.launch(Manifest.permission.RECORD_AUDIO)
            },
            openSettings = {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                )
            },
        )
    }
}

/**
 * A no within this long of the asking is the phone's own, given with no question on the screen. The phone answers
 * for itself in tens of milliseconds; a question has to appear, be read and be put away, which takes a second. A
 * guess between the two, not measured on a phone: too low and a slow phone's own no reads as a question put away (the
 * card's Yes then does nothing once, and the next tap, answered at once, brings Settings); too high and a question put
 * away fast brings Settings, as every one did before.
 */
internal const val UNSEEN_MS = 400L

/**
 * Whether the phone will show its question again after a no. It never says so; it says only whether it wants the app
 * to explain itself first (`shouldShowRequestPermissionRationale`), which the screen asks before the question
 * ([explainBefore]) and after the no ([explainAfter]):
 * - after the no it does: a no was given, and the phone asks again;
 * - before it did and now it does not: that no was the last (the second on Android 11 and later, "Don't ask again"
 *   before): only the phone's settings are left;
 * - neither time: the question was put away with no answer (a tap beside it, Back), which Android 11 and later count as
 *   no "no" at all, or the phone asks no more and answered by itself. The phone gives the same answers for both (which
 *   is why, until the review of 2026-11-27, a question put away brought the Settings button at once), and only the
 *   time tells them apart: a no sooner than [UNSEEN_MS] after the asking ([answeredAfterMs]) had no question to it.
 */
internal fun phoneAsksAgain(explainBefore: Boolean, explainAfter: Boolean, answeredAfterMs: Long): Boolean =
    explainAfter || (!explainBefore && answeredAfterMs >= UNSEEN_MS)
