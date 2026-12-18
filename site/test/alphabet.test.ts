// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

import { test } from 'node:test';
import assert from 'node:assert/strict';
import { initialOf, lettersFor, sortTitles } from '../src/data/alphabet.ts';

const CROATIAN = ['A', 'B', 'C', 'Č', 'Ć', 'D', 'Dž', 'Đ', 'E', 'F', 'G', 'H', 'I', 'J', 'K', 'L', 'Lj', 'M', 'N', 'Nj', 'O', 'P', 'R', 'S', 'Š', 'T', 'U', 'V', 'Z', 'Ž'];

test('each language has its own alphabet', () => {
  assert.equal(lettersFor('en', []).join(''), 'ABCDEFGHIJKLMNOPQRSTUVWXYZ');
  const hr = lettersFor('hr', []);
  assert.equal(hr.length, 30);
  for (const letter of ['Č', 'Ć', 'Dž', 'Đ', 'Lj', 'Nj', 'Š', 'Ž']) assert.ok(hr.includes(letter), letter);
  for (const letter of ['Q', 'W', 'X', 'Y']) assert.ok(!hr.includes(letter), letter);
});

test('initialOf', () => {
  assert.equal(initialOf('Frère Jacques', 'en'), 'F');
  assert.equal(initialOf('Éclair', 'en'), 'E');
  assert.equal(initialOf('"Quoted"', 'en'), 'Q');
  assert.equal(initialOf('Čarobna frula', 'hr'), 'Č');
  assert.equal(initialOf('Čarobna frula', 'en'), 'C');
  assert.equal(initialOf('Ljuljaj', 'hr'), 'Lj');
  assert.equal(initialOf('Njiši', 'hr'), 'Nj');
  assert.equal(initialOf('Džep', 'hr'), 'Dž');
  assert.equal(initialOf('Dzeko', 'hr'), 'D');
  assert.equal(initialOf('Loch Lomond', 'hr'), 'L');
  assert.equal(initialOf('ljeto', 'hr'), 'Lj');
  assert.equal(initialOf('Élan', 'hr'), 'E');
});

test('lettersFor', () => {
  const hr = lettersFor('hr', ['W', 'A']);
  assert.equal(hr.length, 31);
  assert.equal(hr.indexOf('W'), hr.indexOf('V') + 1);
  assert.deepEqual(lettersFor('en', ['A']), [...'ABCDEFGHIJKLMNOPQRSTUVWXYZ']);
});

test('sortTitles', () => {
  const hr = ['Most', 'Ljubav', 'Lav', 'Ćup', 'Čaj', 'Cesta'].map((title) => ({ title }));
  assert.deepEqual(sortTitles(hr, 'hr').map((t) => t.title), ['Cesta', 'Čaj', 'Ćup', 'Lav', 'Ljubav', 'Most']);
  const en = ['German Dance', 'Frère Jacques', 'Four Four'].map((title) => ({ title }));
  assert.deepEqual(sortTitles(en, 'en').map((t) => t.title), ['Four Four', 'Frère Jacques', 'German Dance']);
  assert.equal(hr[0].title, 'Most', 'the input is left as it was');
});

test('Đ files under D on the English page', () => {
  assert.equal(initialOf('Đurđevak', 'en'), 'D');
  assert.equal(initialOf('Đurđevak', 'hr'), 'Đ');
});

test('the Croatian letters keep their order with no extra letter', () => {
  assert.deepEqual(lettersFor('hr', []), CROATIAN);
});

test('Spanish files Ñ after N; the other three have A to Z and drop the marks', () => {
  const es = lettersFor('es', []);
  assert.equal(es.length, 27);
  assert.equal(es.indexOf('Ñ'), es.indexOf('N') + 1);
  for (const lang of ['de', 'it', 'fr'] as const) assert.equal(lettersFor(lang, []).join(''), 'ABCDEFGHIJKLMNOPQRSTUVWXYZ', lang);
  assert.equal(initialOf('Ñandú', 'es'), 'Ñ');
  assert.equal(initialOf('Ñandú', 'en'), 'N');
  assert.equal(initialOf('Élan', 'fr'), 'E');
  assert.equal(initialOf('Über', 'de'), 'U');
  assert.equal(initialOf('Árbol', 'es'), 'A');
  const titles = ['Oca', 'Ñu', 'Nube', 'Mar'].map((title) => ({ title }));
  assert.deepEqual(sortTitles(titles, 'es').map((t) => t.title), ['Mar', 'Nube', 'Ñu', 'Oca']);
});
