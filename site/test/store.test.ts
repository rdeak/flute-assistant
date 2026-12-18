// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// The Play listing's pictures that scripts/store-shots.ts draws: there in both languages at Play's sizes, drawn from
// the words and the captures there are now, and keeping Google's rules for words in pictures. The words are the listing's
// own, docs/release/play-listing/text/<lang>/pictures.json (scripts/listing-words.ts).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { existsSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
import { FG_H, FG_W, STORE_H, STORE_W, storeFile, storeShots } from '../src/data/store.ts';
import { LISTING_LANGS, pictureWords } from '../scripts/listing-words.ts';
import { listing, storeInput, storeInputPrints, storeOutputPrints, storeScriptPrints } from '../scripts/store-inputs.ts';
import { jpegSize } from './jpeg.ts';


test('every store picture and the feature graphic exist in every language at their sizes', () => {
  for (const lang of LISTING_LANGS) {
    for (const { id } of storeShots) {
      const file = join(listing, 'screenshots', lang, `${storeFile(id)}.jpg`);
      assert.ok(existsSync(file), `${file} is missing: run npm run store-shots`);
      assert.deepEqual(jpegSize(readFileSync(file)), { width: STORE_W, height: STORE_H }, file);
    }
    const graphic = join(listing, 'feature-graphic', `${lang}.jpg`);
    assert.ok(existsSync(graphic), `${graphic} is missing: run npm run store-shots`);
    assert.deepEqual(jpegSize(readFileSync(graphic)), { width: FG_W, height: FG_H }, graphic);
  }
});

test('every input exists in every language', () => {
  for (const lang of LISTING_LANGS) {
    for (const { id } of storeShots) assert.ok(existsSync(storeInput(lang, id)), `${lang} ${id}`);
  }
});

test('every listing language has its picture words: eight captions, a two-line graphic, seven keys', () => {
  for (const lang of LISTING_LANGS) {
    const w = pictureWords(lang);
    assert.deepEqual(Object.keys(w.captions).sort(), storeShots.map((s) => s.id).sort(), lang);
    assert.equal(w.graphic.length, 2, lang);
    assert.equal(w.keys.length, 7, lang);
  }
});

test('a language with no picture words is an error', () => {
  assert.throws(() => pictureWords('xx'), /xx/);
});

test('a missing capture is an error, never the English one', () => {
  assert.throws(() => storeInput('xx', 'listen'), /xx/);
});

test('the pictures say what the strings say now, over the captures there are now', () => {
  const drawn = JSON.parse(readFileSync(join(listing, 'store.json'), 'utf8'));
  for (const lang of LISTING_LANGS) {
    const w = pictureWords(lang);
    const { outputs, ...rest } = drawn[lang] ?? {};
    assert.deepEqual(
      rest,
      {
        captions: w.captions,
        graphic: w.graphic,
        keys: w.keys,
        shots: storeShots,
        inputs: storeInputPrints(lang),
        script: storeScriptPrints(),
      },
      `${lang}: the words, a capture, a picture's colour or magnifier, or the drawing script changed: run npm run store-shots`,
    );
    assert.deepEqual(outputs, storeOutputPrints(lang), `${lang}: a picture is not the one drawn: run npm run store-shots`);
  }
});

// Google Play's preview-asset rules (Play Console help, answer 9866151): no ranking or price words, no call to
// action. Croatian too: "besplatno", "najbolji", "novo", "popust", "preuzmi", "instaliraj".
const banned =
  /\b(free|best|top|new|discount|sale|download|install)\b|(^|\W)#1\b|\b(play|try|get) (it )?now\b|besplatn|najbolj|\bnov[aioe]?\b|popust|preuzmi|instaliraj/i;

test('the banned words are caught where they stand', () => {
  for (const line of ['The #1 flute app', '#1 for kids', 'Try now!', 'Play it now', 'Get now', 'Brand new', 'Novi zvuk', 'Besplatno', 'Free!'])
    assert.match(line, banned, line);
  for (const line of ['Play your flute.', 'Find the note', 'Nađi notu', 'Note u višim oktavama', 'Hold it long.'])
    assert.doesNotMatch(line, banned, line);
});

test("the captions and the feature graphic's words keep Google's rules", () => {
  for (const lang of LISTING_LANGS) {
    const w = pictureWords(lang);
    for (const { id } of storeShots) {
      const lines = w.captions[id];
      assert.ok(lines.length >= 1 && lines.length <= 2, `${lang} ${id}: one or two lines`);
      for (const line of lines) {
        assert.doesNotMatch(line, banned, `${lang} ${id}`);
        assert.doesNotMatch(line, /\p{Extended_Pictographic}/u, `${lang} ${id}: no emoji`);
      }
    }
    assert.equal(w.graphic.length, 2, `${lang}: the graphic's headline is two lines`);
    for (const line of w.graphic) assert.doesNotMatch(line, banned, `${lang} graphic`);
  }
});

test('the pictures are in the order and colours the user picked', () => {
  assert.deepEqual(
    storeShots.map((s) => [s.id, s.colour]),
    [
      ['listen', '#1F5FBF'],
      ['write', '#FF4C4C'],
      ['tuner', '#E06E00'],
      ['hold', '#B08800'],
      ['metronome', '#00A52C'],
      ['find', '#009E9B'],
      ['fingers', '#AB6EFF'],
      ['tunes', '#FF39A8'],
    ],
  );
  assert.equal(storeFile('listen'), '1-listen');
  assert.equal(storeFile('tunes'), '8-tunes');
  assert.ok(storeShots.length <= 8, 'Play takes at most 8 phone screenshots');
});
