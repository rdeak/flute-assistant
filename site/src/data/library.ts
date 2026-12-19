// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// The tune library's rules that are not about one tune: the list itself (title, letter, level,
// length, address), the gate that keeps an unsourced or unreadable tune off the site, the count's
// words, the alphabet's rows, and the CSS that filters the page with no script.
//
// The filters are two groups of radio inputs (#lv0..#lv3 for the level, #ln0..#ln3 for the length,
// 0 meaning All). Every row carries data-lv and data-ln; every letter section and every letter link
// carries data-k, the filter pairs at least one of its tunes fits ("f12": level 1 and medium length,
// "f00": All and All). `.tunes:has(#lvA:checked):has(#lnB:checked)` then hides what does not fit,
// and swaps a letter that no longer leads anywhere for its faded twin, which is not a link.
//
// Runtime imports carry `.ts` so Node's test runner can load this file as it is.

import { readTuneFacts, levelOf, lengthOf, type Level, type Length } from './tune-facts.ts';
import { initialOf, sortTitles } from './alphabet.ts';
import type { Lang, Strings } from '../i18n';
import type { TuneEntry } from './tunes';

export interface ListedTune {
  title: string;
  letter: string;
  level: Level;
  length: Length;
  href: string;
}

/** A filter choice: 0 is All. */
export type Choice = 0 | 1 | 2 | 3;
export const CHOICES: readonly Choice[] = [0, 1, 2, 3];

const FOLDER = 'public/musicxml';
const ENTRIES = 'src/data/tunes.ts';

/** A name the Mac may have stored decomposed (Finder), compared as the entries spell it. */
export const same = (name: string) => name.normalize('NFC');

export const isTuneFile = (name: string) => !name.startsWith('.') && name.endsWith('.musicxml');

/** A file's address on the site: in [folder] of `public/`, the tunes' unless told (the scales are in `scales`). */
export function hrefFor(file: string, folder = 'musicxml'): string {
  return `/${folder}/${encodeURIComponent(file)}`;
}

export function fits(tune: Pick<ListedTune, 'level' | 'length'>, level: Choice, length: Choice): boolean {
  return (level === 0 || tune.level === level) && (length === 0 || tune.length === length);
}

/** What keeps the library from being published, one sentence each: an empty list means it may be. */
export function checkEntries(files: string[], entries: TuneEntry[]): string[] {
  const problems: string[] = [];
  const listed = new Set<string>();
  for (const file of files) {
    if (file.startsWith('.')) continue;
    if (!isTuneFile(file)) problems.push(`${same(file)}: not a .musicxml file (${FOLDER} holds only tunes)`);
    else listed.add(same(file));
  }
  const seen = new Set<string>();
  for (const entry of entries) {
    const file = same(entry.file);
    if (seen.has(file)) {
      problems.push(`${file}: more than one entry in ${ENTRIES}`);
      continue;
    }
    seen.add(file);
    if (!listed.has(file)) problems.push(`${file}: an entry in ${ENTRIES} with no file in ${FOLDER}`);
    else if (entry.source.trim() === '') problems.push(`${file}: no source line (where the melody comes from and why it may be published)`);
  }
  for (const file of listed) {
    if (!seen.has(file)) problems.push(`${file}: no entry in ${ENTRIES}`);
  }
  return problems;
}

/**
 * Every tune file read and rated, sorted as the language sorts, and every problem the gate finds:
 * the entries' (checkEntries), a timewise score, and a file in which no note could be read.
 */
