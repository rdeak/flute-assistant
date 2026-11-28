// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.listen.TunerAdvice
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.notes.HoldLine
import hr.bertlab.fluteassistant.domain.notes.NotesGame
import hr.bertlab.fluteassistant.playback.summary
import hr.bertlab.fluteassistant.ui.theme.NoteLetterColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class LabelsTest {

    private val base = InstrumentationRegistry.getInstrumentation().targetContext

    private fun resources(locale: Locale): Resources {
        val configuration = Configuration(base.resources.configuration).apply { setLocales(LocaleList(locale)) }
        return base.createConfigurationContext(configuration).resources
    }

    @Test
    fun the_summary_is_the_tempo_and_the_bar() {
        val config = MetronomeConfig(bpm = 120)
        assertEquals("120 BPM · 4/4", config.summary(resources(Locale.ENGLISH)))
        assertEquals("120 BPM · 4/4", config.summary(resources(Locale("hr"))))
    }

    @Test
    fun note_names_follow_the_locale() {
        // English: scientific pitch notation. Croatian musicians use the German names (H for
        // B, B for B flat) and the music-school octaves (c1 is middle C).
        assertEquals("B4", noteLabel(resources(Locale.ENGLISH), 71))
        assertEquals("B♭4", noteLabel(resources(Locale.ENGLISH), 70))
        assertEquals("C4", noteLabel(resources(Locale.ENGLISH), 60))
        assertEquals("C7", noteLabel(resources(Locale.ENGLISH), 96))
        assertEquals("h1", noteLabel(resources(Locale("hr")), 71))
        assertEquals("b1", noteLabel(resources(Locale("hr")), 70))
    }

    @Test
    fun croatian_octaves_follow_the_music_school_convention() {
        val hr = resources(Locale("hr"))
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
        assertEquals("c" to "1", noteLabelParts(resources(Locale("hr")), 60))
        assertEquals("h" to "", noteLabelParts(resources(Locale("hr")), 59))
        assertEquals("C" to "1", noteLabelParts(resources(Locale("hr")), 24))
    }

    @Test
    fun a_note_takes_its_letter_colour_and_a_sharp_the_letter_below() {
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
        assertEquals("🔎 Nađi", resources(Locale("hr")).getString(NotesGame.FIND.labelRes()))
        assertEquals("👂 Slušaj", resources(Locale("hr")).getString(NotesGame.HEAR.labelRes()))
    }

    /** Hold's words (2026-11-28): the pill, its three lines of its own, and what a screen reader hears of a balloon. */
    @Test
    fun the_hold_words_exist_in_both_languages() {
        val en = resources(Locale.ENGLISH)
        val hr = resources(Locale("hr"))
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
        assertEquals("G4, balloon flown", en.getString(R.string.note_flown, "G4"))
        assertEquals("g1, balon je poletio", hr.getString(R.string.note_flown, "g1"))
        // The tuner's and Listen to me's words where they say the same, and 💨 never while she holds.
        assertEquals(R.string.notes_correct, holdLineRes(HoldLine.DONE))
        assertEquals(R.string.advice_out_of_air, holdLineRes(HoldLine.OUT_OF_AIR))
        assertFalse("💨" in en.getString(holdLineRes(HoldLine.STEADY)))
        HoldLine.entries.forEach { line ->
            assertTrue("$line in English", en.getString(holdLineRes(line)).isNotBlank())
            assertTrue("$line in Croatian", hr.getString(holdLineRes(line)).isNotBlank())
        }
    }

    @Test
    fun other_system_languages_fall_back_to_english() {
        assertEquals("🔎 Find", resources(Locale.GERMAN).getString(NotesGame.FIND.labelRes()))
        assertEquals("👂 Hear", resources(Locale.FRENCH).getString(NotesGame.HEAR.labelRes()))
    }

    /** The words of "feedback, not stars" (2026-11-14), in both languages. */
    @Test
    fun the_feedback_words_speak_both_languages() {
        val en = resources(Locale.ENGLISH)
        val hr = resources(Locale("hr"))
        assertEquals("⏳ Too short, hold longer", en.getString(R.string.advice_hold_longer))
        assertEquals("⏳ Prekratko, drži dulje", hr.getString(R.string.advice_hold_longer))
        val marks = listOf(R.string.flute_mark_high, R.string.flute_mark_low, R.string.flute_mark_short)
        assertEquals(listOf("too high", "too low", "let go too early"), marks.map(en::getString))
        assertEquals(listOf("previsoko", "prenisko", "prekratko"), marks.map(hr::getString))
        assertEquals("the tuner's own words", R.string.too_high, TunerAdvice.TOO_HIGH.labelRes())
        assertEquals(R.string.too_low, TunerAdvice.TOO_LOW.labelRes())
    }

    @Test
    fun the_join_line_reads_in_both_languages() {
        val en = resources(Locale.ENGLISH)
        val hr = resources(Locale("hr"))
        assertEquals("✂️ Join them, no tongue", en.getString(TunerAdvice.JOIN.labelRes()!!))
        assertEquals("✂️ Poveži ih, bez jezika", hr.getString(TunerAdvice.JOIN.labelRes()!!))
    }

    @Test
    fun the_beat_lines_read_in_both_languages() {
        val en = resources(Locale.ENGLISH)
        val hr = resources(Locale("hr"))
        assertEquals("⬅️ Wait for the tick", en.getString(TunerAdvice.WAIT_FOR_TICK.labelRes()!!))
        assertEquals("⬅️ Pričekaj otkucaj", hr.getString(TunerAdvice.WAIT_FOR_TICK.labelRes()!!))
        assertEquals("➡️ A little sooner", en.getString(TunerAdvice.SOONER.labelRes()!!))
        assertEquals("➡️ Malo ranije", hr.getString(TunerAdvice.SOONER.labelRes()!!))
    }

    @Test
    fun a_note_name_has_no_octave_and_follows_the_language() {
        val en = resources(Locale.ENGLISH)
        val hr = resources(Locale("hr"))
        assertEquals("C♯", noteName(en, 1))
        assertEquals("B♭", noteName(en, 10))
        assertEquals("B", noteName(en, 11))
        assertEquals("Cis", noteName(hr, 1))
        assertEquals("B", noteName(hr, 10))
        assertEquals("H", noteName(hr, 11))
        assertEquals(noteName(en, 1), noteName(en, 13))
    }

    @Test
    fun the_black_notes_are_spelled_as_flute_music_writes_them() {
        // Since 2026-11-16 (sharps and flats on the flute): one spelling for the app, C♯ E♭ F♯ G♯ B♭.
        val en = resources(Locale.ENGLISH)
        val hr = resources(Locale("hr"))
        assertEquals(listOf("C♯4", "E♭4", "F♯4", "G♯4", "B♭4"), listOf(61, 63, 66, 68, 70).map { noteLabel(en, it) })
        assertEquals(listOf("cis1", "es1", "fis1", "gis1", "b1", "h1"), listOf(61, 63, 66, 68, 70, 71).map { noteLabel(hr, it) })
    }

    @Test
    fun a_black_note_takes_its_own_letters_colour() {
        for ((black, white) in listOf(61 to 60, 63 to 64, 66 to 65, 68 to 67, 70 to 71)) {
            assertEquals("$black", noteColor(white), noteColor(black))
        }
    }
}
