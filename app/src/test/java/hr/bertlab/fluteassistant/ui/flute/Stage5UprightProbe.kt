// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.flute.Listening
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.metronome.MetronomeUiState
import hr.bertlab.fluteassistant.ui.theme.FluteAssistantTheme
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import org.junit.Assume.assumeTrue
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A temporary picture tool for stage 5's Task 16 (deleted at the stage's end): the upright flute screens, rendered before and
 * after the task, compared byte for byte, so the task moves no upright pixel. Skips unless `-Pgate=1`; writes to
 * `build/reports/stage5-probe/`.
 */
@RunWith(AndroidJUnit4::class)
class Stage5UprightProbe {
    @get:Rule
    val compose = createComposeRule()

    companion object {
        @JvmStatic
        @BeforeClass
        fun onlyWhenAsked() = assumeTrue("a picture tool: run it with -Pgate=1", System.getProperty("fa.gate") == "1")

        private val notes = listOf(60, 62, 64, 65, 67, 69, 71, 72, 74, 76).map { note(it, HoldLength.QUARTER) }
        private fun piano(midi: Int, hand: Hand, at: Int) = PianoNote(Pitch.of(midi), PianoTime(PianoTime.PER_QUARTER * at), PianoTime(PianoTime.PER_QUARTER), hand)
        val solo = score(notes)
        val duet = solo.copy(piano = PianoPart.of(List(8) { piano(48 + it, Hand.LOWER, it) } + List(8) { piano(67 + it, Hand.UPPER, it) }))
    }

    private fun save(name: String, state: FluteUiState, width: Int = 412, height: Int = 651, night: Boolean = false, locale: Locale = Locale.ENGLISH, fontScale: Float = 1f) {
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(width.dp, height.dp)) then DeviceConfigurationOverride.FontScale(fontScale)) {
                LocaleProvider(locale) {
                    val screen = @androidx.compose.runtime.Composable {
                        Surface(color = FluteTheme.colors.page, contentColor = FluteTheme.colors.text, modifier = Modifier.fillMaxSize()) {
                            FluteContent(state, MetronomeUiState(config = MetronomeConfig(bpm = 100)), FluteActions())
                        }
                    }
                    if (night) FluteAssistantTheme(darkTheme = true) { screen() } else screen()
                }
            }
        }
        compose.mainClock.autoAdvance = false
        compose.mainClock.advanceTimeBy(2_000)
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/reports/stage5-probe").also { it.mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val first = FluteUiState(score = solo, view = FluteView.FIRST)
    private val firstDuet = FluteUiState(score = duet, view = FluteView.FIRST)
    private val writing = FluteUiState(score = solo, view = FluteView.WRITING)
    private val writingPiano = FluteUiState(score = duet, view = FluteView.WRITING, writing = Part.PIANO)

    @Test fun first_solo() = save("first_solo", first)
    @Test fun first_solo_360() = save("first_solo_360", first, 360, 618)
    @Test fun first_duet() = save("first_duet", firstDuet)
    @Test fun first_duet_360() = save("first_duet_360", firstDuet, 360, 618)
    @Test fun first_duet_play() = save("first_duet_play", firstDuet.copy(playing = Playing(2), pianoStep = 2))
    @Test fun first_solo_listen() = save("first_solo_listen", first.copy(listening = Listening(index = 1)))
    @Test fun first_duet_night() = save("first_duet_night", firstDuet, night = true)
    @Test fun first_hr_2x() = save("first_hr_2x", firstDuet, 360, 618, locale = Locale.forLanguageTag("hr"), fontScale = 2f)
    @Test fun writing_flute() = save("writing_flute", writing)
    @Test fun writing_flute_360() = save("writing_flute_360", writing, 360, 618)
    @Test fun writing_piano() = save("writing_piano", writingPiano)
    @Test fun writing_piano_360() = save("writing_piano_360", writingPiano, 360, 618)
    @Test fun writing_night() = save("writing_night", writing, night = true)
    @Test fun writing_hr_2x() = save("writing_hr_2x", writing, 360, 618, locale = Locale.forLanguageTag("hr"), fontScale = 2f)
    @Test fun writing_c4() = save("writing_c4", writing.copy(score = score(listOf(note(72, HoldLength.QUARTER), note(96, HoldLength.QUARTER)))))
}
