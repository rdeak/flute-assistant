// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// The site's languages (since 2026-12-18 the app's six): the list every page builds from, the font file each needs,
// no page in the four left in English, and which language a visitor's browser asks for.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { existsSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
import { extendedLatin, langCodes, words, type Lang } from '../src/i18n/words.ts';
import { pageLanguage } from '../src/i18n/not-found.ts';
import { suggestedLanguage } from '../src/i18n/suggest.ts';
import { LISTING_LANGS } from '../scripts/listing-words.ts';

test("the site speaks the listing's languages, in the app's order", () => {
  assert.deepEqual([...langCodes], ['en', 'hr', 'es', 'it', 'de', 'fr']);
  assert.deepEqual([...langCodes].sort(), [...LISTING_LANGS].sort());
  assert.deepEqual(Object.keys(words), [...langCodes]);
  assert.deepEqual(Object.keys(extendedLatin), [...langCodes]);
});

// A language's privacy policy is a page of the site too (src/content.config.ts); privacy.test asks that each exists.
const policyText = (lang: Lang) => {
  const file = join(import.meta.dirname, '..', '..', 'docs', 'release', lang === 'en' ? 'privacy-policy.md' : `privacy-policy.${lang}.md`);
  return existsSync(file) ? readFileSync(file, 'utf8') : '';
};

// The two Nunito files' ranges (astro.config.mjs, scripts/chrome.ts). They overlap: œ (U+0153) and ı are in both, and the
// latin file, which every page loads, draws them; a page needs latin-ext only for a letter the latin file lacks (č ć đ š ž).
const latinFile = /[\u0000-\u00FF\u0131\u0152\u0153\u2000-\u206F\u2212]/u;
const latinExtFile = /[\u0100-\u02BA\u02BD-\u02C5\u02C7-\u02CC\u1E00-\u1E9F]/u;
const needsLatinExt = (text: string) => [...text].find((c) => latinExtFile.test(c) && !latinFile.test(c));

test('a language needs the latin-ext font file exactly when its words hold a letter only that file has', () => {
  for (const lang of langCodes) {
    const letter = needsLatinExt(JSON.stringify(words[lang]) + policyText(lang));
    assert.equal(extendedLatin[lang], letter !== undefined, `${lang}: ${letter ?? 'no such letter'}`);
  }
});

/** Every leaf string under a value, with its path ("faq.items.3.a"). */
function leaves(value: unknown, path = ''): [string, string][] {
  if (typeof value === 'string') return [[path, value]];
  if (value && typeof value === 'object') {
    return Object.entries(value).flatMap(([key, child]) => leaves(child, path ? `${path}.${key}` : key));
  }
  return [];
}

// What stays the same in every language: names, marks, placeholders, addresses, note letters and figures. A string left
// once these are taken out has no word in it.
const names = /Flute Assistant|MusicXML|TalkBack|Bertlab d\.o\.o\.|Google Play|Android|PEGI|https?:\/\/\S+|\S+@\S+|\{\w+\}/g;
const noWord = (text: string) => !/\p{L}{2,}/u.test(text.replace(names, ''));
// Words that are the same word in that language.
const sameWord: Partial<Record<Lang, string[]>> = {
  es: ['tunes.scales.natural'],
  it: ['tunes.scales.arpeggio'],
  fr: ['tabs.notes', 'footer.contact', 'who.parents.title'],
};

test('no word is left in English in the four', () => {
  const english = new Map(leaves(words.en));
  const left: string[] = [];
  for (const lang of ['es', 'it', 'de', 'fr'] as const) {
    const own = leaves(words[lang]);
    assert.deepEqual(own.map(([path]) => path), [...english.keys()], `${lang}: the same strings as English`);
    for (const [path, text] of own) {
      if (text !== english.get(path) || noWord(text) || sameWord[lang]?.includes(path)) continue;
      left.push(`${lang}: ${path} “${text}”`);
    }
  }
  assert.deepEqual(left, [], 'still English');
});

// A word left in English inside a translated sentence, which the test above cannot see. Only words none of the four has.
const englishWords = /\b(the|and|with|your|you|when|which|tunes?|child|children|screen|tap|notes? game|flute|book|bar|beat|staff)\b/giu;
// Where a word of the list is one of the language's own.
const ownWords: Partial<Record<Lang, RegExp>> = {};

test('no English word is left inside a sentence of the four', () => {
  for (const lang of ['es', 'it', 'de', 'fr'] as const) {
    const left = leaves(words[lang])
      .map(([path, text]): [string, string[]] => [path, text.replace(names, '').match(englishWords) ?? []])
      .flatMap(([path, found]) => found.filter((word) => !ownWords[lang]?.test(word)).map((word) => `${path}: ${word}`));
    assert.deepEqual(left, [], lang);
  }
});

test('the language a browser asks for, among the ones the page offers', () => {
  const others = (page: string) => langCodes.filter((code) => code !== page);
  assert.equal(suggestedLanguage(['de-AT'], 'en', others('en')), 'de');
  assert.equal(suggestedLanguage(['es-MX', 'en'], 'en', others('en')), 'es');
  assert.equal(suggestedLanguage(['fr-CA'], 'hr', others('hr')), 'fr');
  assert.equal(suggestedLanguage(['it-CH'], 'en', others('en')), 'it');
  assert.equal(suggestedLanguage(['pt-BR'], 'en', others('en')), undefined);
  assert.equal(suggestedLanguage(['pt-BR', 'FR'], 'en', others('en')), 'fr', 'the first one the site has, any case');
  assert.equal(suggestedLanguage(['de-DE', 'en'], 'de', others('de')), undefined, 'the page is already in it');
  assert.equal(suggestedLanguage(['en-US', 'de'], 'en', others('en')), undefined, 'the first one the site has is the page’s');
  assert.equal(suggestedLanguage([], 'en', others('en')), undefined);
});

test('a missing page speaks the language of its address, else the browser’s first that the site has', () => {
  assert.equal(pageLanguage('/de/gibtsnicht/', ['fr-FR'], langCodes), 'de', 'the address first');
  assert.equal(pageLanguage('/HR/nema', ['en'], langCodes), 'hr', 'any case');
  assert.equal(pageLanguage('/gibtsnicht/', ['pt-BR', 'de-AT', 'en'], langCodes), 'de');
  assert.equal(pageLanguage('/design/', ['it-CH'], langCodes), 'it', 'a first part that only begins like a language');
  assert.equal(pageLanguage('/', ['pt-BR'], langCodes), undefined, 'none of the site’s');
  assert.equal(pageLanguage('', [], langCodes), undefined);
});
