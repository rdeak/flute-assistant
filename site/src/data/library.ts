// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// The tune library's rules that are not about one tune: the address a tune downloads from, the gate
// that keeps an unsourced tune off the site, and the CSS that filters the page with no script.
//
// The filters are two groups of radio inputs (#lv0..#lv3 for the level, #ln0..#ln3 for the length,
// 0 meaning All). Every row carries data-lv and data-ln; every letter section and every letter link
// carries data-k, the filter pairs at least one of its tunes fits ("f12": level 1 and medium length,
// "f00": All and All). `.tunes:has(#lvA:checked):has(#lnB:checked)` then hides what does not fit.

import type { Level, Length } from './tune-facts';
import type { TuneEntry } from './tunes';

export interface ListedTune {
  title: string;
  letter: string;
  level: Level;
  length: Length;
  href: string;
}

const FOLDER = 'public/musicxml';
const ENTRIES = 'src/data/tunes.ts';

export function hrefFor(file: string): string {
  return `/musicxml/${encodeURIComponent(file)}`;
}

/** What keeps the library from being published, one sentence each: an empty list means it may be. */
export function checkEntries(files: string[], entries: TuneEntry[]): string[] {
  const problems: string[] = [];
  const listed = new Set<string>();
  for (const file of files) {
    if (file.startsWith('.')) continue;
    if (!file.endsWith('.musicxml')) problems.push(`${file}: not a .musicxml file (${FOLDER} holds only tunes)`);
    else listed.add(file);
  }
  const seen = new Set<string>();
  for (const entry of entries) {
    if (seen.has(entry.file)) {
      problems.push(`${entry.file}: more than one entry in ${ENTRIES}`);
      continue;
    }
    seen.add(entry.file);
    if (!listed.has(entry.file)) problems.push(`${entry.file}: an entry in ${ENTRIES} with no file in ${FOLDER}`);
    else if (entry.source.trim() === '') problems.push(`${entry.file}: no source line (where the melody comes from and why it may be published)`);
  }
  for (const file of listed) {
    if (!seen.has(file)) problems.push(`${file}: no entry in ${ENTRIES}`);
  }
  return problems;
}

/** The filter pairs these tunes fit, space-separated and sorted, for a data-k attribute. */
export function comboTokens(tunes: Pick<ListedTune, 'level' | 'length'>[]): string {
  const tokens = new Set<string>();
  for (const { level, length } of tunes) {
    for (const a of [0, level]) for (const b of [0, length]) tokens.add(`f${a}${b}`);
  }
  return [...tokens].sort().join(' ');
}

const PICKS = [0, 1, 2, 3] as const;

export function filterCss(tunes: ListedTune[]): string {
  const rules: string[] = [];
  for (const a of PICKS) {
    for (const b of PICKS) {
      const sel = `.tunes:has(#lv${a}:checked):has(#ln${b}:checked)`;
      const pair = `f${a}${b}`;
      rules.push(`${sel} .count--${a}${b} { display: inline; }`);
      rules.push(`${sel} .letter:not([data-k~="${pair}"]) { display: none; }`);
      rules.push(`${sel} .abc a:not([data-k~="${pair}"]) { opacity: 0.3; pointer-events: none; }`);
      const fits = tunes.some((t) => (a === 0 || t.level === a) && (b === 0 || t.length === b));
      if (!fits) rules.push(`${sel} .tunes__empty { display: block; }`);
    }
  }
  for (const a of PICKS.slice(1)) {
    rules.push(`.tunes:has(#lv${a}:checked) .tune-list li:not([data-lv="${a}"]) { display: none; }`);
    rules.push(`.tunes:has(#ln${a}:checked) .tune-list li:not([data-ln="${a}"]) { display: none; }`);
  }
  return rules.join('\n');
}
