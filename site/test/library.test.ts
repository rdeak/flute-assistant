// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readdirSync } from 'node:fs';
import { hrefFor, checkEntries, comboTokens, filterCss, type ListedTune } from '../src/data/library.ts';
import { entries, type TuneEntry } from '../src/data/tunes.ts';

const sourced = (file: string): TuneEntry => ({ file, source: 'Traditional. Public domain.' });

test('hrefFor', () => {
  assert.equal(hrefFor("Tony's Scared!.musicxml"), "/musicxml/Tony's%20Scared!.musicxml");
  assert.equal(hrefFor('Frère Jacques.musicxml'), '/musicxml/Fr%C3%A8re%20Jacques.musicxml');
  assert.equal(hrefFor('Hey, Little Bull.musicxml'), '/musicxml/Hey%2C%20Little%20Bull.musicxml');
});

test('checkEntries', () => {
  assert.deepEqual(checkEntries(['A.musicxml'], [sourced('A.musicxml')]), []);
  assert.deepEqual(checkEntries(['A.musicxml', '.DS_Store'], [sourced('A.musicxml')]), []);

  const cases: [string, string[], TuneEntry[]][] = [
    ['B.musicxml', ['A.musicxml', 'B.musicxml'], [sourced('A.musicxml')]],
    ['C.musicxml', ['A.musicxml'], [sourced('A.musicxml'), sourced('C.musicxml')]],
    ['A.musicxml', ['A.musicxml'], [{ file: 'A.musicxml', source: '  ' }]],
    ['A.musicxml', ['A.musicxml'], [sourced('A.musicxml'), sourced('A.musicxml')]],
    ['notes.txt', ['A.musicxml', 'notes.txt'], [sourced('A.musicxml')]],
  ];
  for (const [file, files, list] of cases) {
    const problems = checkEntries(files, list);
    assert.equal(problems.length, 1, `${file}: ${problems.join(' | ')}`);
    assert.ok(problems[0].includes(file), problems[0]);
  }
});

test('comboTokens', () => {
  assert.equal(comboTokens([{ level: 1, length: 1 }, { level: 2, length: 3 }]), 'f00 f01 f03 f10 f11 f20 f23');
  assert.equal(comboTokens([]), '');
});

test('filterCss', () => {
  const tunes: ListedTune[] = [
    { title: 'A', letter: 'A', level: 1, length: 1, href: '/musicxml/A.musicxml' },
    { title: 'B', letter: 'B', level: 2, length: 3, href: '/musicxml/B.musicxml' },
  ];
  const css = filterCss(tunes);
  assert.ok(css.includes('.tunes:has(#lv1:checked) .tune-list li:not([data-lv="1"]) { display: none; }'));
  assert.ok(css.includes('.tunes:has(#ln3:checked) .tune-list li:not([data-ln="3"]) { display: none; }'));
  assert.ok(css.includes('.tunes:has(#lv1:checked):has(#ln2:checked) .tunes__empty { display: block; }'));
  assert.ok(!css.includes('.tunes:has(#lv1:checked):has(#ln1:checked) .tunes__empty'));
  assert.ok(!css.includes('.tunes:has(#lv0:checked):has(#ln0:checked) .tunes__empty'));
  assert.ok(css.includes('.tunes:has(#lv0:checked):has(#ln0:checked) .count--00 { display: inline; }'));
  assert.ok(css.includes('.tunes:has(#lv2:checked):has(#ln3:checked) .letter:not([data-k~="f23"]) { display: none; }'));
  assert.ok(css.includes('.tunes:has(#lv2:checked):has(#ln3:checked) .abc a:not([data-k~="f23"]) { opacity: 0.3; pointer-events: none; }'));
});

test('one entry per tune in public/musicxml', () => {
  const files = readdirSync(new URL('../public/musicxml/', import.meta.url));
  const problems = checkEntries(files, entries);
  assert.ok(files.filter((f) => f.endsWith('.musicxml')).length > 0);
  assert.deepEqual(problems.filter((p) => !p.includes('no source line')), []);
});
