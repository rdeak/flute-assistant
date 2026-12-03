// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.notes.NotesGame
import hr.bertlab.fluteassistant.domain.notes.NotesRound
import hr.bertlab.fluteassistant.domain.notes.ScaleChoice
import hr.bertlab.fluteassistant.domain.notes.ScaleKey
import hr.bertlab.fluteassistant.domain.notes.ScaleProgress
import hr.bertlab.fluteassistant.domain.notes.StaffNotes
import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.scales.Shape
import hr.bertlab.fluteassistant.domain.scales.Span
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.Phone
import hr.bertlab.fluteassistant.ui.common.SidewaysHost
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
 * A picture tool, not a test: it saves the scales game's screen as PNGs of [NotesContent] under Robolectric, to look at beside
 * the approved drawing, kept locally beside the design. It skips unless a run names `-Pgate=1`
 * (`./gradlew :app:testDebugUnitTest --tests '*ScalesGatePictures*' -Pgate=1`), before any test or rule starts, and writes to
 * `build/reports/scales-gate/`:
 * D major over two octaves with nine notes played and F♯5 next, the second miss on F♯5, and the summary, each at the design
 * phone's 412 x 855 dp and at its tab's own 412 x 692 dp; then the first state again on a 360 dp wide phone, with the keys
 * that need the most room beside the notes (A-flat major and E major, four signs); and, at twice the text on a 360 dp phone,
 * the longest title in Croatian and in English. Then Pick (2026-12-03): the picker open, with a few keys chosen, at 412 x 855, at the
 * tab's own 412 x 692 and its minimum 411 x 602, at 360 dp, in Croatian and at twice the text, with every key chosen; and the Pick
 * button with one, five and seven keys, by day and by night. Then a phone on its side (2026-12-03, [SidewaysHost], the content beside the
 * rail): the question, the picker and the summary at 915 x 411, 800 x 360 and 640 x 360 dp, the night, the second miss, a key of four signs and Croatian at twice the text at 640 x 360. The JVM's
 * fonts and emoji are not a phone's: the emulator's pictures are. A capture is now and then blank (a few KB) when many run in one go:
 * run that picture again on its own.
 */
@RunWith(AndroidJUnit4::class)
class ScalesGatePictures {

    @get:Rule
    val compose = createComposeRule()

    companion object {
        /** A picture tool: without `-Pgate=1` the whole class skips here, before the compose rule starts. */
        @JvmStatic
        @BeforeClass
        fun onlyWhenAsked() = assumeTrue("a picture tool: run it with -Pgate=1", System.getProperty("fa.gate") == "1")
    }

    /** The shared fixture ([scalesUiState]), with the picture's own defaults: two octaves, the summary up once the round is over, the key's progress two fifths when it began. */
    private fun state(
        key: ScaleKey,
        span: Span = Span.TWO_OCTAVES,
        played: Int = 0,
        misses: Int = 0,
        over: Boolean = false,
        firstTries: Int? = null,
        mode: Mode = Mode.MAJOR,
        choice: ScaleChoice = ScaleChoice.DEFAULT,
        progress: ScaleProgress = ScaleProgress(mapOf(key to 3)),
    ): ScaleUiState = scalesUiState(
        key = key, mode = mode, span = span, played = played, misses = misses, over = over, summaryUp = over, firstTries = firstTries,
        progress = progress, startProgress = ScaleProgress(mapOf(key to 2)), choice = choice,
    )

