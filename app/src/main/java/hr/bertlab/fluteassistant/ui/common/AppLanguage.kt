// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import java.util.Locale

/**
 * The languages the app ships, as offered by the in-app switch. [tag] is the BCP 47 tag the
 * platform's per-app language setting takes; [flag] is what the switch shows and [endonym] what a
 * screen reader hears, so neither needs a translation (a child who cannot read the current language
 * still finds theirs).
 */
enum class AppLanguage(val tag: String, val flag: String, val endonym: String) {
    ENGLISH("en", "🇺🇸", "English"), // flag: United States
    CROATIAN("hr", "🇭🇷", "Hrvatski"), // flag: Croatia
    // Since 2026-12-17, in this order: the switch lists them two to a row, 🇺🇸 🇭🇷 / 🇪🇸 🇮🇹 / 🇩🇪 🇫🇷 (the user's pick).
    SPANISH("es", "🇪🇸", "Español"),
    ITALIAN("it", "🇮🇹", "Italiano"),
    GERMAN("de", "🇩🇪", "Deutsch"),
    FRENCH("fr", "🇫🇷", "Français"),
    ;

    companion object {
        /** The language the app shows for [locale]: the one whose [tag] is its language (es-MX is Spanish), else English, the fallback resources. */
        fun fromLocale(locale: Locale): AppLanguage = entries.firstOrNull { it.tag == locale.language } ?: ENGLISH
    }
}
