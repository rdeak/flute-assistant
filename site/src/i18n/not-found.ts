// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// Which language a missing page speaks first (src/pages/404.astro). A file of its own, sharing nothing with suggest.ts: a
// module two scripts share becomes files of its own, which every page would then load, where each is inlined today.

/** The language the address starts with (/de/...), else the browser's first that the site has; undefined when it has none. */
export function pageLanguage(path: string, browser: readonly string[], site: readonly string[]): string | undefined {
  const start = path.split('/')[1]?.toLowerCase();
  return [start, ...browser.map((l) => l.toLowerCase().split('-')[0])].find((code) => site.includes(code));
}
