// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui

import java.util.Locale

/** Test helper: the app's six languages (since 2026-12-17), English first, as the flags stand. */
internal val APP_LOCALES: List<Locale> = listOf("en", "hr", "de", "es", "it", "fr").map(Locale::forLanguageTag)