    private fun save(
        name: String,
        size: DpSize,
        scales: ScaleUiState,
        locale: Locale = Locale.ENGLISH,
        fontScale: Float = 1f,
        openPicker: Boolean = false,
        night: Boolean = false,
        phone: Phone? = null,
    ) {
        val themed: @Composable () -> Unit = {
            LocaleProvider(locale) {
                if (night) FluteAssistantTheme(darkTheme = true) { Screen(scales) } else Screen(scales)
            }
        }
        compose.setContent {
            if (phone != null) {
                // A phone on its side: the content beside the rail, which the host takes off the width (the picture is of the content).
                SidewaysHost(width = phone.width, height = phone.height, fontScale = fontScale, content = themed)
            } else {
                DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size) then DeviceConfigurationOverride.FontScale(fontScale), themed)
            }
        }
        compose.mainClock.autoAdvance = false
        if (openPicker) {
            compose.onNodeWithContentDescription(if (locale.language == "hr") "Odaberi ljestvice" else "Choose scales").performClick()
        }
        // The summary's sticker rises after 400 ms and takes 900: the picture is the end of it.
        compose.mainClock.advanceTimeBy(3_000)
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/reports/scales-gate").also { it.mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Composable
    private fun Screen(scales: ScaleUiState) {
        // As the app's Scaffold is: the page's colour under the theme's text, so the line's words are light at night.
        Surface(color = FluteTheme.colors.page, contentColor = FluteTheme.colors.text, modifier = Modifier.fillMaxSize()) {
            NotesContent(
                state = NotesRound(practiceNotes = StaffNotes.DEFAULT_PRACTICE, currentMidi = 60, game = NotesGame.SCALES, gameOpen = true),
                actions = NotesActions(),
                scales = scales,
            )
        }
    }

    /** Saves [name]; each test is its own composition, so a picture each. */
    private fun picture(name: String, size: DpSize, scales: ScaleUiState, locale: Locale = Locale.ENGLISH, fontScale: Float = 1f, openPicker: Boolean = false, night: Boolean = false) =
        save(name, size, scales, locale, fontScale, openPicker, night)

    /** A phone on its side, by its window (915 x 411, 800 x 360, 640 x 360 are the ones the layout is drawn for). */
    private fun sideways(name: String, phone: Phone, scales: ScaleUiState, locale: Locale = Locale.ENGLISH, fontScale: Float = 1f, openPicker: Boolean = false, night: Boolean = false) =
        save(name, DpSize.Zero, scales, locale, fontScale, openPicker, night, phone)

    private val d = ScaleKey.D_MAJOR
    private val design = DpSize(412.dp, 855.dp)
    private val tab = DpSize(412.dp, 692.dp)
    private val narrow = DpSize(360.dp, 640.dp)
    private val minimum = DpSize(411.dp, 602.dp)

    /** What the picker's pictures have chosen: C (learned), G (three fifths), D (one), E minor (two) and F-sharp minor (none), as the drawing has a few. */
    private val someKeys = ScaleChoice(
        setOf(ScaleKey.C_MAJOR, ScaleKey.G_MAJOR, ScaleKey.D_MAJOR, ScaleKey.E_MINOR, ScaleKey.F_SHARP_MINOR),
        setOf(Shape.SCALE, Shape.ARPEGGIO), setOf(Mode.NATURAL_MINOR, Mode.HARMONIC_MINOR), Span.TWELFTH,
    )
    private val someProgress = ScaleProgress(mapOf(ScaleKey.C_MAJOR to 5, ScaleKey.G_MAJOR to 3, ScaleKey.D_MAJOR to 1, ScaleKey.E_MINOR to 2))

    private fun picker(name: String, size: DpSize, locale: Locale = Locale.ENGLISH, fontScale: Float = 1f, choice: ScaleChoice = someKeys) =
        picture(name, size, state(ScaleKey.G_MAJOR, span = choice.span, choice = choice, progress = someProgress), locale, fontScale, openPicker = true)

    @Test fun picker_412x855() = picker("picker-412x855", design)

    @Test fun picker_412x692() = picker("picker-412x692", tab)

    @Test fun picker_411x602() = picker("picker-411x602", minimum)

    @Test fun picker_360x640() = picker("picker-360x640", narrow)

    @Test fun picker_croatian_360x602() = picker("picker-croatian-360x602", DpSize(360.dp, 602.dp), Locale("hr"))

    @Test fun picker_twice_the_text_croatian_360x640() = picker("picker-twice-the-text-croatian-360x640", narrow, Locale("hr"), fontScale = 2f)

    @Test fun picker_twice_the_text_english_360x640() = picker("picker-twice-the-text-english-360x640", narrow, fontScale = 2f)

    @Test fun picker_every_key_412x692() = picker("picker-every-key-412x692", tab, choice = ScaleChoice(ScaleKey.entries.toSet(), ScaleChoice.PLAYS.toSet(), ScaleChoice.FORMS.toSet(), Span.OCTAVE))

    /** The Pick button with one key (a fresh install), five and seven (five beads and the plain one), at the tab's own size. */
    private fun keys(vararg keys: ScaleKey) = ScaleChoice.DEFAULT.copy(keys = keys.toSet())

    @Test fun pick_one_key_412x692() = picture("pick-one-key-412x692", tab, state(d, played = 3, choice = ScaleChoice.DEFAULT, progress = someProgress))

    @Test fun pick_five_keys_412x692() = picture(
        "pick-five-keys-412x692", tab,
        state(d, played = 3, choice = keys(ScaleKey.C_MAJOR, ScaleKey.G_MAJOR, ScaleKey.D_MAJOR, ScaleKey.A_MAJOR, ScaleKey.E_MINOR), progress = someProgress),
    )

    @Test fun pick_seven_keys_412x692() = picture(
        "pick-seven-keys-412x692", tab,
        state(d, played = 3, choice = keys(ScaleKey.C_MAJOR, ScaleKey.G_MAJOR, ScaleKey.D_MAJOR, ScaleKey.A_MAJOR, ScaleKey.E_MAJOR, ScaleKey.F_MAJOR, ScaleKey.E_MINOR), progress = someProgress),
    )

    @Test fun pick_seven_keys_night_412x692() = picture(
        "pick-seven-keys-night-412x692", tab,
        state(d, played = 3, choice = keys(ScaleKey.C_MAJOR, ScaleKey.G_MAJOR, ScaleKey.D_MAJOR, ScaleKey.A_MAJOR, ScaleKey.E_MAJOR, ScaleKey.F_MAJOR, ScaleKey.E_MINOR), progress = someProgress),
        night = true,
    )

    /** Seven keys whose labels are the widest, in Croatian (the final review of 2026-12-03): beads B, Es, As, fis, d and the plain one. */
    @Test fun pick_seven_keys_croatian_es_fis_412x692() = picture(
        "pick-seven-keys-croatian-es-fis-412x692", tab,
        state(
            d, played = 3, progress = someProgress,
            choice = keys(ScaleKey.B_FLAT_MAJOR, ScaleKey.E_FLAT_MAJOR, ScaleKey.A_FLAT_MAJOR, ScaleKey.F_SHARP_MINOR, ScaleKey.D_MINOR, ScaleKey.G_MINOR, ScaleKey.C_MINOR),
        ),
        Locale("hr"),
    )

    @Test fun mid_round_412x855() = picture("mid-round-412x855", design, state(d, played = 9))

    @Test fun second_miss_412x855() = picture("second-miss-412x855", design, state(d, played = 9, misses = 2))

    @Test fun summary_412x855() = picture("summary-412x855", design, state(d, over = true, firstTries = 26))

    @Test fun mid_round_412x692() = picture("mid-round-412x692", tab, state(d, played = 9))

    @Test fun second_miss_412x692() = picture("second-miss-412x692", tab, state(d, played = 9, misses = 2))

    @Test fun summary_412x692() = picture("summary-412x692", tab, state(d, over = true, firstTries = 26))

    @Test fun mid_round_360x640() = picture("mid-round-360x640", narrow, state(d, played = 9))

    @Test fun mid_round_a_flat_360x640() = picture("mid-round-a-flat-360x640", narrow, state(ScaleKey.A_FLAT_MAJOR, played = 9))

    @Test fun mid_round_e_major_360x640() = picture("mid-round-e-major-360x640", narrow, state(ScaleKey.E_MAJOR, played = 9))

    @Test fun twice_the_text_croatian_360x640() = picture(
        "twice-the-text-croatian-360x640", narrow, state(ScaleKey.F_SHARP_MINOR, played = 3, mode = Mode.HARMONIC_MINOR), Locale("hr"), fontScale = 2f,
    )

    @Test fun twice_the_text_english_360x640() = picture("twice-the-text-english-360x640", narrow, state(ScaleKey.F_SHARP_MINOR, played = 3, mode = Mode.HARMONIC_MINOR), fontScale = 2f)

    // A phone on its side (2026-12-03, the gate of the sideways build): the question mid-round in D major over two octaves, the
    // picker and the summary, at the three phones the layout is drawn for; then the night, the second miss, a key with four signs and
    // the longest Croatian at twice the text, each at 640 x 360.
    private val wide = Phone(915, 411)
    private val middle = Phone(800, 360)
    private val least = Phone(640, 360)

    @Test fun sideways_question_915x411() = sideways("sideways-question-915x411", wide, state(d, played = 9))

    @Test fun sideways_question_800x360() = sideways("sideways-question-800x360", middle, state(d, played = 9))

    @Test fun sideways_question_640x360() = sideways("sideways-question-640x360", least, state(d, played = 9))

    @Test fun sideways_picker_915x411() = sideways("sideways-picker-915x411", wide, state(ScaleKey.G_MAJOR, span = someKeys.span, choice = someKeys, progress = someProgress), openPicker = true)

    @Test fun sideways_picker_800x360() = sideways("sideways-picker-800x360", middle, state(ScaleKey.G_MAJOR, span = someKeys.span, choice = someKeys, progress = someProgress), openPicker = true)

    @Test fun sideways_picker_640x360() = sideways("sideways-picker-640x360", least, state(ScaleKey.G_MAJOR, span = someKeys.span, choice = someKeys, progress = someProgress), openPicker = true)

    @Test fun sideways_picker_595x360() = sideways("sideways-picker-595x360", Phone(595, 360), state(ScaleKey.G_MAJOR, span = someKeys.span, choice = someKeys, progress = someProgress), openPicker = true)

    /** The phone the app really gives a 640 dp window with a camera cutout: the tab less about 45 dp, 595 dp wide as the tests have it. */
    @Test fun sideways_question_595x360() = sideways("sideways-question-595x360", Phone(595, 360), state(d, played = 9))

    @Test fun sideways_summary_915x411() = sideways("sideways-summary-915x411", wide, state(d, over = true, firstTries = 26))

    @Test fun sideways_summary_800x360() = sideways("sideways-summary-800x360", middle, state(d, over = true, firstTries = 26))

    @Test fun sideways_summary_640x360() = sideways("sideways-summary-640x360", least, state(d, over = true, firstTries = 26))

    @Test fun sideways_question_night_640x360() = sideways("sideways-question-night-640x360", least, state(d, played = 9), night = true)

    @Test fun sideways_second_miss_640x360() = sideways("sideways-second-miss-640x360", least, state(d, played = 9, misses = 2))

    @Test fun sideways_four_signs_640x360() = sideways("sideways-four-signs-640x360", least, state(ScaleKey.A_FLAT_MAJOR, played = 9))

    @Test fun sideways_twice_the_text_croatian_640x360() = sideways(
        "sideways-twice-the-text-croatian-640x360", least, state(ScaleKey.F_SHARP_MINOR, played = 3, mode = Mode.HARMONIC_MINOR), Locale("hr"), fontScale = 2f,
    )
}
