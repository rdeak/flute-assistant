// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.AnnotatedString
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.score.Letter
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.ui.APP_LOCALES
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

/**
 * [noteInWords] (2026-12-03, from the flute's "Get ready" and the scales game's lines): the words of a string with a note in
 * them, the note named as it is written with its octave figure small and raised. The flute and the scales game say a note
 * through it, so what a screen reader reads and what the screen shows are pinned here, in both languages, apart from either tab.
 */
@RunWith(AndroidJUnit4::class)
class NoteInWordsTest {

    @get:Rule
    val compose = createComposeRule()

    private class Ask(val locale: Locale, val format: Int, val pitch: Pitch)

    private var ask by mutableStateOf<Ask?>(null)
    private var made: AnnotatedString? = null
    private var shown = false

    /** [noteInWords] of [format] and [pitch], made in a composition in [locale] (one composition a test, asked again each time). */
    private fun words(locale: Locale, format: Int, pitch: Pitch): AnnotatedString {
        ask = Ask(locale, format, pitch)
        if (!shown) {
            shown = true
            compose.setContent {
                ask?.let { each -> LocaleProvider(each.locale) { made = noteInWords(each.format, each.pitch) } }
            }
        }
        compose.waitForIdle()
        return checkNotNull(made)
    }

    /** The spans that raise a figure: where the text has the octave's figure, and nowhere else. */
    private fun raised(text: AnnotatedString): List<String> =
        text.spanStyles.filter { it.item.baselineShift != null }.map { text.text.substring(it.start, it.end) }

    private val croatian = Locale.forLanguageTag("hr")

    /** The app's words in [language]: what a test asks of a language it has no typed copy of is read here, never typed. */
    private fun resources(language: Locale): Resources {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val configuration = Configuration(base.resources.configuration).apply { setLocales(LocaleList(language)) }
        return base.createConfigurationContext(configuration).resources
    }

    @Test
    fun a_note_stands_where_the_string_has_it_in_english() {
        assertEquals("🪈 Start on G4", words(Locale.ENGLISH, R.string.scale_start, Pitch(Letter.G, 0, 4)).text)
        assertEquals("🪈 Get ready: B♭4", words(Locale.ENGLISH, R.string.flute_ready_prompt, Pitch(Letter.B, -1, 4)).text)
    }

    @Test
    fun a_note_stands_where_the_string_has_it_in_croatian_with_the_music_schools_octave() {
        assertEquals("🪈 Kreni od g1", words(croatian, R.string.scale_start, Pitch(Letter.G, 0, 4)).text)
        assertEquals("🪈 Kreni od c1", words(croatian, R.string.scale_start, Pitch(Letter.C, 0, 4)).text)
        assertEquals("👀 Ova: fis2", words(croatian, R.string.scale_this_one, Pitch(Letter.F, 1, 5)).text)
    }

    /**
     * In every language, the four added on 2026-12-17 too: the string takes the note's name as that language writes it (read from its own
     * resources: Croatian's "g1", the fixed do's "Sol3", "Do−1" under the staff), and the part that is raised and small is the octave
     * figure alone, whole, however many characters it has, and nothing at all for a note that has none ("g" is G3 in Croatian).
     */
    @Test
    fun a_note_stands_where_the_string_has_it_in_every_language() {
        val notes = listOf(
            Pitch(Letter.G, 0, 4), Pitch(Letter.F, 1, 5), Pitch(Letter.B, -1, 4), Pitch(Letter.C, 0, 1), Pitch(Letter.G, 0, 3),
        )
        for (language in APP_LOCALES) {
            val res = resources(language)
            for (note in notes) {
                val made = words(language, R.string.scale_start, note)
                val case = "${language.language}, $note"
                assertEquals(case, res.getString(R.string.scale_start, noteLabel(res, note)), made.text)
                assertEquals(case, listOf(noteLabelParts(res, note).second).filter { it.isNotEmpty() }, raised(made))
            }
        }
    }

    /** The words after the note stay after it, and the words before stay before it (a placeholder at the start of the string). */
    @Test
    fun the_words_on_both_sides_of_the_note_are_kept() {
        val g4 = Pitch(Letter.G, 0, 4)
        assertEquals("G4 major", words(Locale.ENGLISH, R.string.scale_title_major, g4).text)
        assertEquals("g1-dur", words(croatian, R.string.scale_title_major, g4).text)
        assertEquals(listOf("4"), raised(words(Locale.ENGLISH, R.string.scale_title_major, g4)))
    }

    /** A note from a file keeps its own spelling (since 2026-12-02): D♯ is "D♯", never E♭, in the words as in the name. */
    @Test
    fun a_written_note_keeps_its_own_spelling_in_both_languages() {
        val dSharp = Pitch(Letter.D, 1, 5)
        assertEquals("👀 This one: D♯5", words(Locale.ENGLISH, R.string.scale_this_one, dSharp).text)
        assertEquals("👀 Ova: dis2", words(croatian, R.string.scale_this_one, dSharp).text)
        assertEquals("🪈 Pripremi se: dis2", words(croatian, R.string.flute_ready_prompt, dSharp).text)
        val aFlat = Pitch(Letter.A, -1, 4)
        assertEquals("🪈 Start on A♭4", words(Locale.ENGLISH, R.string.scale_start, aFlat).text)
        assertEquals("🪈 Kreni od as1", words(croatian, R.string.scale_start, aFlat).text)
        val bSharp = Pitch(Letter.B, 1, 4)
        assertEquals("👀 This one: B♯4", words(Locale.ENGLISH, R.string.scale_this_one, bSharp).text)
        assertEquals("👀 Ova: his1", words(croatian, R.string.scale_this_one, bSharp).text)
    }

    /** The octave figure, and only it, is raised and small: "4" in "G4", "5" in "F♯5", "1" in Croatian "g1". */
    @Test
    fun the_octave_figure_is_raised_and_nothing_else_is() {
        assertEquals(listOf("4"), raised(words(Locale.ENGLISH, R.string.scale_start, Pitch(Letter.G, 0, 4))))
        assertEquals(listOf("5"), raised(words(Locale.ENGLISH, R.string.scale_this_one, Pitch(Letter.F, 1, 5))))
        assertEquals(listOf("1"), raised(words(croatian, R.string.scale_start, Pitch(Letter.G, 0, 4))))
        assertEquals(listOf("2"), raised(words(croatian, R.string.scale_this_one, Pitch(Letter.D, 1, 5))))
        val span = words(Locale.ENGLISH, R.string.scale_start, Pitch(Letter.G, 0, 4)).spanStyles.single { it.item.baselineShift != null }
        assertEquals("the figure is the last character of the line", "🪈 Start on G4".length, span.end)
        assertTrue("and it is smaller than the letter", span.item.fontSize.value < 1f)
    }

    /** A note below the music school's first octave has no figure in Croatian ("g" is G3): nothing is raised, and the words are whole. */
    @Test
    fun a_note_with_no_octave_figure_raises_nothing() {
        val low = words(croatian, R.string.scale_start, Pitch(Letter.G, 0, 3))
        assertEquals("🪈 Kreni od g", low.text)
        assertEquals(emptyList<String>(), raised(low))
    }

    /** What a screen reader reads is the plain words, the figure in line with the letter: it is the same character, only drawn small. */
    @Test
    fun a_screen_reader_reads_the_plain_words_with_the_figure_in_line() {
        val plain = words(Locale.ENGLISH, R.string.scale_this_one, Pitch(Letter.F, 1, 5)).text
        assertEquals("This one: F♯5", spokenWords(plain))
    }
}
