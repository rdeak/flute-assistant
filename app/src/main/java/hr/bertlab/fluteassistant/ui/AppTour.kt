// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui

import androidx.compose.runtime.Stable
import hr.bertlab.fluteassistant.domain.tour.TourKind
import hr.bertlab.fluteassistant.domain.tour.TourStop
import hr.bertlab.fluteassistant.ui.fingers.FingersViewModel
import hr.bertlab.fluteassistant.ui.flute.FluteViewModel
import hr.bertlab.fluteassistant.ui.flute.actForTour
import hr.bertlab.fluteassistant.ui.flute.helpKind
import hr.bertlab.fluteassistant.ui.flute.helpWithout
import hr.bertlab.fluteassistant.ui.metronome.MetronomeViewModel
import hr.bertlab.fluteassistant.ui.metronome.actForTour
import hr.bertlab.fluteassistant.ui.notes.NotesViewModel
import hr.bertlab.fluteassistant.ui.notes.readyForTour
import hr.bertlab.fluteassistant.ui.tour.TourExit
import hr.bertlab.fluteassistant.ui.tour.TourViewModel
import hr.bertlab.fluteassistant.ui.tuner.GuideExit
import hr.bertlab.fluteassistant.ui.tuner.TunerViewModel

/**
 * The tour ([tour]) and the tabs it is played on, joined (since 2026-12-23): `ui/tour` knows no tab and a tab knows only its own
 * stops. Every way a tour moves goes through here, so a tab's own things are back before the next frame is drawn: once the tour
 * is over, and already at its last stop, the robot's, which lights no tab.
 */
@Stable
internal class AppTour(
    private val tour: TourViewModel,
    private val flute: FluteViewModel,
    private val metronome: MetronomeViewModel,
    private val tuner: TunerViewModel,
    private val notes: NotesViewModel,
    private val fingers: FingersViewModel,
) {

    /** The first tour of a new install, on Tunes. */
    fun beginFirst() = begin(TourKind.TUNES, first = true)

    /** The robot was tapped with [tab] open: its tour, the tab first brought to where the tour is of (a guide or a picker closed, a sound stopped); with a view of Tunes open, that view's help. */
    fun begin(tab: AppTab) {
        if (tour.tour.value != null) return
        begin(
            when (tab) {
                AppTab.FLUTE -> flute.state.value.helpKind()
                AppTab.METRONOME -> TourKind.METRONOME
                AppTab.TUNER -> {
                    tuner.closeGuide(GuideExit.CLOSE)
                    if (tuner.state.value.mic.granted) TourKind.TUNER else TourKind.MIC_CARD
                }
                AppTab.NOTES -> notes.readyForTour()
                AppTab.FINGERS -> {
                    fingers.leave()
                    TourKind.FINGERS
                }
            },
            first = false,
        )
    }

    private fun begin(kind: TourKind, first: Boolean) {
        if (tour.tour.value != null) return
        when (kind) {
            TourKind.TUNES -> if (!flute.beginTour(first)) return
            TourKind.METRONOME -> metronome.beginTour()
            else -> if (kind.ofView) flute.beginHelp(kind)
        }
        tour.start(kind, first, flute.state.value.helpWithout(kind))
    }

    /**
     * [stop] is done. The part it played is cleared here and not by the stop that saw it end: put away or left, the tune stops too,
     * and the part is then the next Play's, or the child's own come back.
     */
    fun done(stop: TourStop) {
        if (stop == TourStop.PART && tour.tour.value?.stop == stop) flute.clearTourPart()
        step { tour.done(stop) }
    }

    /** A tap the layer took itself, or a screen reader's press of the lit part. */
    fun act(stop: TourStop) {
        when {
            stop.shownOnly -> done(stop)
            stop in TourKind.METRONOME.stops -> metronome.actForTour(stop, ::done)
            stop == TourStop.LETTERS -> {
                fingers.tapLetter(READER_LETTER)
                done(stop)
            }
            else -> flute.actForTour(stop, ::done)
        }
    }

    fun quickTap() {
        tour.quickTap()
        if (tour.tour.value?.choosesItself == true) act(TourStop.CHOOSE)
    }

    fun close(exit: TourExit) = step { tour.close(exit.name.lowercase()) }

    fun fileCame() = step(again = false) { tour.leave("file") }

    /** The app was put away: what a view's help made wait does not go on by itself. */
    fun interrupted() = step(again = false) { tour.interrupted() }

    /** [again]: with a view's help over, what it made wait goes on ([FluteViewModel.endHelp]). */
    private fun step(again: Boolean = true, move: () -> Unit) {
        move()
        val stop = tour.tour.value?.stop
        if (stop == null || stop == TourStop.HELP) {
            flute.endTour()
            flute.endHelp(again)
            metronome.endTour()
        }
    }

    private companion object {
        /** The letter a screen reader's press on the Fingers tab's keys chooses: G. */
        const val READER_LETTER = 4
    }
}