export function listTunes(
  files: { name: string; xml: string }[],
  entries: TuneEntry[],
  lang: Lang,
): { tunes: ListedTune[]; problems: string[] } {
  const problems = checkEntries(
    files.map((f) => f.name),
    entries,
  );
  const byFile = new Map(entries.map((e) => [same(e.file), e]));
  const tunes: ListedTune[] = [];
  for (const { name, xml } of files) {
    if (!isTuneFile(name)) continue;
    if (/<score-timewise[\s>]/.test(xml)) {
      problems.push(`${same(name)}: a timewise score; export it as partwise MusicXML`);
      continue;
    }
    const facts = readTuneFacts(xml);
    if (facts.notes === 0) {
      problems.push(`${same(name)}: no notes could be read (not MusicXML, or not UTF-8?)`);
      continue;
    }
    const entry = byFile.get(same(name));
    const title = entry?.title?.[lang] ?? entry?.title?.en ?? facts.title ?? same(name).replace(/\.musicxml$/, '');
    tunes.push({
      title,
      letter: initialOf(title, lang),
      level: entry?.level ?? levelOf(facts),
      length: lengthOf(facts),
      href: hrefFor(name),
    });
  }
  return { tunes: sortTitles(tunes, lang), problems };
}

type CountWords = Pick<Strings['tunes'], 'noun' | 'nounOf' | 'countAll' | 'countSome'>;

/**
 * "74 tunes", or with `shown` "5 of 74 tunes". The noun follows the total's plural form, and after
 * "of" its own (Croatian: "71 pjesma" but "5 od 71 pjesme").
 */
export function countText(words: CountWords, lang: Lang, total: number, shown?: number): string {
  const form = new Intl.PluralRules(lang).select(total) as keyof CountWords['noun'];
  if (shown === undefined) {
    const noun = words.noun[form] ?? words.noun.other;
    return words.countAll.replace('{total}', String(total)).replace('{noun}', noun);
  }
  const noun = words.nounOf[form] ?? words.nounOf.other;
  return words.countSome.replace('{n}', String(shown)).replace('{total}', String(total)).replace('{noun}', noun);
}

/**
 * The tune library's line for search results and link previews (and llms.txt): its `description` with {count}
 * as the count line says it ("87 tunes", "87 pjesama"), so the number is the list's and the noun is declined.
 */
export function describeLibrary(words: CountWords & Pick<Strings['tunes'], 'description'>, lang: Lang, total: number): string {
  return words.description.replace('{count}', countText(words, lang, total));
}

/** The alphabet in as few rows as fit: 13 letters to a row on a phone, 26 from 700 px. */
export function alphabetLayout(letters: number): { cols: number; rows: number; colsWide: number; rowsWide: number } {
  const rows = Math.ceil(letters / 13);
  const rowsWide = Math.ceil(letters / 26);
  return { cols: Math.ceil(letters / rows), rows, colsWide: Math.ceil(letters / rowsWide), rowsWide };
}

/** The filter pairs these tunes fit, space-separated and sorted, for a data-k attribute. */
export function comboTokens(tunes: Pick<ListedTune, 'level' | 'length'>[]): string {
  const tokens = new Set<string>();
  for (const { level, length } of tunes) {
    for (const a of [0, level]) for (const b of [0, length]) tokens.add(`f${a}${b}`);
  }
  return [...tokens].sort().join(' ');
}

export function filterCss(tunes: ListedTune[]): string {
  const rules: string[] = [];
  for (const a of CHOICES) {
    for (const b of CHOICES) {
      const sel = `.tunes:has(#lv${a}:checked):has(#ln${b}:checked)`;
      const pair = `f${a}${b}`;
      rules.push(`${sel} .count--${a}${b} { display: inline; }`);
      rules.push(`${sel} .letter:not([data-k~="${pair}"]) { display: none; }`);
      rules.push(`${sel} .abc a:not([data-k~="${pair}"]) { display: none; }`);
      rules.push(`${sel} .abc a:not([data-k~="${pair}"]) + .abc__off { display: grid; }`);
      // On All and All an empty list is an empty library, which "choose All" cannot help.
      if ((a !== 0 || b !== 0) && !tunes.some((t) => fits(t, a, b))) rules.push(`${sel} .tunes__empty { display: block; }`);
    }
  }
  for (const a of CHOICES.slice(1)) {
    rules.push(`.tunes:has(#lv${a}:checked) .tune-list li:not([data-lv="${a}"]) { display: none; }`);
    rules.push(`.tunes:has(#ln${a}:checked) .tune-list li:not([data-ln="${a}"]) { display: none; }`);
  }
  return rules.join('\n');
}
