// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.ui.unit.isSpecified
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.listen.TunerAdvice
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.notes.ChromaticScale
import hr.bertlab.fluteassistant.domain.notes.HoldLine
import hr.bertlab.fluteassistant.domain.notes.KeyArpeggio
import hr.bertlab.fluteassistant.domain.notes.KeyScale
import hr.bertlab.fluteassistant.domain.notes.NotesGame
import hr.bertlab.fluteassistant.domain.notes.ScaleKey
import hr.bertlab.fluteassistant.domain.notes.SeventhChord
import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.scales.Span
import hr.bertlab.fluteassistant.domain.score.Letter
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.playback.summary
import hr.bertlab.fluteassistant.ui.APP_LOCALES
import hr.bertlab.fluteassistant.ui.notes.scaleItemLabel
import hr.bertlab.fluteassistant.ui.notes.scaleKeyInTitle
import hr.bertlab.fluteassistant.ui.notes.scaleKeyLabel
import hr.bertlab.fluteassistant.ui.notes.scaleRangeWords
import hr.bertlab.fluteassistant.ui.notes.scaleSpokenName
import hr.bertlab.fluteassistant.ui.notes.scaleTitle
import hr.bertlab.fluteassistant.ui.theme.NoteLetterColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class LabelsTest {

    /** [locale]'s resources at the text size [fontScale], the normal one unless told. */
    private fun resources(locale: Locale, fontScale: Float = 1f): Resources = resourcesIn(locale, fontScale)

    /** The four languages added on 2026-12-17: English and Croatian are asserted word for word, these are read from their own resources. */
    private val newLanguages = APP_LOCALES.filter { it.language != "en" && it.language != "hr" }

    /**
     * [id] in each of the four languages added on 2026-12-17: there and not blank, not the English a missing string falls back to, and
     * leading with the English's emoji (the emoji is part of the word). The words themselves are read from the resources, never typed.
     */
    private fun assertOwnWords(@StringRes id: Int) {
        val english = resources(Locale.ENGLISH).getString(id)
        val emoji = english.substringBefore(' ').takeIf { lead -> lead.none { it.isLetterOrDigit() } }
        for (locale in newLanguages) {
            val own = resources(locale).getString(id)
            assertTrue("${locale.language}: string $id is blank", own.isNotBlank())
            assertFalse("${locale.language}: string $id has no words of its own: $own", own == english)
            if (emoji != null) assertTrue("${locale.language}: \"$own\" does not start with $emoji", own.startsWith(emoji))
        }
    }

    /**
     * The gap before the octave figure is 2 dp at any text size: 2 sp at the normal one, as it always was, and less at a larger one,
     * so a name sized in dp is as wide at twice the text (2026-12-17, four more languages: "Sol³" read "So l³" at 2×).
     */
    @Test
    fun the_gap_before_the_octave_figure_is_2_dp_at_any_text_size() {
        for ((scale, gap) in listOf(1f to 2f, 1.3f to 2f / 1.3f, 2f to 1f)) for (locale in APP_LOCALES) {
            val tag = locale.language
            val text = noteText(resources(locale, scale), Pitch(Letter.G, 0, 4))
            val spacing = text.spanStyles.map { it.item.letterSpacing }.single { it.isSpecified }
            assertTrue("$tag $scale x: in sp", spacing.isSp)
            assertEquals("$tag $scale x: the gap", gap, spacing.value, 0.0001f)
        }
    }

    @Test
    fun the_summary_is_the_tempo_and_the_bar() {
        val config = MetronomeConfig(bpm = 120)
        for (locale in APP_LOCALES) assertEquals(locale.language, "120 BPM · 4/4", config.summary(resources(locale)))
    }

    @Test
    fun note_names_follow_the_locale() {
        // English: scientific pitch notation. Croatian musicians use the German names (H for
        // B, B for B flat) and the music-school octaves (c1 is middle C).
        assertEquals("B4", noteLabel(resources(Locale.ENGLISH), 71))
        assertEquals("B♭4", noteLabel(resources(Locale.ENGLISH), 70))
        assertEquals("C4", noteLabel(resources(Locale.ENGLISH), 60))
        assertEquals("C7", noteLabel(resources(Locale.ENGLISH), 96))
        assertEquals("h1", noteLabel(resources(Locale.forLanguageTag("hr")), 71))
        assertEquals("b1", noteLabel(resources(Locale.forLanguageTag("hr")), 70))
    }

    @Test
    fun croatian_octaves_follow_the_music_school_convention() {
        val hr = resources(Locale.forLanguageTag("hr"))
        assertEquals("c1", noteLabel(hr, 60))
        assertEquals("cis1", noteLabel(hr, 61))
        assertEquals("c3", noteLabel(hr, 84))
        assertEquals("c4", noteLabel(hr, 96))
        assertEquals("h", noteLabel(hr, 59))
        assertEquals("c", noteLabel(hr, 48))
        assertEquals("H", noteLabel(hr, 47))
        assertEquals("C", noteLabel(hr, 36))
        assertEquals("C1", noteLabel(hr, 24))
    }

    @Test
    fun the_octave_figure_splits_off_for_raising() {
        assertEquals("B♭" to "4", noteLabelParts(resources(Locale.ENGLISH), 70))
        assertEquals("c" to "1", noteLabelParts(resources(Locale.forLanguageTag("hr")), 60))
        assertEquals("h" to "", noteLabelParts(resources(Locale.forLanguageTag("hr")), 59))
        assertEquals("C" to "1", noteLabelParts(resources(Locale.forLanguageTag("hr")), 24))
        assertEquals("c" to "1", noteLabelParts(resources(Locale.GERMAN), 60))
        for (tag in listOf("es", "it", "fr")) {
            assertEquals("Do" to "3", noteLabelParts(resources(Locale.forLanguageTag(tag)), 60))
            assertEquals("Do" to "−1", noteLabelParts(resources(Locale.forLanguageTag(tag)), 24))
        }
    }

    @Test
    fun german_names_are_the_croatian_ones() {
        val de = resources(Locale.GERMAN)
        assertEquals("c1", noteLabel(de, 60))
        assertEquals("h", noteLabel(de, 59))
        assertEquals("fis2", noteLabel(de, 78))
        assertEquals("b1", noteLabel(de, 70))
    }

    @Test
    fun fixed_do_names_and_franco_belgian_octaves() {
        // Spain, Italy and France name notes by fixed do and number octaves Franco-Belgian: middle C is Do3, with no
        // octave 0 (the user's pick, 2026-12-17).
        for (tag in listOf("es", "it", "fr")) {
            val r = resources(Locale.forLanguageTag(tag))
            val re = if (tag == "fr") "Ré" else "Re"
            assertEquals(tag, "Do3", noteLabel(r, 60))
            assertEquals(tag, "La3", noteLabel(r, 69))
            assertEquals(tag, "Fa♯4", noteLabel(r, 78))
            assertEquals(tag, "Si♭3", noteLabel(r, 70))
            assertEquals(tag, "Do6", noteLabel(r, 96))
            assertEquals(tag, "Do1", noteLabel(r, 36))
            assertEquals(tag, "Do−1", noteLabel(r, 24))
            assertEquals(tag, "La−2", noteLabel(r, 21))
            assertEquals(tag, "${re}4", noteLabel(r, 74))
            assertEquals(tag, "$re♯4", noteLabel(r, Pitch(Letter.D, 1, 5)))
        }
    }

    @Test
    fun a_note_takes_its_letter_color_and_a_sharp_the_letter_below() {
        assertEquals(NoteLetterColors[0], noteColor(60)) // C4
        assertEquals(NoteLetterColors[0], noteColor(61)) // C♯4
        assertEquals(NoteLetterColors[0], noteColor(84)) // C6, any octave
        assertEquals(NoteLetterColors[6], noteColor(70)) // B♭4 (b1 in Croatian), on B since 2026-11-16
        assertEquals(NoteLetterColors[6], noteColor(71)) // B4, H in Croatian
    }

    @Test
    fun notes_games_are_named() {
        // The emoji is part of the word, so the pill draws none of its own.
        assertEquals("🔎 Find", resources(Locale.ENGLISH).getString(NotesGame.FIND.labelRes()))
        assertEquals("👂 Hear", resources(Locale.ENGLISH).getString(NotesGame.HEAR.labelRes()))
        assertEquals("🔎 Nađi", resources(Locale.forLanguageTag("hr")).getString(NotesGame.FIND.labelRes()))
        assertEquals("👂 Slušaj", resources(Locale.forLanguageTag("hr")).getString(NotesGame.HEAR.labelRes()))
        // The scales game's tile (2026-12-03).
        assertEquals("🪜 Scales", resources(Locale.ENGLISH).getString(NotesGame.SCALES.labelRes()))
        assertEquals("🪜 Ljestvice", resources(Locale.forLanguageTag("hr")).getString(NotesGame.SCALES.labelRes()))
        assertEquals(R.string.scales_game, NotesGame.SCALES.labelRes())
        // The four languages added on 2026-12-17: every tile's word is there, its own and led by its emoji.
        NotesGame.entries.forEach { assertOwnWords(it.labelRes()) }
    }

    /**
     * Hold's words (2026-11-28): the pill, its three lines of its own, and what a screen reader hears of a balloon, in every language
     * (English and Croatian word for word; the four added on 2026-12-17 from their own resources).
     */
    @Test
    fun the_hold_words_exist_in_every_language() {
        val en = resources(Locale.ENGLISH)
        val hr = resources(Locale.forLanguageTag("hr"))
        assertEquals("🎈 Hold", en.getString(NotesGame.HOLD.labelRes()))
        assertEquals("🎈 Drži", hr.getString(NotesGame.HOLD.labelRes()))
        assertEquals(
            listOf("🎈 Play and hold", "🍃 Soft and steady", "😮‍💨 Breathe in"),
            listOf(HoldLine.PLAY, HoldLine.STEADY, HoldLine.BREATHE).map { en.getString(holdLineRes(it)) },
        )
        assertEquals(
            listOf("🎈 Sviraj i drži", "🍃 Nježno i mirno", "😮‍💨 Udahni"),
            listOf(HoldLine.PLAY, HoldLine.STEADY, HoldLine.BREATHE).map { hr.getString(holdLineRes(it)) },
        )
        assertEquals("Balloon for G4", en.getString(R.string.hold_balloon, "G4"))
        assertEquals("Balon za g1", hr.getString(R.string.hold_balloon, "g1"))
        assertEquals("G4, balloon popped", en.getString(R.string.note_flown, "G4"))
        assertEquals("g1, balon je puknuo", hr.getString(R.string.note_flown, "g1"))
        // The tuner's and Listen to me's words where they say the same, and 💨 never while she holds.
        assertEquals(R.string.notes_correct, holdLineRes(HoldLine.DONE))
        assertEquals(R.string.advice_out_of_air, holdLineRes(HoldLine.OUT_OF_AIR))
        assertFalse("💨" in en.getString(holdLineRes(HoldLine.STEADY)))
        for (locale in APP_LOCALES) {
            val res = resources(locale)
            HoldLine.entries.forEach { line ->
                assertTrue("$line in ${locale.language}", res.getString(holdLineRes(line)).isNotBlank())
            }
            assertTrue("${locale.language}: the balloon's name has its note", "G4" in res.getString(R.string.hold_balloon, "G4"))
            assertTrue("${locale.language}: the popped balloon's line has its note", "G4" in res.getString(R.string.note_flown, "G4"))
        }
        listOf(NotesGame.HOLD.labelRes(), R.string.hold_play, R.string.hold_steady, R.string.hold_breathe, R.string.hold_balloon, R.string.note_flown)
            .forEach { assertOwnWords(it) }
    }

    private fun Resources.words(vararg ids: Int): List<String> = ids.map { getString(it) }

    /**
     * Every word the scales game added (2026-12-03), as the spec has it, in both languages, and both key arrays at seventeen
     * entries in [ScaleKey] order. The Croatian is the spec's where the spec gave it (the tile, the line, the rows, the ranges,
     * the keys) and Claude's elsewhere, until the user has read it: the title forms "D-dur" and "e-mol, prirodna", and the staff's
     * spoken name (`ui/notes/DESIGN.md`, "Strings"; the chips "Ljestvica" and "Akord" went with the row Play on 2026-12-04).
     */
    @Test
    fun scales_words_are_the_spec_s_in_both_languages() {
        val en = resources(Locale.ENGLISH)
        val hr = resources(Locale.forLanguageTag("hr"))

        // The tile, the staff's spoken name (a scale's and an arpeggio's) and the one line (a %1$s is where the note goes: `noteInWords`).
        val line = intArrayOf(
            R.string.scales_game, R.string.scale_staff, R.string.scale_staff_arpeggio, R.string.scale_start, R.string.scale_next,
            R.string.scale_try_again, R.string.scale_this_one, R.string.scale_done,
        )
        assertEquals(
            listOf("🪜 Scales", "Your scale", "Your arpeggio", $$"🪈 Start on %1$s", "❓ Play the next note", "👀 Try again", $$"👀 This one: %1$s", "🎉 That's it!"),
            en.words(*line),
        )
        assertEquals(
            listOf("🪜 Ljestvice", "Tvoja ljestvica", "Tvoj akord", $$"🪈 Kreni od %1$s", "❓ Odsviraj sljedeću notu", "👀 Pokušaj ponovno", $$"👀 Ova: %1$s", "🎉 To je to!"),
            hr.words(*line),
        )

        // The stickers' labels.
        val labels = intArrayOf(R.string.scale_row_major, R.string.scale_row_minor, R.string.scale_row_forms)
        assertEquals(listOf("Major", "Minor", "Minor as"), en.words(*labels))
        assertEquals(listOf("Dur", "Mol", "Mol kao"), hr.words(*labels))

        // The minor's forms (the chips of Minor as) and the ranges (the name button's second line), in words: the tab shows no figure.
        val formsAndRanges = intArrayOf(
            R.string.scale_form_natural, R.string.scale_form_harmonic, R.string.scale_form_melodic,
            R.string.scale_span_octave, R.string.scale_span_twelfth, R.string.scale_span_two_octaves,
        )
        assertEquals(listOf("natural", "harmonic", "melodic", "one octave", "a twelfth", "two octaves"), en.words(*formsAndRanges))
        assertEquals(listOf("prirodna", "harmonijska", "melodijska", "jedna oktava", "duodecima", "dvije oktave"), hr.words(*formsAndRanges))

        // The seventeen keys, in ScaleKey's order: a sticker's and a bead's label (a minor in small letters) and the key in a
        // title, each worked out from its tonic's note name as the app spells a note (B♭, never A♯; Croatian Es, As, h).
        assertEquals(17, ScaleKey.entries.size)
        val label = { res: Resources -> ScaleKey.entries.map { scaleKeyLabel(res, it) } }
        val titled = { res: Resources -> ScaleKey.entries.map { scaleKeyInTitle(res, it) } }
        assertEquals(listOf("C", "G", "D", "A", "E", "F", "B♭", "E♭", "A♭", "a", "e", "b", "f♯", "d", "g", "c", "f"), label(en))
        assertEquals(listOf("C", "G", "D", "A", "E", "F", "B♭", "E♭", "A♭", "A", "E", "B", "F♯", "D", "G", "C", "F"), titled(en))
        val croatianKeys = listOf("C", "G", "D", "A", "E", "F", "B", "Es", "As", "a", "e", "h", "fis", "d", "g", "c", "f")
        assertEquals(croatianKeys, label(hr))
        assertEquals("Croatian names a key the same way on a sticker and in a title", croatianKeys, titled(hr))
        // A bead says its key's whole label (the final review of 2026-12-03): with its first letter alone E and E♭, A and A♭
        // majors and f and f♯ minors were one bead, one color and one letter, which a color-blind child could not tell
        // apart, and B♭ read "B". So no two keys share a label, in any language.
        for (locale in APP_LOCALES) {
            assertEquals("every key its own label in ${locale.language}", ScaleKey.entries.size, label(resources(locale)).toSet().size)
        }

        // The hero row's name of the scale, put together as `scaleTitle` does.
        val key = { res: Resources, k: ScaleKey -> scaleKeyInTitle(res, k) }
        assertEquals("D major", en.getString(R.string.scale_title_major, key(en, ScaleKey.D_MAJOR)))
        assertEquals("D-dur", hr.getString(R.string.scale_title_major, key(hr, ScaleKey.D_MAJOR)))
        assertEquals("B♭ major", en.getString(R.string.scale_title_major, key(en, ScaleKey.B_FLAT_MAJOR)))
        assertEquals("Es-dur", hr.getString(R.string.scale_title_major, key(hr, ScaleKey.E_FLAT_MAJOR)))
        assertEquals("F♯ minor", en.getString(R.string.scale_title_minor, key(en, ScaleKey.F_SHARP_MINOR)))
        assertEquals("fis-mol", hr.getString(R.string.scale_title_minor, key(hr, ScaleKey.F_SHARP_MINOR)))
        assertEquals(
            "E minor, harmonic",
            en.getString(R.string.scale_title_minor_form, key(en, ScaleKey.E_MINOR), en.getString(R.string.scale_form_harmonic)),
        )
        assertEquals(
            "e-mol, harmonijska",
            hr.getString(R.string.scale_title_minor_form, key(hr, ScaleKey.E_MINOR), hr.getString(R.string.scale_form_harmonic)),
        )
        assertEquals(
            "e-mol, prirodna",
            hr.getString(R.string.scale_title_minor_form, key(hr, ScaleKey.E_MINOR), hr.getString(R.string.scale_form_natural)),
        )

        // The same titles as `scaleTitle` makes them for a thing (2026-12-04): a scale's with its form, an arpeggio's never.
        assertEquals("E minor, harmonic", scaleTitle(en, KeyScale(ScaleKey.E_MINOR), Mode.HARMONIC_MINOR))
        assertEquals("e-mol, harmonijska", scaleTitle(hr, KeyScale(ScaleKey.E_MINOR), Mode.HARMONIC_MINOR))
        assertEquals("E minor", scaleTitle(en, KeyArpeggio(ScaleKey.E_MINOR), Mode.HARMONIC_MINOR))
        assertEquals("Es-dur", scaleTitle(hr, KeyArpeggio(ScaleKey.E_FLAT_MAJOR)))
        assertEquals("D major", scaleTitle(en, KeyScale(ScaleKey.D_MAJOR), Mode.MAJOR))
        assertEquals("a key's scale and its arpeggio share a label", "f♯", scaleItemLabel(en, KeyArpeggio(ScaleKey.F_SHARP_MINOR)))
        assertEquals("fis", scaleItemLabel(hr, KeyScale(ScaleKey.F_SHARP_MINOR)))
    }

    /**
     * The title of F♯ minor in each language, from its tonic and the language's word for minor: Croatian and German write the tonic
     * small and join the word to it ("fis-mol", "fis-Moll"), English and the fixed do languages write it capital before the word
     * ("F♯ minor", "Fa♯ menor", "Fa♯ minore", "Fa♯ mineur"). The exact titles are the glossaries' (`scale_title_minor`, and whether the
     * tonic is small in a title, `scale_minor_small_in_title`).
     */
    @Test
    fun minor_titles_follow_each_language() {
        val titles = mapOf("en" to "F♯ minor", "hr" to "fis-mol", "de" to "fis-Moll", "es" to "Fa♯ menor", "it" to "Fa♯ minore", "fr" to "Fa♯ mineur")
        assertEquals("a language was added or dropped: put its title here", APP_LOCALES.map { it.language }.toSet(), titles.keys)
        for (locale in APP_LOCALES) {
            assertEquals(locale.language, titles.getValue(locale.language), scaleTitle(resources(locale), KeyScale(ScaleKey.F_SHARP_MINOR)))
        }
    }

    /**
     * The eight things of 2026-12-04, the chromatic scales and the sevenths (spec `2026-12-04-scales-lighter-pick-design.md`): each
     * sticker's and bead's label, the note on it, capital with its sign (Croatian Cis, B, Es), and its title, the note small in
     * Croatian but for the dominant's key ("Kromatska od cis", "Septakord u B-duru", "Septakord od es").
     */
    @Test
    fun the_chromatic_scales_and_the_sevenths_are_named_in_both_languages() {
        val en = resources(Locale.ENGLISH)
        val hr = resources(Locale.forLanguageTag("hr"))
        val eight = ChromaticScale.entries + SeventhChord.entries

        assertEquals(listOf("G", "D", "C♯", "F", "G", "A", "B♭", "E♭"), eight.map { scaleItemLabel(en, it) })
        assertEquals(listOf("G", "D", "Cis", "F", "G", "A", "B", "Es"), eight.map { scaleItemLabel(hr, it) })
        assertEquals(
            listOf(
                "Chromatic from G", "Chromatic from D", "Chromatic from C♯", "Chromatic from F",
                "Seventh in G", "Seventh in A", "Seventh in B♭", "Seventh from E♭",
            ),
            eight.map { scaleTitle(en, it) },
        )
        assertEquals(
            listOf(
                "Kromatska od g", "Kromatska od d", "Kromatska od cis", "Kromatska od f",
                "Septakord u G-duru", "Septakord u A-duru", "Septakord u B-duru", "Septakord od es",
            ),
            eight.map { scaleTitle(hr, it) },
        )
        assertEquals("a form changes no chromatic scale's title", "Chromatic from G", scaleTitle(en, ChromaticScale.FROM_G, Mode.HARMONIC_MINOR))
    }

    /**
     * The name button's words (2026-12-04, spec `2026-12-04-scales-lighter-pick-design.md`, "How far"): its second line, the range's
     * words and for a seventh its kind before them ("dominant, two octaves" / "dominantni, dvije oktave"), what a screen reader hears
     * its click do ("Go further" / "Idi dalje"), and a thing's spoken name, the title, an arpeggio's with the word (2026-12-04: with the
     * title alone a key's scale sticker and its arpeggio's were both "E minor"), heard and never shown.
     */
    @Test
    fun the_name_buttons_words_are_the_specs_in_both_languages() {
        val en = resources(Locale.ENGLISH)
        val hr = resources(Locale.forLanguageTag("hr"))

        assertEquals("Go further", en.getString(R.string.scale_further))
        assertEquals("Idi dalje", hr.getString(R.string.scale_further))
        assertEquals(listOf("dominant", "diminished"), en.words(R.string.scale_seventh_dominant, R.string.scale_seventh_diminished))
        assertEquals(listOf("dominantni", "smanjeni"), hr.words(R.string.scale_seventh_dominant, R.string.scale_seventh_diminished))

        // The second line: a range in words, a seventh's kind before it.
        assertEquals("one octave", scaleRangeWords(en, KeyScale(ScaleKey.G_MAJOR), Span.OCTAVE))
        assertEquals("duodecima", scaleRangeWords(hr, KeyScale(ScaleKey.E_MINOR), Span.TWELFTH))
        assertEquals("two octaves", scaleRangeWords(en, KeyArpeggio(ScaleKey.D_MAJOR), Span.TWO_OCTAVES))
        assertEquals("a twelfth", scaleRangeWords(en, ChromaticScale.FROM_C_SHARP, Span.TWELFTH))
        assertEquals("dominant, two octaves", scaleRangeWords(en, SeventhChord.DOMINANT_IN_G, Span.TWO_OCTAVES))
        assertEquals("dominantni, dvije oktave", scaleRangeWords(hr, SeventhChord.DOMINANT_IN_G, Span.TWO_OCTAVES))
        assertEquals("dominant, one octave", scaleRangeWords(en, SeventhChord.DOMINANT_IN_B_FLAT, Span.OCTAVE))
        assertEquals("diminished, two octaves", scaleRangeWords(en, SeventhChord.DIMINISHED_FROM_E_FLAT, Span.TWO_OCTAVES))
        assertEquals("smanjeni, jedna oktava", scaleRangeWords(hr, SeventhChord.DIMINISHED_FROM_E_FLAT, Span.OCTAVE))

        // The spoken name: an arpeggio's says so, everything else is its title.
        assertEquals("G major arpeggio", scaleSpokenName(en, KeyArpeggio(ScaleKey.G_MAJOR)))
        assertEquals("G-dur, akord", scaleSpokenName(hr, KeyArpeggio(ScaleKey.G_MAJOR)))
        assertEquals("E minor arpeggio", scaleSpokenName(en, KeyArpeggio(ScaleKey.E_MINOR), Mode.HARMONIC_MINOR))
        assertEquals("fis-mol, akord", scaleSpokenName(hr, KeyArpeggio(ScaleKey.F_SHARP_MINOR)))
        assertEquals("G major", scaleSpokenName(en, KeyScale(ScaleKey.G_MAJOR)))
        assertEquals("e-mol", scaleSpokenName(hr, KeyScale(ScaleKey.E_MINOR)))
        assertEquals("E minor, harmonic", scaleSpokenName(en, KeyScale(ScaleKey.E_MINOR), Mode.HARMONIC_MINOR))
        assertEquals("Chromatic from C♯", scaleSpokenName(en, ChromaticScale.FROM_C_SHARP))
        assertEquals("Septakord od es", scaleSpokenName(hr, SeventhChord.DIMINISHED_FROM_E_FLAT))
    }

    /**
     * The four pictures and the stickers (2026-12-04, spec `2026-12-04-scales-lighter-pick-design.md`, "Pick"): the title, each tile's
     * emoji and word, which is its stickers' title too, and the labels over the short pages' lines, in both languages as the spec words them.
     */
    @Test
    fun the_four_pictures_and_the_stickers_are_the_specs_words_in_both_languages() {
        val en = resources(Locale.ENGLISH)
        val hr = resources(Locale.forLanguageTag("hr"))
        val pictures = intArrayOf(
            R.string.scales_pick_title, R.string.scale_kind_scales, R.string.scale_kind_arpeggios, R.string.scale_kind_chromatic,
            R.string.scale_kind_sevenths,
        )
        assertEquals(listOf("🎒 What shall we play?", "🪜 Scales", "🔺 Arpeggios", "🌈 Chromatic", "🔻 Sevenths"), en.words(*pictures))
        assertEquals(listOf("🎒 Što sviramo?", "🪜 Ljestvice", "🔺 Akordi", "🌈 Kromatske", "🔻 Septakordi"), hr.words(*pictures))
        val labels = intArrayOf(R.string.scale_row_start_on, R.string.scale_row_dominant_in, R.string.scale_row_diminished_on)
        assertEquals(listOf("Start on", "Dominant, in", "Diminished, start on"), en.words(*labels))
        assertEquals(listOf("Kreni od", "Dominantni, u", "Smanjeni, kreni od"), hr.words(*labels))
    }

    /** The ⬅️'s names in the scales game, one step back each (2026-12-22), in the app's order of languages. */
    @Test
    fun the_way_back_in_the_scales_game_is_named_in_every_language() {
        val words = mapOf(
            "en" to "Back to the stickers", "hr" to "Natrag na naljepnice", "de" to "Zurück zu den Stickern",
            "es" to "Volver a las pegatinas", "it" to "Torna agli adesivi", "fr" to "Retour aux autocollants",
        )
        assertEquals(words, APP_LOCALES.associate { it.language to resources(it).getString(R.string.back_to_stickers) })
        val pictures = mapOf(
            "en" to "Back to the pictures", "hr" to "Natrag na slike", "de" to "Zurück zu den Bildern",
            "es" to "Volver a los dibujos", "it" to "Torna alle immagini", "fr" to "Retour aux images",
        )
        assertEquals(pictures, APP_LOCALES.associate { it.language to resources(it).getString(R.string.back_to_pictures) })
    }

    /**
     * No scales string is missing its words in any language (a missing one falls back to the English, silently): each differs from
     * the English, but for the one that only joins parts of a name ("%1$s, %2$s"), which has no word of its own in most languages (it
     * must still keep both places for its parts), and Spanish's "natural", the English
     * word too.
     */
    @Test
    fun every_scales_string_has_its_own_words_in_every_language() {
        val en = resources(Locale.ENGLISH)
        val scales = R.string::class.java.fields.filter { it.name.startsWith("scale") }
        assertEquals("a scales string was added or dropped: put it in the spec's words above", 36, scales.size)
        assertEquals(listOf($$"%1$s, %2$s", $$"%1$s, %2$s"), listOf(en, resources(Locale.forLanguageTag("hr"))).map { it.getString(R.string.scale_name_parts) })
        val joiners = setOf(R.string.scale_name_parts)
        for (locale in APP_LOCALES) {
            val res = resources(locale)
            val tag = locale.language
            for (field in scales) {
                val id = field.getInt(null)
                assertTrue("${field.name} is empty in $tag", res.getString(id).isNotBlank())
                if (id in joiners) {
                    assertTrue("${field.name} in $tag keeps a place for each part: ${res.getString(id)}", $$"%1$s" in res.getString(id) && $$"%2$s" in res.getString(id))
                    continue
                }
                if (tag == "en" || (tag == "es" && id == R.string.scale_form_natural)) continue
                assertFalse("${field.name} has no words of its own in $tag: ${res.getString(id)}", en.getString(id) == res.getString(id))
            }
        }
    }

    @Test
    fun other_system_languages_fall_back_to_english() {
        assertEquals("🔎 Find", resources(Locale.forLanguageTag("pt")).getString(NotesGame.FIND.labelRes()))
        assertEquals("👂 Hear", resources(Locale.JAPANESE).getString(NotesGame.HEAR.labelRes()))
    }

    /** The words of "feedback, not stars" (2026-11-14), in every language (English and Croatian word for word, the rest from their resources). */
    @Test
    fun the_feedback_words_speak_every_language() {
        val en = resources(Locale.ENGLISH)
        val hr = resources(Locale.forLanguageTag("hr"))
        assertEquals("⏳ Too short, hold longer", en.getString(R.string.advice_hold_longer))
        assertEquals("⏳ Prekratko, drži dulje", hr.getString(R.string.advice_hold_longer))
        val marks = listOf(R.string.flute_mark_high, R.string.flute_mark_low, R.string.flute_mark_short)
        assertEquals(listOf("too high", "too low", "let go too early"), marks.map(en::getString))
        assertEquals(listOf("previsoko", "prenisko", "prekratko"), marks.map(hr::getString))
        assertEquals("the tuner's own words", R.string.too_high, TunerAdvice.TOO_HIGH.labelRes())
        assertEquals(R.string.too_low, TunerAdvice.TOO_LOW.labelRes())
        (listOf(R.string.advice_hold_longer) + marks).forEach { assertOwnWords(it) }
    }

    @Test
    fun the_join_line_reads_in_every_language() {
        val en = resources(Locale.ENGLISH)
        val hr = resources(Locale.forLanguageTag("hr"))
        assertEquals("✂️ Join them, no tongue", en.getString(TunerAdvice.JOIN.labelRes()!!))
        assertEquals("✂️ Poveži ih, bez jezika", hr.getString(TunerAdvice.JOIN.labelRes()!!))
        assertOwnWords(TunerAdvice.JOIN.labelRes()!!)
    }

    @Test
    fun the_beat_lines_read_in_every_language() {
        val en = resources(Locale.ENGLISH)
        val hr = resources(Locale.forLanguageTag("hr"))
        assertEquals("⬅️ Wait for the tick", en.getString(TunerAdvice.WAIT_FOR_TICK.labelRes()!!))
        assertEquals("⬅️ Pričekaj otkucaj", hr.getString(TunerAdvice.WAIT_FOR_TICK.labelRes()!!))
        assertEquals("➡️ A little sooner", en.getString(TunerAdvice.SOONER.labelRes()!!))
        assertEquals("➡️ Malo ranije", hr.getString(TunerAdvice.SOONER.labelRes()!!))
        listOf(TunerAdvice.WAIT_FOR_TICK, TunerAdvice.SOONER).forEach { assertOwnWords(it.labelRes()!!) }
    }

    @Test
    fun a_note_name_has_no_octave_and_follows_the_language() {
        val en = resources(Locale.ENGLISH)
        val hr = resources(Locale.forLanguageTag("hr"))
        assertEquals("C♯", noteName(en, 1))
        assertEquals("B♭", noteName(en, 10))
        assertEquals("B", noteName(en, 11))
        assertEquals("Cis", noteName(hr, 1))
        assertEquals("B", noteName(hr, 10))
        assertEquals("H", noteName(hr, 11))
        assertEquals(noteName(en, 1), noteName(en, 13))
        // All twelve, in the app's one spelling (C♯ E♭ F♯ G♯ B♭): each is its letter's natural, sharp or flat name.
        assertEquals(listOf("C", "C♯", "D", "E♭", "E", "F", "F♯", "G", "G♯", "A", "B♭", "B"), (0..11).map { noteName(en, it) })
        assertEquals(listOf("C", "Cis", "D", "Es", "E", "F", "Fis", "G", "Gis", "A", "B", "H"), (0..11).map { noteName(hr, it) })
    }

    @Test
    fun the_black_notes_are_spelled_as_flute_music_writes_them() {
        // Since 2026-11-16 (sharps and flats on the flute): one spelling for the app, C♯ E♭ F♯ G♯ B♭.
        val en = resources(Locale.ENGLISH)
        val hr = resources(Locale.forLanguageTag("hr"))
        assertEquals(listOf("C♯4", "E♭4", "F♯4", "G♯4", "B♭4"), listOf(61, 63, 66, 68, 70).map { noteLabel(en, it) })
        assertEquals(listOf("cis1", "es1", "fis1", "gis1", "b1", "h1"), listOf(61, 63, 66, 68, 70, 71).map { noteLabel(hr, it) })
    }

    /** Since 2026-12-02: a note from a file keeps its own spelling, named as written (spec `2026-12-02-file-spelling-reading-design.md`). */
    @Test
    fun a_spelled_note_is_named_as_written() {
        val en = resources(Locale.ENGLISH)
        val hr = resources(Locale.forLanguageTag("hr"))
        val spelled = listOf(
            Pitch(Letter.D, 1, 5), Pitch(Letter.A, 1, 4), Pitch(Letter.E, 1, 5), Pitch(Letter.B, 1, 4), Pitch(Letter.D, -1, 5),
            Pitch(Letter.G, -1, 4), Pitch(Letter.A, -1, 4), Pitch(Letter.C, -1, 6), Pitch(Letter.F, -1, 5),
        )
        assertEquals(listOf("D♯5", "A♯4", "E♯5", "B♯4", "D♭5", "G♭4", "A♭4", "C♭6", "F♭5"), spelled.map { noteLabel(en, it) })
        assertEquals(listOf("dis2", "ais1", "eis2", "his1", "des2", "ges1", "as1", "ces3", "fes2"), spelled.map { noteLabel(hr, it) })
    }

    @Test
    fun the_spelled_twins_agree_with_the_midi_ones_for_the_apps_notes() {
        for (locale in APP_LOCALES) {
            val res = resources(locale)
            for (midi in 36..96) {
                assertEquals("$locale $midi", noteLabel(res, midi), noteLabel(res, Pitch.of(midi)))
                assertEquals("$locale $midi", noteLabelParts(res, midi), noteLabelParts(res, Pitch.of(midi)))
                assertEquals("$midi", noteColor(midi), noteColor(Pitch.of(midi)))
            }
        }
    }

    @Test
    fun a_spelled_note_takes_its_own_letters_color() {
        assertEquals(NoteLetterColors[1], noteColor(Pitch(Letter.D, 1, 5)))
        assertEquals(NoteLetterColors[5], noteColor(Pitch(Letter.A, -1, 4)))
        assertEquals(NoteLetterColors[2], noteColor(Pitch(Letter.E, 1, 5)))
    }

    @Test
    fun a_black_note_takes_its_own_letters_color() {
        for ((black, white) in listOf(61 to 60, 63 to 64, 66 to 65, 68 to 67, 70 to 71)) {
            assertEquals("$black", noteColor(white), noteColor(black))
        }
    }
}
