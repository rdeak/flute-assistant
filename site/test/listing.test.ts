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
const playLength = (s: string) =>
  [...s].reduce((n, ch) => n + (/\p{Extended_Pictographic}/u.test(ch) ? 2 : ch.length), 0) + (s.match(/\n/g)?.length ?? 0);

test("Play's count takes every emoji as two and a line break as two", () => {
  assert.equal(playLength('🎉'), 2);
  assert.equal(playLength('✨'), 2, 'an emoji in the basic plane');
  assert.equal(playLength('⭐ a'), 4);
  assert.equal(playLength('a\nb'), 4);
});
// `flute`: the opening names the instrument the fingering chart draws, where the bare word could be read as the recorder
// a school teaches (the final review of 2026-12-18; the glossary's names).
const words = {
  en: { listen: 'Listen to me', without: 'without a flute', flute: 'flute' },
  hr: { listen: 'Poslušaj me', without: 'bez flaute', flute: 'flaut' },
  de: { listen: 'Hör mir zu', without: 'ohne Flöte', flute: 'Querflöte' },
  es: { listen: 'Escúchame', without: 'sin flauta', flute: 'flauta transversal' },
  it: { listen: 'Ascoltami', without: 'senza flauto', flute: 'flauto traverso' },
  fr: { listen: 'Écoute-moi', without: 'sans flûte', flute: 'flûte traversière' },
};

test("every listing language has its words here, so none goes unchecked", () => {
  assert.deepEqual(Object.keys(words).sort(), [...LISTING_LANGS].sort());
});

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
    assert.ok(full.split('\n').slice(0, 3).join('\n').includes(w.flute), 'the flute named in the first lines');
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

// The release notes in every language of the listing, from 2.2.0 on (before it the listing had two languages).
for (const version of ['2.2.0', '2.2.1', '2.3.0', '2.3.1']) for (const lang of LISTING_LANGS) {
  test(`${lang}: what's new in ${version} is at most 500 characters as Play counts them`, () => {
    const file = join(text, lang, `whats-new-${version}.txt`);
    assert.ok(existsSync(file), file);
    const notes = read(lang, `whats-new-${version}.txt`);
    assert.ok(playLength(notes) <= 500, `${playLength(notes)} characters as Play counts at its strictest`);
  });
}
