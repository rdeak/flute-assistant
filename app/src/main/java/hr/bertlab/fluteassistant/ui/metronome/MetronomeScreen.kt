// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.metronome

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.tour.TourStop
import hr.bertlab.fluteassistant.ui.common.AppIcons
import hr.bertlab.fluteassistant.ui.common.BigActionButton
import hr.bertlab.fluteassistant.ui.common.LocalSideways
import hr.bertlab.fluteassistant.ui.common.TourTarget
import hr.bertlab.fluteassistant.ui.common.tourTarget
import hr.bertlab.fluteassistant.ui.theme.ActionGo
import hr.bertlab.fluteassistant.ui.theme.ActionStop

/** Stateful entry point: wires the ViewModel to the stateless [MetronomeContent]. */
@Composable
fun MetronomeScreen(
    state: MetronomeUiState,
    viewModel: MetronomeViewModel,
    modifier: Modifier = Modifier,
    tourStop: TourStop? = null,
    onTourDone: (TourStop) -> Unit = {},
) {
    // Android 13+ only shows the background-playback notification with permission. Ask once,
    // on the first start, when the notification becomes relevant; playback works either way.
    // The view model remembers that it was asked: what the tab itself saves goes when another tab opens.
    val context = LocalContext.current
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(state.isPlaying) {
        // Not from inside the tour: the child's own first Play asks (since 2026-12-23).
        if (state.isPlaying && tourStop == null && needsNotificationPermission(context) && viewModel.asksForNotifications()) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // At a stop of the tour the tab does that stop's one thing alone (`MetronomeTour.kt`).
    if (tourStop != null) MetronomeTourSteps(tourStop, viewModel, onTourDone)
    MetronomeContent(
        state = state,
        onTogglePlayback = {
            when (tourStop) {
                null -> viewModel.togglePlayback()
                TourStop.BEAT -> viewModel.playForTour(onTourDone)
                else -> Unit
            }
        },
        onBpmChange = { if (tourStop == null || tourStop == TourStop.SPEED) viewModel.setBpm(it) },
        onTimeSignatureChange = { if (tourStop == null) viewModel.setTimeSignature(it) },
        modifier = modifier,
        tourStop = tourStop,
    )
}

/**
 * The whole metronome: the [MetronomeStage] (beat bubbles and tempo ring), then the big play
 * button. Nothing else: a child should never have to read. Loudness is left to the phone's
 * volume buttons. The column closes the tempo wheel on a touch anywhere, Play included. On a phone
 * on its side it is [MetronomeSideways] instead, with the same wheel and the same callbacks.
 */
@Composable
fun MetronomeContent(
    state: MetronomeUiState,
    onTogglePlayback: () -> Unit,
    onBpmChange: (Int) -> Unit,
    onTimeSignatureChange: (TimeSignature) -> Unit,
    modifier: Modifier = Modifier,
    tourStop: TourStop? = null,
) {
    val wheel = rememberTempoWheelState()
    // Each stop of the tour, and the tab after it, begins with the ring and not the wheel.
    LaunchedEffect(tourStop) { wheel.editing = false }
    // The phone's Back closes an open wheel, as a touch outside it does; otherwise it is the phone's.
    BackHandler(enabled = wheel.editing) { wheel.editing = false }

    if (LocalSideways.current) {
        MetronomeSideways(
            state = state,
            wheel = wheel,
            onTogglePlayback = onTogglePlayback,
            onBpmChange = onBpmChange,
            onTimeSignatureChange = onTimeSignatureChange,
            modifier = modifier.closesTempoWheel(wheel),
        )
        return
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        MetronomeStageColumn(state, wheel, tabHeight = maxHeight, onBpmChange, onTimeSignatureChange) {
            BigActionButton(
                icon = if (state.isPlaying) AppIcons.Stop else AppIcons.Play,
                text = stringResource(if (state.isPlaying) R.string.stop else R.string.play),
                color = if (state.isPlaying) ActionStop else ActionGo,
                onClick = onTogglePlayback,
                modifier = Modifier.padding(bottom = 8.dp).tourTarget(TourTarget.METRONOME_PLAY),
            )
        }
    }
}

private fun needsNotificationPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED
