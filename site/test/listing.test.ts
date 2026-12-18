// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// The Play listing's text (docs/release/play-listing/text/<lang>/, pasted into the Play Console by hand): within
// Google's limits, Listen to me first, and saying early what works without a flute (Teacher Approved turns down an app
// that "requires a physical toy, device, or another app").
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { existsSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
import { LISTING_LANGS } from '../scripts/listing-words.ts';

const text = join(import.meta.dirname, '..', '..', 'docs', 'release', 'play-listing', 'text');
const read = (lang: string, file: string) => readFileSync(join(text, lang, file), 'utf8').trim();
const length = (s: string) => [...s].length;
// Play's own counter, at its strictest (since 2026-12-18): an emoji is two units and a line break two characters, as the
// console sends a typed text. Within this the listing fits whatever way Play counts.
const playLength = (s: string) => s.length + (s.match(/\n/g)?.length ?? 0);
const words = {
  en: { listen: 'Listen to me', without: 'without a flute' },
  hr: { listen: 'Poslušaj me', without: 'bez flaute' },
  de: { listen: 'Hör mir zu', without: 'ohne Flöte' },
  es: { listen: 'Escúchame', without: 'sin flauta' },
  it: { listen: 'Ascoltami', without: 'senza flauto' },
  fr: { listen: 'Écoute-moi', without: 'sans flûte' },
};

for (const [lang, w] of Object.entries(words)) {
  test(`${lang}: the short description is at most 80 characters, one line, no emoji`, () => {
    const short = read(lang, 'short-description.txt');
    assert.ok(length(short) <= 80, `${length(short)} characters`);
    assert.doesNotMatch(short, /\n/);
    assert.doesNotMatch(short, /\p{Extended_Pictographic}/u);
  });

  test(`${lang}: the full description fits, and opens with Listen to me and what works without a flute`, () => {
    const full = read(lang, 'full-description.txt');
    assert.ok(playLength(full) <= 4000, `${playLength(full)} characters as Play counts at its strictest`);
    const opening = full.slice(0, 600);
    assert.ok(opening.includes(w.listen), 'Listen to me in the opening');
    assert.ok(opening.includes(w.without), 'what works without a flute in the opening');
    assert.match(full, /Creative Commons 3\.0 Attribution/, "the robot's attribution stays");
    assert.ok(full.includes(`flute-assistant.bertlab.hr${lang === 'en' ? '' : `/${lang}`}/guide/`), 'the practice guide by its own address');
  });

  if (lang === 'en' || lang === 'hr') test(`${lang}: what's new in 2.1.0 is at most 500 characters`, () => {
    const file = join(text, lang, 'whats-new-2.1.0.txt');
    assert.ok(existsSync(file), file);
    const notes = read(lang, 'whats-new-2.1.0.txt');
    assert.ok(length(notes) <= 500, `${length(notes)} characters`);
  });
}

// The release notes of the release that carries the listing's refresh (2026-12-18), in every language of the listing.
for (const lang of LISTING_LANGS) {
  test(`${lang}: what's new in 2.2.0 is at most 500 characters as Play counts them`, () => {
    const file = join(text, lang, 'whats-new-2.2.0.txt');
    assert.ok(existsSync(file), file);
    const notes = read(lang, 'whats-new-2.2.0.txt');
    assert.ok(playLength(notes) <= 500, `${playLength(notes)} characters as Play counts at its strictest`);
  });
}
