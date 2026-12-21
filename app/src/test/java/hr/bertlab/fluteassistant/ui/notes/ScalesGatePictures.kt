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
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.notes.ChromaticScale
import hr.bertlab.fluteassistant.domain.notes.KeyArpeggio
import hr.bertlab.fluteassistant.domain.notes.KeyScale
import hr.bertlab.fluteassistant.domain.notes.NotesGame
import hr.bertlab.fluteassistant.domain.notes.ScaleChoice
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
 * A picture tool, not a test: it saves the scales game's screen as PNGs of [NotesContent] under Robolectric, to look at beside
 * the approved drawing, kept locally beside the design. It skips unless a run names `-Pgate=1`
 * (`./gradlew :app:testDebugUnitTest --tests '*ScalesGatePictures*' -Pgate=1`), before any test or rule starts, and writes to
 * `build/reports/scales-gate/`:
 * D major over two octaves with nine notes played and F♯5 next, the second miss on F♯5, and the summary, each at the design
 * phone's 412 x 855 dp and at its tab's own 412 x 692 dp; then the first state again on a 360 dp wide phone, with the keys
 * that need the most room beside the notes (A-flat major and E major, four signs); and, at twice the text on a 360 dp phone,
 * the longest title in Croatian and in English. Then Pick (since 2026-12-04, spec `2026-12-04-scales-lighter-pick-design.md`, "Pick"):
 * its four pictures and each page, with a few things chosen as the approved drawing has them, at the tab's own 412 x 692, its minimum
 * 411 x 602 and 360 x 640; the four pictures and the scales' page in Croatian at 360 x 602; each at twice the text at 360 x 640 in both
 * languages; the four pictures by night; and Pick with one, five and seven keys, by day and by night (the tray since 2026-12-08). Then a phone on its side (2026-12-03, [SidewaysHost], the content beside the
 * rail): the question and the summary at 915 x 411, 800 x 360 and 640 x 360 dp, the night, the second miss, a key of four signs and Croatian at twice the text at 640 x 360;
 * and Pick on its side (2026-12-04): the four pictures, the Scales page and the Sevenths page at the three phones and the cutout's 595 x 360, at 640 x 360 also in
 * Croatian at twice the text, the other two pages at 640 x 360 and the four pictures by night.
 * Then the name button (2026-12-04): the two longest names at 360 x 640 in both languages, at the text's size and at twice it, and
 * each kind at 412 x 692, a seventh by night too. Then the dots of the long rounds (2026-12-04): a chromatic scale over two octaves (49 notes) in
 * the middle at 360 x 640 and 412 x 692 and on its side at 640 x 360, and the dominant seventh in G over two octaves with its last note, the tonic a
 * step up from the foot, next at 412 x 692. Then Pick as the tray (2026-12-08): seven, thirteen and all forty-two things, by day and by
 * night at 412 x 692 and in English and Croatian at 360 x 640, thirteen in Croatian at twice the text, and the summary with all forty-two
 * at the tab's least height. Then Pick in the column's corner on its side (2026-12-08): seven things and all forty-two, the question and the
 * summary at 915 x 411 and 640 x 360 (the forty-two at 800 x 360 and 595 x 360 too, on the question by night too), and the summary's forty-two
 * in Croatian at twice the text at 640 x 360. The JVM's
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
        mode: Mode? = null,
        choice: ScaleChoice = ScaleChoice.DEFAULT,
        progress: ScaleProgress = ScaleProgress(mapOf(KeyScale(key) to 3)),
    ): ScaleUiState = scalesUiState(
        key = key, mode = mode, span = span, played = played, misses = misses, over = over, summaryUp = over, firstTries = firstTries,
        progress = progress, startProgress = ScaleProgress(mapOf(KeyScale(key) to 2)), choice = choice,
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
        page: ScaleKind? = null,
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
            if (page != null) {
                // The four pictures come first: let them compose before their tile is tapped.
                compose.mainClock.advanceTimeBy(500)
                compose.onNodeWithTag("scale_tile_${page.name}").performClick()
            }
        }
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
    private fun picture(name: String, size: DpSize, scales: ScaleUiState, locale: Locale = Locale.ENGLISH, fontScale: Float = 1f, openPicker: Boolean = false, night: Boolean = false) =
        save(name, size, scales, locale, fontScale, openPicker, night)

    /** A phone on its side, by its window (915 x 411, 800 x 360, 640 x 360 are the ones the layout is drawn for), Pick open on [page] if asked. */
    private fun sideways(
        name: String,
        phone: Phone,
        scales: ScaleUiState,
        locale: Locale = Locale.ENGLISH,
        fontScale: Float = 1f,
        openPicker: Boolean = false,
        night: Boolean = false,
        page: ScaleKind? = null,
    ) = save(name, DpSize.Zero, scales, locale, fontScale, openPicker, night, phone, page)

    private val d = ScaleKey.D_MAJOR
    private val design = DpSize(412.dp, 855.dp)
    private val tab = DpSize(412.dp, 692.dp)
    private val narrow = DpSize(360.dp, 640.dp)
    private val minimum = DpSize(411.dp, 602.dp)

    private val gScale = KeyScale(ScaleKey.G_MAJOR)

    /**
     * What Pick's pictures have chosen, as the approved drawing has it: the scales of G (learned), D (three fifths), A, E, F, A minor and E
     * minor (two), the arpeggio of G (one), the chromatic scale from G, no seventh; the G major scale over a twelfth.
     */
    private val someKeys = ScaleChoice(
        listOf(ScaleKey.G_MAJOR, ScaleKey.D_MAJOR, ScaleKey.A_MAJOR, ScaleKey.E_MAJOR, ScaleKey.F_MAJOR, ScaleKey.A_MINOR, ScaleKey.E_MINOR)
            .mapTo(mutableSetOf<ScaleItem>(), ::KeyScale) + KeyArpeggio(ScaleKey.G_MAJOR) + ChromaticScale.FROM_G,
        setOf(Mode.NATURAL_MINOR, Mode.HARMONIC_MINOR), mapOf(gScale to Span.TWELFTH),
    )
    private val someProgress = ScaleProgress(
        mapOf(KeyScale(ScaleKey.G_MAJOR) to 5, KeyScale(ScaleKey.D_MAJOR) to 3, KeyScale(ScaleKey.E_MINOR) to 2, KeyArpeggio(ScaleKey.G_MAJOR) to 1),
    )

    /** Pick open on [page] (its four pictures with none), the round under it G major's. */
    private fun pick(name: String, size: DpSize, page: ScaleKind? = null, locale: Locale = Locale.ENGLISH, fontScale: Float = 1f, night: Boolean = false) =
        save(name, size, state(ScaleKey.G_MAJOR, span = someKeys.rangeOf(gScale), choice = someKeys, progress = someProgress), locale, fontScale, openPicker = true, night = night, page = page)

    private val narrowMinimum = DpSize(360.dp, 602.dp)

    @Test fun pictures_412x692() = pick("pick-pictures-412x692", tab)

    @Test fun pictures_411x602() = pick("pick-pictures-411x602", minimum)

    @Test fun pictures_360x640() = pick("pick-pictures-360x640", narrow)

    @Test fun pictures_croatian_360x602() = pick("pick-pictures-croatian-360x602", narrowMinimum, locale = Locale.forLanguageTag("hr"))

    @Test fun pictures_twice_the_text_english_360x640() = pick("pick-pictures-twice-the-text-english-360x640", narrow, fontScale = 2f)

    @Test fun pictures_twice_the_text_croatian_360x640() = pick("pick-pictures-twice-the-text-croatian-360x640", narrow, locale = Locale.forLanguageTag("hr"), fontScale = 2f)

    @Test fun pictures_night_412x692() = pick("pick-pictures-night-412x692", tab, night = true)

    @Test fun page_scales_412x692() = pick("pick-scales-412x692", tab, ScaleKind.SCALE)

    @Test fun page_scales_411x602() = pick("pick-scales-411x602", minimum, ScaleKind.SCALE)

    @Test fun page_scales_360x640() = pick("pick-scales-360x640", narrow, ScaleKind.SCALE)

    @Test fun page_scales_croatian_360x602() = pick("pick-scales-croatian-360x602", narrowMinimum, ScaleKind.SCALE, Locale.forLanguageTag("hr"))

    @Test fun page_scales_twice_the_text_english_360x640() = pick("pick-scales-twice-the-text-english-360x640", narrow, ScaleKind.SCALE, fontScale = 2f)

    @Test fun page_scales_twice_the_text_croatian_360x640() =
        pick("pick-scales-twice-the-text-croatian-360x640", narrow, ScaleKind.SCALE, Locale.forLanguageTag("hr"), fontScale = 2f)

    @Test fun page_arpeggios_412x692() = pick("pick-arpeggios-412x692", tab, ScaleKind.ARPEGGIO)

    @Test fun page_arpeggios_411x602() = pick("pick-arpeggios-411x602", minimum, ScaleKind.ARPEGGIO)

    @Test fun page_arpeggios_360x640() = pick("pick-arpeggios-360x640", narrow, ScaleKind.ARPEGGIO)

    @Test fun page_arpeggios_twice_the_text_english_360x640() = pick("pick-arpeggios-twice-the-text-english-360x640", narrow, ScaleKind.ARPEGGIO, fontScale = 2f)

    @Test fun page_arpeggios_twice_the_text_croatian_360x640() =
        pick("pick-arpeggios-twice-the-text-croatian-360x640", narrow, ScaleKind.ARPEGGIO, Locale.forLanguageTag("hr"), fontScale = 2f)

    @Test fun page_chromatic_412x692() = pick("pick-chromatic-412x692", tab, ScaleKind.CHROMATIC)

    @Test fun page_chromatic_411x602() = pick("pick-chromatic-411x602", minimum, ScaleKind.CHROMATIC)

    @Test fun page_chromatic_360x640() = pick("pick-chromatic-360x640", narrow, ScaleKind.CHROMATIC)

    @Test fun page_chromatic_twice_the_text_english_360x640() = pick("pick-chromatic-twice-the-text-english-360x640", narrow, ScaleKind.CHROMATIC, fontScale = 2f)

    @Test fun page_chromatic_twice_the_text_croatian_360x640() =
        pick("pick-chromatic-twice-the-text-croatian-360x640", narrow, ScaleKind.CHROMATIC, Locale.forLanguageTag("hr"), fontScale = 2f)

    @Test fun page_sevenths_412x692() = pick("pick-sevenths-412x692", tab, ScaleKind.SEVENTH)

    @Test fun page_sevenths_411x602() = pick("pick-sevenths-411x602", minimum, ScaleKind.SEVENTH)

    @Test fun page_sevenths_360x640() = pick("pick-sevenths-360x640", narrow, ScaleKind.SEVENTH)

    @Test fun page_sevenths_twice_the_text_english_360x640() = pick("pick-sevenths-twice-the-text-english-360x640", narrow, ScaleKind.SEVENTH, fontScale = 2f)

    @Test fun page_sevenths_twice_the_text_croatian_360x640() =
        pick("pick-sevenths-twice-the-text-croatian-360x640", narrow, ScaleKind.SEVENTH, Locale.forLanguageTag("hr"), fontScale = 2f)

    /** The Pick word on a 360 dp phone in Croatian (its rounded end, 2026-12-04; the tray's word since 2026-12-08), at the text's size and at twice it. */
    @Test fun pick_word_croatian_360x640() = picture("pick-word-croatian-360x640", narrow, state(d, played = 3, progress = someProgress), Locale.forLanguageTag("hr"))

    @Test fun pick_word_croatian_twice_the_text_360x640() =
        picture("pick-word-croatian-twice-the-text-360x640", narrow, state(d, played = 3, progress = someProgress), Locale.forLanguageTag("hr"), fontScale = 2f)

    /** Pick with one key's scale (a fresh install), five and seven keys, at the tab's own size: since 2026-12-08 the tray, a bead for every key. */
    private fun keys(vararg keys: ScaleKey) = ScaleChoice.DEFAULT.copy(items = keys.mapTo(mutableSetOf(), ::KeyScale))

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

    /** Seven keys whose labels are the widest, in Croatian (the final review of 2026-12-03): beads B, Es, As, fis, d, g and c on the tray. */
    @Test fun pick_seven_keys_croatian_es_fis_412x692() = picture(
        "pick-seven-keys-croatian-es-fis-412x692", tab,
        state(
            d, played = 3, progress = someProgress,
            choice = keys(ScaleKey.B_FLAT_MAJOR, ScaleKey.E_FLAT_MAJOR, ScaleKey.A_FLAT_MAJOR, ScaleKey.F_SHARP_MINOR, ScaleKey.D_MINOR, ScaleKey.G_MINOR, ScaleKey.C_MINOR),
        ),
        Locale.forLanguageTag("hr"),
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
        "twice-the-text-croatian-360x640", narrow, state(ScaleKey.F_SHARP_MINOR, played = 3, mode = Mode.HARMONIC_MINOR), Locale.forLanguageTag("hr"), fontScale = 2f,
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

    private val pickerState get() = state(ScaleKey.G_MAJOR, span = someKeys.rangeOf(gScale), choice = someKeys, progress = someProgress)

    // Pick on its side (2026-12-04, spec `2026-12-04-scales-lighter-pick-design.md`, "Pick"): the four pictures in one row, the Scales page
    // and the Sevenths page at the three phones and the cutout's 595 x 360; at 640 x 360 also in Croatian at twice the text; the
    // Arpeggios and Chromatic pages at 640 x 360; the four pictures by night.
    private val cutout = Phone(595, 360)

    @Test fun sideways_pictures_915x411() = sideways("sideways-pictures-915x411", wide, pickerState, openPicker = true)

    @Test fun sideways_pictures_800x360() = sideways("sideways-pictures-800x360", middle, pickerState, openPicker = true)

    @Test fun sideways_pictures_640x360() = sideways("sideways-pictures-640x360", least, pickerState, openPicker = true)

    @Test fun sideways_pictures_595x360() = sideways("sideways-pictures-595x360", cutout, pickerState, openPicker = true)

    @Test fun sideways_pictures_twice_the_text_croatian_640x360() =
        sideways("sideways-pictures-twice-the-text-croatian-640x360", least, pickerState, Locale.forLanguageTag("hr"), fontScale = 2f, openPicker = true)

    @Test fun sideways_pictures_night_640x360() = sideways("sideways-pictures-night-640x360", least, pickerState, openPicker = true, night = true)

    @Test fun sideways_page_scales_915x411() = sideways("sideways-page-scales-915x411", wide, pickerState, openPicker = true, page = ScaleKind.SCALE)

    @Test fun sideways_page_scales_800x360() = sideways("sideways-page-scales-800x360", middle, pickerState, openPicker = true, page = ScaleKind.SCALE)

    @Test fun sideways_page_scales_640x360() = sideways("sideways-page-scales-640x360", least, pickerState, openPicker = true, page = ScaleKind.SCALE)

    @Test fun sideways_page_scales_595x360() = sideways("sideways-page-scales-595x360", cutout, pickerState, openPicker = true, page = ScaleKind.SCALE)

    @Test fun sideways_page_scales_twice_the_text_croatian_640x360() = sideways(
        "sideways-page-scales-twice-the-text-croatian-640x360", least, pickerState, Locale.forLanguageTag("hr"), fontScale = 2f, openPicker = true, page = ScaleKind.SCALE,
    )

    @Test fun sideways_page_sevenths_915x411() = sideways("sideways-page-sevenths-915x411", wide, pickerState, openPicker = true, page = ScaleKind.SEVENTH)

    @Test fun sideways_page_sevenths_800x360() = sideways("sideways-page-sevenths-800x360", middle, pickerState, openPicker = true, page = ScaleKind.SEVENTH)

    @Test fun sideways_page_sevenths_640x360() = sideways("sideways-page-sevenths-640x360", least, pickerState, openPicker = true, page = ScaleKind.SEVENTH)

    @Test fun sideways_page_sevenths_595x360() = sideways("sideways-page-sevenths-595x360", cutout, pickerState, openPicker = true, page = ScaleKind.SEVENTH)

    @Test fun sideways_page_sevenths_twice_the_text_croatian_640x360() = sideways(
        "sideways-page-sevenths-twice-the-text-croatian-640x360", least, pickerState, Locale.forLanguageTag("hr"), fontScale = 2f, openPicker = true, page = ScaleKind.SEVENTH,
    )

    @Test fun sideways_page_arpeggios_640x360() = sideways("sideways-page-arpeggios-640x360", least, pickerState, openPicker = true, page = ScaleKind.ARPEGGIO)

    @Test fun sideways_page_chromatic_640x360() = sideways("sideways-page-chromatic-640x360", least, pickerState, openPicker = true, page = ScaleKind.CHROMATIC)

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

    // Pick as the tray (2026-12-08, spec `2026-12-08-scales-bigger-staff-and-pick-tray-design.md`, "The hero row upright" and "The tray"):
    // seven things, thirteen and all forty-two, D major's round ringed, at the tab's own 412 x 692 by day and by night and at 360 x 640 in
    // English and in Croatian; thirteen in Croatian at twice the text; and the summary with the forty-two at the tab's least height.
    private fun tray(name: String, size: DpSize, choice: ScaleChoice, locale: Locale = Locale.ENGLISH, fontScale: Float = 1f, night: Boolean = false, over: Boolean = false) =
        picture(name, size, state(d, played = 9, over = over, firstTries = if (over) 26 else null, choice = choice, progress = someProgress), locale, fontScale, night = night)

    private val croatian = Locale.forLanguageTag("hr")

    @Test fun tray_seven_412x692() = tray("tray-seven-412x692", tab, sevenThings)

    @Test fun tray_seven_night_412x692() = tray("tray-seven-night-412x692", tab, sevenThings, night = true)

    @Test fun tray_seven_360x640() = tray("tray-seven-360x640", narrow, sevenThings)

    @Test fun tray_seven_croatian_360x640() = tray("tray-seven-croatian-360x640", narrow, sevenThings, croatian)

    @Test fun tray_thirteen_412x692() = tray("tray-thirteen-412x692", tab, thirteenThings)

    @Test fun tray_thirteen_night_412x692() = tray("tray-thirteen-night-412x692", tab, thirteenThings, night = true)

    @Test fun tray_thirteen_360x640() = tray("tray-thirteen-360x640", narrow, thirteenThings)

    @Test fun tray_thirteen_croatian_360x640() = tray("tray-thirteen-croatian-360x640", narrow, thirteenThings, croatian)

    @Test fun tray_thirteen_croatian_twice_the_text_360x640() = tray("tray-thirteen-croatian-twice-the-text-360x640", narrow, thirteenThings, croatian, fontScale = 2f)

    @Test fun tray_everything_412x692() = tray("tray-everything-412x692", tab, everyThing)

    @Test fun tray_everything_night_412x692() = tray("tray-everything-night-412x692", tab, everyThing, night = true)

    @Test fun tray_everything_360x640() = tray("tray-everything-360x640", narrow, everyThing)

    @Test fun tray_everything_croatian_360x640() = tray("tray-everything-croatian-360x640", narrow, everyThing, croatian)

    @Test fun tray_everything_summary_411x602() = tray("tray-everything-summary-411x602", minimum, everyThing, over = true)

    // Pick in the column's corner on a phone's side (2026-12-08, "A phone on its side"): seven things and all forty-two, D major's round ringed,
    // the question and the summary at the phones the layout is drawn for and the cutout's 595 x 360; the summary's forty-two at 640 x 360 in
    // Croatian at twice the text, and the question's by night.
    private fun corner(name: String, phone: Phone, choice: ScaleChoice, over: Boolean = false, locale: Locale = Locale.ENGLISH, fontScale: Float = 1f, night: Boolean = false) =
        sideways(name, phone, state(d, played = 9, over = over, firstTries = if (over) 26 else null, choice = choice, progress = someProgress), locale, fontScale, night = night)

    @Test fun corner_seven_question_915x411() = corner("corner-seven-question-915x411", wide, sevenThings)

    @Test fun corner_seven_question_640x360() = corner("corner-seven-question-640x360", least, sevenThings)

    @Test fun corner_everything_question_915x411() = corner("corner-everything-question-915x411", wide, everyThing)

    @Test fun corner_everything_question_800x360() = corner("corner-everything-question-800x360", middle, everyThing)

    @Test fun corner_everything_question_640x360() = corner("corner-everything-question-640x360", least, everyThing)

    @Test fun corner_everything_question_595x360() = corner("corner-everything-question-595x360", cutout, everyThing)

    @Test fun corner_everything_question_night_640x360() = corner("corner-everything-question-night-640x360", least, everyThing, night = true)

    @Test fun corner_seven_summary_915x411() = corner("corner-seven-summary-915x411", wide, sevenThings, over = true)

    @Test fun corner_seven_summary_640x360() = corner("corner-seven-summary-640x360", least, sevenThings, over = true)

    @Test fun corner_everything_summary_915x411() = corner("corner-everything-summary-915x411", wide, everyThing, over = true)

    @Test fun corner_everything_summary_640x360() = corner("corner-everything-summary-640x360", least, everyThing, over = true)

    @Test fun corner_everything_summary_595x360() = corner("corner-everything-summary-595x360", cutout, everyThing, over = true)

    @Test fun corner_everything_summary_croatian_twice_the_text_640x360() =
        corner("corner-everything-summary-croatian-twice-the-text-640x360", least, everyThing, over = true, locale = croatian, fontScale = 2f)
}
