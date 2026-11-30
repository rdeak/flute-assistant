// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

import { test } from 'node:test';
import assert from 'node:assert/strict';
import { existsSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
import { OG_HEIGHT, OG_WIDTH, ogAlt, ogPageOf, ogPages, ogText } from '../src/data/og.ts';
import { en } from '../src/i18n/en.ts';
import { hr } from '../src/i18n/hr.ts';
import { inputPrints } from '../scripts/og-inputs.ts';

// The languages in src/i18n/index.ts, which node cannot import (it imports the badges' pictures).
const strings = { en, hr };
const folder = join(import.meta.dirname, '..', 'src', 'assets', 'og');

/** Width and height of a JPEG (its first SOF marker). */
function jpegSize(bytes: Buffer): { width: number; height: number } {
  assert.equal(bytes.readUInt16BE(0), 0xffd8, 'not a JPEG');
  let at = 2;
  while (at < bytes.length) {
    const marker = bytes.readUInt16BE(at);
    const length = bytes.readUInt16BE(at + 2);
    if (marker >= 0xffc0 && marker <= 0xffcf && ![0xffc4, 0xffc8, 0xffcc].includes(marker)) {
      return { height: bytes.readUInt16BE(at + 5), width: bytes.readUInt16BE(at + 7) };
    }
    at += 2 + length;
  }
  throw new Error('no frame header');
}

test('every page in every language has its card, 1200 × 630', () => {
  for (const lang of Object.keys(strings)) {
    for (const page of ogPages) {
      const file = join(folder, lang, `${page}.jpg`);
      assert.ok(existsSync(file), `${file} is missing: run npm run og-cards`);
      assert.deepEqual(jpegSize(readFileSync(file)), { width: OG_WIDTH, height: OG_HEIGHT }, file);
    }
  }
});

test('the cards say what the strings say now, over the pictures there are now', () => {
  const drawn = JSON.parse(readFileSync(join(folder, 'cards.json'), 'utf8'));
  for (const [lang, t] of Object.entries(strings)) {
    for (const page of ogPages) {
      const { inputs, ...words } = drawn[lang]?.[page] ?? {};
      assert.deepEqual(words, ogText(t, page), `${lang}/${page}: the words changed, run npm run og-cards`);
      assert.deepEqual(inputs, inputPrints(lang, page), `${lang}/${page}: a picture changed, run npm run og-cards`);
    }
  }
});

test('ogPageOf', () => {
  assert.equal(ogPageOf('tunes'), 'tunes');
  assert.equal(ogPageOf('guide'), 'guide');
  assert.equal(ogPageOf('privacy'), 'home');
  assert.equal(ogPageOf(undefined), 'home');
});

test('ogText and ogAlt', () => {
  assert.deepEqual(ogText(en, 'home'), { headline: en.hero.title, chips: ['Free', 'No ads', 'Works offline'] });
  assert.deepEqual(ogText(hr, 'tunes').chips, ['Besplatno', 'Bez oglasa', 'Radi bez interneta']);
  assert.ok(ogAlt(hr, 'tunes').startsWith(`${hr.tunes.metaTitle}. `));
});
