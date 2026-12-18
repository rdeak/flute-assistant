// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// What the site quotes from a screen is what the screen says, letter for letter: every quote in a language's words and its
// policy is one of the app's own strings (app/src/main/res/values-<lang>/strings.xml). A string renamed in the app shows
// here, and a parent told to look for a button finds it.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { langCodes, words, type Lang } from '../src/i18n/words.ts';

const root = join(import.meta.dirname, '..', '..');
const quoteMarks: Record<Lang, RegExp> = {
  en: /“([^”]*)”/g,
  hr: /„([^“”]*)[“”]/g,
  de: /„([^“]*)“/g,
  es: /«([^»]*)»/g,
  it: /«([^»]*)»/g,
  fr: /«([^»]*)»/g,
};
/** Quoted, and not from a screen: the tune library's own filter, the words on the feature graphic, and what a policy calls the app. */
const notFromTheApp = (lang: Lang): string[] => {
  const pictures = JSON.parse(readFileSync(join(root, 'docs', 'release', 'play-listing', 'text', lang, 'pictures.json'), 'utf8'));
  const named: Record<Lang, string[]> = { en: ['app'], hr: ['aplikacija'], es: ['app'], it: ['app'], de: ['App'], fr: ['appli'] };
  return [words[lang].tunes.all, pictures.graphic.join(' '), ...named[lang]].map(plain);
};

/** As both sides are compared: plain spaces and apostrophes, no leading emoji, no space at the ends. */
const plain = (text: string) =>
  text
    .replace(/\\(['"])/g, '$1')
    .replace(/&amp;/g, '&')
    .replace(/’/g, "'")
    .replace(/[\u00A0\u202F\s]+/g, ' ')
    .replace(/^[^\p{L}\p{N}¿¡]+/u, '')
    .trim();

/** The app's strings in a language, each as a pattern with its %1$s and %d filled by anything. */
function appStrings(lang: Lang): RegExp[] {
  const xml = readFileSync(join(root, 'app', 'src', 'main', 'res', lang === 'en' ? 'values' : `values-${lang}`, 'strings.xml'), 'utf8');
  return [...xml.matchAll(/<(string|item)\b[^>]*>([\s\S]*?)<\/\1>/g)]
    .map(([, , text]) => plain(text))
    .filter((text) => text !== '')
    .map((text) => text.split(/%(?:\d\$)?[sd]/).map((part) => part.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')).join('.+'))
    .filter((pattern) => pattern !== '.+')
    .map((pattern) => new RegExp(`^${pattern}$`, 'u'));
}

for (const lang of langCodes) {
  test(`${lang}: a quoted screen line is the app's own, letter for letter`, () => {
    const policy = readFileSync(join(root, 'docs', 'release', lang === 'en' ? 'privacy-policy.md' : `privacy-policy.${lang}.md`), 'utf8');
    const text = JSON.stringify(words[lang]).replace(/\\"/g, '"') + policy;
    const app = appStrings(lang);
    // The English policy is plain text with straight quotes; the words' JSON has straight quotes of its own, so only there.
    const straight = lang === 'en' ? [...policy.matchAll(/"([^"]*)"/g)] : [];
    const quotes = [...text.matchAll(quoteMarks[lang]), ...straight].map(([, quote]) => plain(quote.replace(/\\n/g, ' ')));
    assert.ok(quotes.length > 10, `${quotes.length} quotes found`);
    const known = notFromTheApp(lang);
    const unknown = [...new Set(quotes)].filter((quote) => !known.includes(quote) && !app.some((line) => line.test(quote)));
    assert.deepEqual(unknown, [], `${lang}: quoted, but no string of the app`);
  });
}
