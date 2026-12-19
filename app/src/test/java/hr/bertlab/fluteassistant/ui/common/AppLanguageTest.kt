// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class AppLanguageTest {

    @Test
    fun `croatian locales map to croatian`() {
        assertEquals(AppLanguage.CROATIAN, AppLanguage.fromLocale(Locale.forLanguageTag("hr")))
        assertEquals(AppLanguage.CROATIAN, AppLanguage.fromLocale(Locale.forLanguageTag("hr-HR")))
    }

    /** Since 2026-12-17, four more languages: each country's own locales map to its language. */
    @Test
    fun `spanish italian german and french locales map to theirs`() {
        val cases = mapOf(
            "es" to AppLanguage.SPANISH,
            "es-MX" to AppLanguage.SPANISH,
            "it" to AppLanguage.ITALIAN,
            "it-CH" to AppLanguage.ITALIAN,
            "de" to AppLanguage.GERMAN,
            "de-AT" to AppLanguage.GERMAN,
            "fr" to AppLanguage.FRENCH,
            "fr-CA" to AppLanguage.FRENCH,
        )
        cases.forEach { (tag, language) -> assertEquals(tag, language, AppLanguage.fromLocale(Locale.forLanguageTag(tag))) }
    }

    @Test
    fun `english and every unsupported language fall back to english`() {
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromLocale(Locale.ENGLISH))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromLocale(Locale.UK))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromLocale(Locale.forLanguageTag("pt")))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromLocale(Locale.ROOT))
    }

    /** The tags the platform takes, in the flags' order: 🇺🇸 🇭🇷 / 🇪🇸 🇮🇹 / 🇩🇪 🇫🇷 (the user's pick, 2026-12-17). */
    @Test
    fun `language tags are what the platform expects`() {
        assertEquals(listOf("en", "hr", "es", "it", "de", "fr"), AppLanguage.entries.map { it.tag })
    }
}
