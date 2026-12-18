// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// Which language to offer a visitor (src/components/LanguageSuggest.astro): no imports, as the page's own script bundles it.

/**
 * The first of the browser's languages, lower case and cut at its hyphen (de-AT is de), that the page is in or offers;
 * undefined when that one is the page's own (the visitor reads it already) or none is.
 */
export function suggestedLanguage(browser: readonly string[], pageLang: string, offers: readonly string[]): string | undefined {
  const wanted = browser.map((l) => l.toLowerCase().split('-')[0]).find((code) => code === pageLang || offers.includes(code));
  return wanted === pageLang ? undefined : wanted;
}
