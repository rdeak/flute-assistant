// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui

import java.util.Locale

/**
 * Test helper: the five tabs' words in the order they stand on the bar and the rail, in each of the app's languages
 * ([APP_LOCALES]; the four since 2026-12-17 from `docs/superpowers/specs/2026-12-17-four-more-languages-glossaries.md`).
 */
internal val TAB_WORDS = listOf("Tunes", "Metronome", "Tuner", "Notes", "Fingers")
internal val TAB_WORDS_HR = listOf("Pjesmice", "Metronom", "Štimer", "Note", "Grifovi")

private val TAB_WORDS_BY_LANGUAGE = mapOf(
    "en" to TAB_WORDS,
    "hr" to TAB_WORDS_HR,
    "de" to listOf("Lieder", "Metronom", "Stimmgerät", "Noten", "Griffe"),
    "es" to listOf("Canciones", "Metrónomo", "Afinador", "Notas", "Posiciones"),
    "it" to listOf("Canzoni", "Metronomo", "Accordatore", "Note", "Posizioni"),
    "fr" to listOf("Chansons", "Métronome", "Accordeur", "Notes", "Doigtés"),
)

internal fun tabWords(locale: Locale): List<String> = checkNotNull(TAB_WORDS_BY_LANGUAGE[locale.language]) { "no tab words for $locale" }
