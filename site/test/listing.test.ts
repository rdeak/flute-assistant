// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// The Play listing's text (docs/release/play-listing/text/<lang>/, pasted into the Play Console by hand): within
// Google's limits, Listen to me first, and saying early what works without a flute (Teacher Approved turns down an app
// that "requires a physical toy, device, or another app").
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { existsSync, readFileSync } from 'node:fs';
import { join } from 'node:path';

const text = join(import.meta.dirname, '..', '..', 'docs', 'release', 'play-listing', 'text');
const read = (lang: string, file: string) => readFileSync(join(text, lang, file), 'utf8').trim();
const length = (s: string) => [...s].length;
const words = {
  en: { listen: 'Listen to me', without: 'without a flute' },
  hr: { listen: 'Poslušaj me', without: 'bez flaute' },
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
    assert.ok(length(full) <= 4000, `${length(full)} characters`);
    const opening = full.slice(0, 600);
    assert.ok(opening.includes(w.listen), 'Listen to me in the opening');
    assert.ok(opening.includes(w.without), 'what works without a flute in the opening');
    assert.match(full, /Creative Commons 3\.0 Attribution/, "the robot's attribution stays");
    assert.ok(full.includes(`flute-assistant.bertlab.hr${lang === 'en' ? '' : `/${lang}`}/guide/`), 'the practice guide by its own address');
  });

  test(`${lang}: what's new in 2.1.0 is at most 500 characters`, () => {
    const file = join(text, lang, 'whats-new-2.1.0.txt');
    assert.ok(existsSync(file), file);
    const notes = read(lang, 'whats-new-2.1.0.txt');
    assert.ok(length(notes) <= 500, `${length(notes)} characters`);
  });
}
