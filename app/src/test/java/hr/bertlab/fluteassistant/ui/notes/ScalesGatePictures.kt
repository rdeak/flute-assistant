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
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.notes.ChromaticScale
import hr.bertlab.fluteassistant.domain.notes.KeyArpeggio
import hr.bertlab.fluteassistant.domain.notes.KeyScale
import hr.bertlab.fluteassistant.domain.notes.NotesGame
import hr.bertlab.fluteassistant.domain.notes.ScaleItem
import hr.bertlab.fluteassistant.domain.notes.ScaleKey
import hr.bertlab.fluteassistant.domain.notes.ScaleKind
import hr.bertlab.fluteassistant.domain.notes.ScaleProgress
import hr.bertlab.fluteassistant.domain.notes.SeventhChord
import hr.bertlab.fluteassistant.domain.scales.Mode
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
 * A picture tool, not a test: it saves the scales game's screens as PNGs of [NotesContent] under Robolectric, to look at beside the approved
 * drawing, kept locally beside the design. It skips unless a run names `-Pgate=1`
 * (`./gradlew :app:testDebugUnitTest --tests '*ScalesGatePictures*' -Pgate=1`), before any test or rule starts, and writes to
 * `build/reports/scales-gate/`: the steps before a round (2026-12-22, spec `2026-12-22-scales-tap-to-play-design.md`), the four pictures and
 * each kind's stickers, upright and on a phone's side, by night, and in Croatian and Spanish at twice the text; the question, the second miss
 * and the summary, at the design phone's 412 x 855 dp, its tab's own 412 x 692, the tab's least height at 360 dp and on three phones' sides;
 * the keys that need the most room beside the notes; the name button's longest names; and the dots of the long rounds. The JVM's fonts and
 * emoji are not a phone's: the emulator's pictures are. A capture is now and then blank (a few KB) when many run in one go: run that picture
 * again on its own.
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
        mode: Mode? = null,
        progress: ScaleProgress = ScaleProgress(mapOf(KeyScale(key) to 3)),
    ): ScaleUiState = scalesUiState(
        key = key, mode = mode, span = span, played = played, misses = misses, over = over, summaryUp = over, firstTries = firstTries,
        progress = progress, startProgress = ScaleProgress(mapOf(KeyScale(key) to 2)),
    )

    private fun save(
        name: String,
        size: DpSize,
        scales: ScaleUiState,
        locale: Locale = Locale.ENGLISH,
        fontScale: Float = 1f,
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
        // The summary's sticker rises after 400 ms and takes 900: the picture is the end of it.
        compose.mainClock.advanceTimeBy(3_000)
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/reports/scales-gate").also { it.mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Composable
    private fun Screen(scales: ScaleUiState) {
        // As the app's Scaffold is: the page's color under the theme's text, so the line's words are light at night.
        Surface(color = FluteTheme.colors.page, contentColor = FluteTheme.colors.text, modifier = Modifier.fillMaxSize()) {
            NotesContent(
                state = asking().copy(game = NotesGame.SCALES),
                actions = NotesActions(),
                scales = scales,
            )
        }
    }

    /** Saves [name]; each test is its own composition, so a picture each. */
    private fun picture(name: String, size: DpSize, scales: ScaleUiState, locale: Locale = Locale.ENGLISH, fontScale: Float = 1f, night: Boolean = false) =
        save(name, size, scales, locale, fontScale, night)

    /** A phone on its side, by its window (915 x 411, 800 x 360, 640 x 360 are the ones the layout is drawn for). */
    private fun sideways(
        name: String,
        phone: Phone,
        scales: ScaleUiState,
        locale: Locale = Locale.ENGLISH,
        fontScale: Float = 1f,
        night: Boolean = false,
    ) = save(name, DpSize.Zero, scales, locale, fontScale, night, phone)

    private val d = ScaleKey.D_MAJOR
    private val design = DpSize(412.dp, 855.dp)
    private val tab = DpSize(412.dp, 692.dp)
    private val narrow = DpSize(360.dp, 640.dp)

    private val narrowMinimum = DpSize(360.dp, 602.dp)
    private val croatian = Locale.forLanguageTag("hr")
    private val spanish = Locale.forLanguageTag("es")

    /** The steps' stickers as the approved drawing has them: G major learned, D major three fifths, E minor two, G major's arpeggio one. */
    private val someProgress = ScaleProgress(
        mapOf(KeyScale(ScaleKey.G_MAJOR) to 5, KeyScale(ScaleKey.D_MAJOR) to 3, KeyScale(ScaleKey.E_MINOR) to 2, KeyArpeggio(ScaleKey.G_MAJOR) to 1),
    )

    /** The four pictures, or the stickers of [page]. */
    private fun step(page: ScaleKind? = null) = scalesStep(page, progress = someProgress)

    @Test fun pictures_412x692() = picture("pictures-412x692", tab, step())

    @Test fun scales_412x692() = picture("scales-412x692", tab, step(ScaleKind.SCALE))

    @Test fun arpeggios_412x692() = picture("arpeggios-412x692", tab, step(ScaleKind.ARPEGGIO))

    @Test fun chromatic_412x692() = picture("chromatic-412x692", tab, step(ScaleKind.CHROMATIC))

    @Test fun sevenths_412x692() = picture("sevenths-412x692", tab, step(ScaleKind.SEVENTH))

    @Test fun pictures_360x602() = picture("pictures-360x602", narrowMinimum, step())

    @Test fun scales_360x602() = picture("scales-360x602", narrowMinimum, step(ScaleKind.SCALE))

    @Test fun arpeggios_360x602() = picture("arpeggios-360x602", narrowMinimum, step(ScaleKind.ARPEGGIO))

    @Test fun chromatic_360x602() = picture("chromatic-360x602", narrowMinimum, step(ScaleKind.CHROMATIC))

    @Test fun sevenths_360x602() = picture("sevenths-360x602", narrowMinimum, step(ScaleKind.SEVENTH))

    @Test fun pictures_night_412x692() = picture("pictures-night-412x692", tab, step(), night = true)

    @Test fun scales_night_412x692() = picture("scales-night-412x692", tab, step(ScaleKind.SCALE), night = true)

    @Test fun pictures_croatian_twice_the_text_360x602() = picture("pictures-croatian-twice-the-text-360x602", narrowMinimum, step(), croatian, fontScale = 2f)

    @Test fun pictures_spanish_twice_the_text_360x602() = picture("pictures-spanish-twice-the-text-360x602", narrowMinimum, step(), spanish, fontScale = 2f)

    @Test fun scales_croatian_twice_the_text_360x602() = picture("scales-croatian-twice-the-text-360x602", narrowMinimum, step(ScaleKind.SCALE), croatian, fontScale = 2f)

    @Test fun scales_spanish_twice_the_text_360x602() = picture("scales-spanish-twice-the-text-360x602", narrowMinimum, step(ScaleKind.SCALE), spanish, fontScale = 2f)

    @Test fun arpeggios_croatian_twice_the_text_360x602() = picture("arpeggios-croatian-twice-the-text-360x602", narrowMinimum, step(ScaleKind.ARPEGGIO), croatian, fontScale = 2f)

    @Test fun arpeggios_spanish_twice_the_text_360x602() = picture("arpeggios-spanish-twice-the-text-360x602", narrowMinimum, step(ScaleKind.ARPEGGIO), spanish, fontScale = 2f)

    @Test fun chromatic_croatian_twice_the_text_360x602() = picture("chromatic-croatian-twice-the-text-360x602", narrowMinimum, step(ScaleKind.CHROMATIC), croatian, fontScale = 2f)

    @Test fun chromatic_spanish_twice_the_text_360x602() = picture("chromatic-spanish-twice-the-text-360x602", narrowMinimum, step(ScaleKind.CHROMATIC), spanish, fontScale = 2f)

    @Test fun sevenths_croatian_twice_the_text_360x602() = picture("sevenths-croatian-twice-the-text-360x602", narrowMinimum, step(ScaleKind.SEVENTH), croatian, fontScale = 2f)

    @Test fun sevenths_spanish_twice_the_text_360x602() = picture("sevenths-spanish-twice-the-text-360x602", narrowMinimum, step(ScaleKind.SEVENTH), spanish, fontScale = 2f)

    @Test fun mid_round_360x602() = picture("mid-round-360x602", narrowMinimum, state(d, played = 9))

    @Test fun summary_360x602() = picture("summary-360x602", narrowMinimum, state(d, over = true, firstTries = 26))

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
        "twice-the-text-croatian-360x640", narrow, state(ScaleKey.F_SHARP_MINOR, played = 3, mode = Mode.HARMONIC_MINOR), Locale.forLanguageTag("hr"), fontScale = 2f,
    )

    @Test fun twice_the_text_english_360x640() = picture("twice-the-text-english-360x640", narrow, state(ScaleKey.F_SHARP_MINOR, played = 3, mode = Mode.HARMONIC_MINOR), fontScale = 2f)

    // A phone on its side (2026-12-03, the gate of the sideways build): the question mid-round in D major over two octaves, the
    // steps before it and the summary, at the three phones the layout is drawn for; then the night, the second miss, a key with four signs and
    // the longest Croatian at twice the text, each at 640 x 360.
    private val wide = Phone(915, 411)
    private val middle = Phone(800, 360)
    private val least = Phone(640, 360)

    @Test fun sideways_question_915x411() = sideways("sideways-question-915x411", wide, state(d, played = 9))

    @Test fun sideways_question_800x360() = sideways("sideways-question-800x360", middle, state(d, played = 9))

    @Test fun sideways_question_640x360() = sideways("sideways-question-640x360", least, state(d, played = 9))

    private val cutout = Phone(595, 360)

    @Test fun sideways_pictures_640x360() = sideways("sideways-pictures-640x360", least, step())

    @Test fun sideways_scales_640x360() = sideways("sideways-scales-640x360", least, step(ScaleKind.SCALE))

    @Test fun sideways_arpeggios_640x360() = sideways("sideways-arpeggios-640x360", least, step(ScaleKind.ARPEGGIO))

    @Test fun sideways_chromatic_640x360() = sideways("sideways-chromatic-640x360", least, step(ScaleKind.CHROMATIC))

    @Test fun sideways_sevenths_640x360() = sideways("sideways-sevenths-640x360", least, step(ScaleKind.SEVENTH))

    @Test fun sideways_pictures_915x411() = sideways("sideways-pictures-915x411", wide, step())

    @Test fun sideways_scales_915x411() = sideways("sideways-scales-915x411", wide, step(ScaleKind.SCALE))

    @Test fun sideways_pictures_595x360() = sideways("sideways-pictures-595x360", cutout, step())

    @Test fun sideways_scales_595x360() = sideways("sideways-scales-595x360", cutout, step(ScaleKind.SCALE))

    @Test fun sideways_pictures_night_640x360() = sideways("sideways-pictures-night-640x360", least, step(), night = true)

    @Test fun sideways_pictures_croatian_twice_the_text_640x360() = sideways("sideways-pictures-croatian-twice-the-text-640x360", least, step(), croatian, fontScale = 2f)

    @Test fun sideways_pictures_spanish_twice_the_text_640x360() = sideways("sideways-pictures-spanish-twice-the-text-640x360", least, step(), spanish, fontScale = 2f)

    @Test fun sideways_scales_croatian_twice_the_text_640x360() = sideways("sideways-scales-croatian-twice-the-text-640x360", least, step(ScaleKind.SCALE), croatian, fontScale = 2f)

    @Test fun sideways_scales_spanish_twice_the_text_640x360() = sideways("sideways-scales-spanish-twice-the-text-640x360", least, step(ScaleKind.SCALE), spanish, fontScale = 2f)

    @Test fun sideways_sevenths_croatian_twice_the_text_640x360() = sideways("sideways-sevenths-croatian-twice-the-text-640x360", least, step(ScaleKind.SEVENTH), croatian, fontScale = 2f)

    @Test fun sideways_sevenths_spanish_twice_the_text_640x360() = sideways("sideways-sevenths-spanish-twice-the-text-640x360", least, step(ScaleKind.SEVENTH), spanish, fontScale = 2f)

    /** The phone the app really gives a 640 dp window with a camera cutout: the tab less about 45 dp, 595 dp wide as the tests have it. */
    @Test fun sideways_question_595x360() = sideways("sideways-question-595x360", Phone(595, 360), state(d, played = 9))

    @Test fun sideways_summary_915x411() = sideways("sideways-summary-915x411", wide, state(d, over = true, firstTries = 26))

    @Test fun sideways_summary_800x360() = sideways("sideways-summary-800x360", middle, state(d, over = true, firstTries = 26))

    @Test fun sideways_summary_640x360() = sideways("sideways-summary-640x360", least, state(d, over = true, firstTries = 26))

    @Test fun sideways_question_night_640x360() = sideways("sideways-question-night-640x360", least, state(d, played = 9), night = true)

    @Test fun sideways_second_miss_640x360() = sideways("sideways-second-miss-640x360", least, state(d, played = 9, misses = 2))

    @Test fun sideways_four_signs_640x360() = sideways("sideways-four-signs-640x360", least, state(ScaleKey.A_FLAT_MAJOR, played = 9))

    @Test fun sideways_twice_the_text_croatian_640x360() = sideways(
        "sideways-twice-the-text-croatian-640x360", least, state(ScaleKey.F_SHARP_MINOR, played = 3, mode = Mode.HARMONIC_MINOR), Locale.forLanguageTag("hr"), fontScale = 2f,
    )

    // The name button (2026-12-04, spec `2026-12-04-scales-lighter-pick-design.md`, "How far"): the two longest names at 360 x 640 in both languages, at the text's size
    // and at twice it ("e-mol, harmonijska" over a twelfth, "Septakord u G-duru" with "dominantni, dvije oktave"), then each kind at the
    // tab's own 412 x 692, its emoji and its bars (one, two, three filled), and the seventh by night.

    /** [item]'s round over [span] in [mode], three notes played, its sticker three fifths. */
    private fun named(item: ScaleItem, span: Span, mode: Mode? = null): ScaleUiState = scalesUiState(
        item = item, mode = mode, span = span, played = 3,
        progress = ScaleProgress(mapOf(item to 3)), startProgress = ScaleProgress(mapOf(item to 2)),
    )

    private val eMinorTwelfth get() = named(KeyScale(ScaleKey.E_MINOR), Span.TWELFTH, Mode.HARMONIC_MINOR)
    private val dominantTwoOctaves get() = named(SeventhChord.DOMINANT_IN_G, Span.TWO_OCTAVES)

    @Test fun name_button_e_minor_croatian_360x640() = picture("name-button-e-minor-croatian-360x640", narrow, eMinorTwelfth, Locale.forLanguageTag("hr"))

    @Test fun name_button_e_minor_croatian_twice_the_text_360x640() =
        picture("name-button-e-minor-croatian-twice-the-text-360x640", narrow, eMinorTwelfth, Locale.forLanguageTag("hr"), fontScale = 2f)

    @Test fun name_button_seventh_croatian_360x640() = picture("name-button-seventh-croatian-360x640", narrow, dominantTwoOctaves, Locale.forLanguageTag("hr"))

    @Test fun name_button_seventh_croatian_twice_the_text_360x640() =
        picture("name-button-seventh-croatian-twice-the-text-360x640", narrow, dominantTwoOctaves, Locale.forLanguageTag("hr"), fontScale = 2f)

    @Test fun name_button_e_minor_english_360x640() = picture("name-button-e-minor-english-360x640", narrow, eMinorTwelfth)

    @Test fun name_button_e_minor_english_twice_the_text_360x640() =
        picture("name-button-e-minor-english-twice-the-text-360x640", narrow, eMinorTwelfth, fontScale = 2f)

    @Test fun name_button_seventh_english_360x640() = picture("name-button-seventh-english-360x640", narrow, dominantTwoOctaves)

    @Test fun name_button_seventh_english_twice_the_text_360x640() =
        picture("name-button-seventh-english-twice-the-text-360x640", narrow, dominantTwoOctaves, fontScale = 2f)

    @Test fun name_button_scale_412x692() = picture("name-button-scale-412x692", tab, named(KeyScale(ScaleKey.G_MAJOR), Span.OCTAVE))

    @Test fun name_button_arpeggio_412x692() = picture("name-button-arpeggio-412x692", tab, named(KeyArpeggio(ScaleKey.E_MINOR), Span.TWELFTH))

    @Test fun name_button_chromatic_412x692() = picture("name-button-chromatic-412x692", tab, named(ChromaticScale.FROM_C_SHARP, Span.TWO_OCTAVES))

    @Test fun name_button_seventh_412x692() = picture("name-button-seventh-412x692", tab, named(SeventhChord.DIMINISHED_FROM_E_FLAT, Span.OCTAVE))

    @Test fun name_button_seventh_night_412x692() = picture("name-button-seventh-night-412x692", tab, dominantTwoOctaves, night = true)

    // The dots of the long rounds (2026-12-04, spec `2026-12-04-scales-lighter-pick-design.md`, "The new kinds in a round"): a chromatic scale
    // over two octaves has 49 dots, which a 360 dp phone's page holds only closer and smaller; its middle is the top of the hill. The dominant
    // seventh's last note, the tonic it resolves to, is next and stands a step up from the foot.
    private val chromaticMiddle get() = scalesUiState(item = ChromaticScale.FROM_G, span = Span.TWO_OCTAVES, played = 24)

    private val dominantAtTheEnd get() = scalesUiState(item = SeventhChord.DOMINANT_IN_G, span = Span.TWO_OCTAVES, played = 17)

    @Test fun long_round_chromatic_360x640() = picture("long-round-chromatic-360x640", narrow, chromaticMiddle)

    @Test fun long_round_chromatic_412x692() = picture("long-round-chromatic-412x692", tab, chromaticMiddle)

    @Test fun long_round_dominant_seventh_412x692() = picture("long-round-dominant-seventh-412x692", tab, dominantAtTheEnd)

    @Test fun sideways_long_round_chromatic_640x360() = sideways("sideways-long-round-chromatic-640x360", least, chromaticMiddle)
}
