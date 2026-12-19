// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui

import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.view.WindowCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.flute.Listening
import hr.bertlab.fluteassistant.domain.flute.StepMark
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.notes.HoldLine
import hr.bertlab.fluteassistant.domain.notes.HoldPhase
import hr.bertlab.fluteassistant.domain.notes.HoldState
import hr.bertlab.fluteassistant.domain.notes.NotesGame
import hr.bertlab.fluteassistant.domain.notes.NotesRound
import hr.bertlab.fluteassistant.domain.notes.StaffNotes
import hr.bertlab.fluteassistant.domain.perform.Place
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.domain.tuner.NoteMath
import hr.bertlab.fluteassistant.domain.tuner.TunerMode
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.SystemBarsFollowTheme
import hr.bertlab.fluteassistant.ui.flute.FluteActions
import hr.bertlab.fluteassistant.ui.flute.FluteContent
import hr.bertlab.fluteassistant.ui.flute.FluteUiState
import hr.bertlab.fluteassistant.ui.metronome.MetronomeUiState
import hr.bertlab.fluteassistant.ui.notes.HoldUiState
import hr.bertlab.fluteassistant.ui.notes.NotesActions
import hr.bertlab.fluteassistant.ui.notes.NotesContent
import hr.bertlab.fluteassistant.ui.notes.scalesUiState
import hr.bertlab.fluteassistant.ui.theme.FluteAssistantTheme
import hr.bertlab.fluteassistant.ui.tuner.GuideCard
import hr.bertlab.fluteassistant.ui.tuner.TunerActions
import hr.bertlab.fluteassistant.ui.tuner.TunerContent
import hr.bertlab.fluteassistant.ui.tuner.listening
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale
import kotlin.math.pow

/**
 * The website guide's pictures of the views that need a flute's sound, which the emulator has none of (since
 * 2026-11-30; `site/README.md`, "The guide's pictures"): Listen to me's signs, the tuner hearing a note, the guide to
 * tuning, Hold's balloon and, since 2026-12-18, a Scales round. Each test shows the app's own frame and tab in a state a child's playing gives, says
 * "ready" in the log and holds the screen while `draw.sh` beside it takes the phone's screenshot. Not part of the
 * app's tests: `draw.sh` copies it into `app/src/androidTest/.../ui/` for its run and removes it after. When a view
 * here changes, change its state below, run `draw.sh` and read the card in `site/src/i18n/guide/` beside the picture.
 */
@RunWith(AndroidJUnit4::class)
class GuideShots {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun hold(name: String, locale: Locale, tab: AppTab, content: @Composable () -> Unit) {
        compose.setContent {
            LocaleProvider(locale) {
                FluteAssistantTheme(darkTheme = false) {
                    SystemBarsFollowTheme(dark = false)
                    MainFrame(
                        sideways = false,
                        snackbarHostState = remember { SnackbarHostState() },
                        titleBar = { TitleBar(tab = tab, dark = false, onDarkChange = {}) },
                        tabBar = { TabBar(selected = tab, onSelect = {}, drumBeating = false, beatPulse = 0L) },
                        rail = {},
                        tab = content,
                    )
                }
            }
        }
        compose.waitForIdle()
        // Dark icons in the status bar, as the app's own activity has by day.
        compose.runOnUiThread {
            val window = compose.activity.window
            WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = true
        }
        compose.waitForIdle()
        Log.i("GuideShots", "ready $name")
        Thread.sleep(HOLD_MS)
    }

    /** A run near its end: two signs among the stars, the line of the last sign, the animal on the last note. */
    private fun listen(name: String, locale: Locale) {
        val tune = listOf(n(60, 4), n(60, 4), n(67, 4), n(67, 4), n(69, 4), n(69, 4), n(67, 8))
        val state = FluteUiState(
            score = score(tune, tempo = 120),
            listening = Listening(index = 6, remark = StepMark.HIGH),
            beatPlace = Place(6, Duration.ZERO, stone = null),
            beatLead = 4,
            marks = mapOf(
                0 to StepMark.FIRST_TRY, 1 to StepMark.FIRST_TRY, 2 to StepMark.LATE,
                3 to StepMark.FIRST_TRY, 4 to StepMark.FIRST_TRY, 5 to StepMark.HIGH,
            ),
        )
        hold(name, locale, AppTab.FLUTE) {
            FluteContent(state = state, metronome = MetronomeUiState(config = MetronomeConfig(bpm = 120)), actions = FluteActions())
        }
    }

    /** Which?: an A a fifth of a semitone low. */
    private fun which(name: String, locale: Locale) {
        val state = listening(NoteMath.midiToFrequency(69) * 2.0.pow(-20.0 / 1200.0), mode = TunerMode.IDENTIFY)
        hold(name, locale, AppTab.TUNER) { TunerContent(state, TunerActions()) }
    }

