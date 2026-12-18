// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// The tune library's letters, like a dictionary's: each language's own alphabet in its own order
// (Croatian has Č Ć Dž Đ Lj Nj Š Ž and no Q W X Y, Spanish has Ñ), the letter a title is filed under, and the
// titles sorted as that language sorts them (Intl.Collator; Node and browsers ship full ICU).

import type { Lang } from '../i18n';

const ALPHABETS: Record<Lang, string[]> = {
  en: [...'ABCDEFGHIJKLMNOPQRSTUVWXYZ'],
  hr: ['A', 'B', 'C', 'Č', 'Ć', 'D', 'Dž', 'Đ', 'E', 'F', 'G', 'H', 'I', 'J', 'K', 'L', 'Lj', 'M', 'N', 'Nj', 'O', 'P', 'R', 'S', 'Š', 'T', 'U', 'V', 'Z', 'Ž'],
  // Spanish files Ñ as a letter of its own after N; German, Italian and French file Ä, É, Ü under A, E, U.
  es: [...'ABCDEFGHIJKLMNÑOPQRSTUVWXYZ'],
  it: [...'ABCDEFGHIJKLMNOPQRSTUVWXYZ'],
  de: [...'ABCDEFGHIJKLMNOPQRSTUVWXYZ'],
  fr: [...'ABCDEFGHIJKLMNOPQRSTUVWXYZ'],
};

/** The two-letter letters a Croatian title can start with. */
const DIGRAPHS: Partial<Record<Lang, string[]>> = { hr: ['Dž', 'Lj', 'Nj'] };

/** Letters with no decomposition into a base letter and a mark. */
const FOLDS: Record<string, string> = { Đ: 'D', Ø: 'O', Ł: 'L' };

const withoutMarks = (letter: string) =>
  (FOLDS[letter] ?? letter).normalize('NFD').replace(/\p{M}/gu, '').normalize('NFC');

/** The letter a title is filed under: its first letter, a digraph where the language has one, accents dropped where the alphabet has no such letter. */
export function initialOf(title: string, lang: Lang): string {
  const text = title.normalize('NFC');
  const start = text.search(/\p{L}/u);
  if (start < 0) return '#';
  const pair = text.slice(start, start + 2).toLocaleLowerCase(lang);
  const digraph = DIGRAPHS[lang]?.find((d) => d.toLocaleLowerCase(lang) === pair);
  if (digraph) return digraph;
  const letter = text[start].toLocaleUpperCase(lang);
  return ALPHABETS[lang].includes(letter) ? letter : withoutMarks(letter);
}

/** The language's alphabet plus any other first letter its titles have (an English title's W on the Croatian page), in the language's order. */
export function lettersFor(lang: Lang, initials: Iterable<string>): string[] {
  const collator = new Intl.Collator(lang);
  return [...new Set([...ALPHABETS[lang], ...initials])].sort(collator.compare);
}

export function sortTitles<T extends { title: string }>(items: T[], lang: Lang): T[] {
  const collator = new Intl.Collator(lang);
  return [...items].sort((a, b) => collator.compare(a.title, b.title));
}