    /** The guide to tuning the flute, on the head joint's card. */
    private fun howToTune(name: String, locale: Locale) {
        val state = listening(null).copy(guideCard = GuideCard.HEAD_JOINT)
        hold(name, locale, AppTab.TUNER) { TunerContent(state, TunerActions()) }
    }

    /** Hold: G's balloon most of the way to full, a bar of four beats at 60. */
    private fun balloon(name: String, locale: Locale) {
        val round = HoldState(midi = 67, beats = 4, fullMs = 4000.0).copy(phase = HoldPhase.GROWING, heldMs = 2800.0, line = HoldLine.STEADY)
        val notes = NotesRound(practiceNotes = StaffNotes.DEFAULT_PRACTICE, currentMidi = 67).copy(game = NotesGame.HOLD, gameOpen = true)
        hold(name, locale, AppTab.NOTES) {
            NotesContent(
                state = notes,
                actions = NotesActions(),
                hold = HoldUiState(round, listening = true),
            )
        }
    }

    /** Scales: G major over one octave, what a new install starts with, its first five notes played and the sixth asked. */
    private fun scales(name: String, locale: Locale) {
        val round = scalesUiState(played = 5).copy(listening = true)
        val notes = NotesRound(practiceNotes = StaffNotes.DEFAULT_PRACTICE, currentMidi = 67).copy(game = NotesGame.SCALES, gameOpen = true)
        hold(name, locale, AppTab.NOTES) { NotesContent(state = notes, actions = NotesActions(), scales = round) }
    }

    @Test fun listen_en() = listen("en-listen", Locale.ENGLISH)

    @Test fun listen_hr() = listen("hr-listen", Locale.forLanguageTag("hr"))

    @Test fun which_en() = which("en-which", Locale.ENGLISH)

    @Test fun which_hr() = which("hr-which", Locale.forLanguageTag("hr"))

    @Test fun howtotune_en() = howToTune("en-howtotune", Locale.ENGLISH)

    @Test fun howtotune_hr() = howToTune("hr-howtotune", Locale.forLanguageTag("hr"))

    @Test fun hold_en() = balloon("en-hold", Locale.ENGLISH)

    @Test fun hold_hr() = balloon("hr-hold", Locale.forLanguageTag("hr"))

    // The four languages of 2026-12-18: Listen to me, Which? and Hold (the Play listing's pictures and the website's), and
    // the guide to tuning (the website's own picture).
    @Test fun listen_de() = listen("de-listen", Locale.forLanguageTag("de"))

    @Test fun listen_es() = listen("es-listen", Locale.forLanguageTag("es"))

    @Test fun listen_it() = listen("it-listen", Locale.forLanguageTag("it"))

    @Test fun listen_fr() = listen("fr-listen", Locale.forLanguageTag("fr"))

    @Test fun which_de() = which("de-which", Locale.forLanguageTag("de"))

    @Test fun which_es() = which("es-which", Locale.forLanguageTag("es"))

    @Test fun which_it() = which("it-which", Locale.forLanguageTag("it"))

    @Test fun which_fr() = which("fr-which", Locale.forLanguageTag("fr"))

    @Test fun hold_de() = balloon("de-hold", Locale.forLanguageTag("de"))

    @Test fun hold_es() = balloon("es-hold", Locale.forLanguageTag("es"))

    @Test fun hold_it() = balloon("it-hold", Locale.forLanguageTag("it"))

    @Test fun hold_fr() = balloon("fr-hold", Locale.forLanguageTag("fr"))

    @Test fun howtotune_de() = howToTune("de-howtotune", Locale.forLanguageTag("de"))

    @Test fun howtotune_es() = howToTune("es-howtotune", Locale.forLanguageTag("es"))

    @Test fun howtotune_it() = howToTune("it-howtotune", Locale.forLanguageTag("it"))

    @Test fun howtotune_fr() = howToTune("fr-howtotune", Locale.forLanguageTag("fr"))

    // The website guide's Scales card (2026-12-18), in all six.
    @Test fun scales_en() = scales("en-scales", Locale.ENGLISH)

    @Test fun scales_hr() = scales("hr-scales", Locale.forLanguageTag("hr"))

    @Test fun scales_de() = scales("de-scales", Locale.forLanguageTag("de"))

    @Test fun scales_es() = scales("es-scales", Locale.forLanguageTag("es"))

    @Test fun scales_it() = scales("it-scales", Locale.forLanguageTag("it"))

    @Test fun scales_fr() = scales("fr-scales", Locale.forLanguageTag("fr"))

    private companion object {
        /** How long a picture stands for the screenshot. */
        const val HOLD_MS = 5_000L
    }
}
