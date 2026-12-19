// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readdirSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
import { hrefFor, checkEntries, comboTokens, filterCss, countText, describeLibrary, alphabetLayout, listTunes, fits, type ListedTune } from '../src/data/library.ts';
import { entries, type TuneEntry } from '../src/data/tunes.ts';
import { en as enStrings } from '../src/i18n/en.ts';
import { hr as hrStrings } from '../src/i18n/hr.ts';
import { langCodes, words } from '../src/i18n/words.ts';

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
  assert.ok(css.includes('.tunes:has(#lv2:checked):has(#ln3:checked) .abc a:not([data-k~="f23"]) { display: none; }'));
  assert.ok(css.includes('.tunes:has(#lv2:checked):has(#ln3:checked) .abc a:not([data-k~="f23"]) + .abc__off { display: grid; }'));
  assert.ok(!css.includes('pointer-events'), 'a faded letter is a span, not a link that does nothing');
});

test('filterCss never says nothing fits All and All', () => {
  const css = filterCss([]);
  assert.ok(!css.includes('.tunes:has(#lv0:checked):has(#ln0:checked) .tunes__empty'));
  assert.ok(css.includes('.tunes:has(#lv1:checked):has(#ln0:checked) .tunes__empty { display: block; }'));
});

test('one entry per tune in public/musicxml', () => {
  const files = readdirSync(new URL('../public/musicxml/', import.meta.url));
  const problems = checkEntries(files, entries);
  assert.ok(files.filter((f) => f.endsWith('.musicxml')).length > 0);
  assert.deepEqual(problems.filter((p) => !p.includes('no source line')), []);
});

test('checkEntries matches a name the Mac stored decomposed', () => {
  const decomposed = 'Z\u030Caba.musicxml';
  assert.deepEqual(checkEntries([decomposed], [sourced('\u017Daba.musicxml')]), []);
});

test('fits', () => {
  assert.equal(fits({ level: 2, length: 3 }, 0, 0), true);
  assert.equal(fits({ level: 2, length: 3 }, 2, 3), true);
  assert.equal(fits({ level: 2, length: 3 }, 0, 3), true);
  assert.equal(fits({ level: 2, length: 3 }, 1, 0), false);
});

test('countText', () => {
  const hr = {
    noun: { one: 'pjesma', few: 'pjesme', other: 'pjesama' },
    nounOf: { one: 'pjesme', few: 'pjesme', other: 'pjesama' },
    countAll: '{total} {noun}',
    countSome: '{n} od {total} {noun}',
  };
  assert.equal(countText(hr, 'hr', 71), '71 pjesma');
  assert.equal(countText(hr, 'hr', 74), '74 pjesme');
  assert.equal(countText(hr, 'hr', 75), '75 pjesama');
  assert.equal(countText(hr, 'hr', 71, 5), '5 od 71 pjesme');
  assert.equal(countText(hr, 'hr', 74, 5), '5 od 74 pjesme');
  assert.equal(countText(hr, 'hr', 75, 5), '5 od 75 pjesama');
  assert.equal(countText(hr, 'hr', 11, 5), '5 od 11 pjesama');
  const en = { noun: { one: 'tune', other: 'tunes' }, nounOf: { one: 'tune', other: 'tunes' }, countAll: '{total} {noun}', countSome: '{n} of {total} {noun}' };
  assert.equal(countText(en, 'en', 1), '1 tune');
  assert.equal(countText(en, 'en', 74, 0), '0 of 74 tunes');
});

test('describeLibrary', () => {
  const hr = {
    description: 'Note za flautu: {count}, po težini.',
    noun: { one: 'pjesma', few: 'pjesme', other: 'pjesama' },
    nounOf: { one: 'pjesme', few: 'pjesme', other: 'pjesama' },
    countAll: '{total} {noun}',
    countSome: '{n} od {total} {noun}',
  };
  assert.equal(describeLibrary(hr, 'hr', 87), 'Note za flautu: 87 pjesama, po težini.');
  assert.equal(describeLibrary(hr, 'hr', 71), 'Note za flautu: 71 pjesma, po težini.');
  assert.equal(describeLibrary(hr, 'hr', 74), 'Note za flautu: 74 pjesme, po težini.');
  const en = { ...hr, description: 'Sheet music: {count}.', noun: { one: 'tune', other: 'tunes' }, countAll: '{total} {noun}' };
  assert.equal(describeLibrary(en, 'en', 87), 'Sheet music: 87 tunes.');
});

test('the shipped descriptions name the count', () => {
  for (const l of [enStrings, hrStrings]) assert.ok(l.tunes.description.includes('{count}'), l.tunes.description);
});

test('alphabetLayout', () => {
  assert.deepEqual(alphabetLayout(26), { cols: 13, rows: 2, colsWide: 26, rowsWide: 1 });
  assert.deepEqual(alphabetLayout(31), { cols: 11, rows: 3, colsWide: 16, rowsWide: 2 });
  assert.deepEqual(alphabetLayout(30), { cols: 10, rows: 3, colsWide: 15, rowsWide: 2 });
});

const xmlOf = (title: string | null, notes = 1, root = 'score-partwise') =>
  `<${root}>${title ? `<work><work-title>${title}</work-title></work>` : ''}<part-list><score-part id="P1"><part-name>Fife</part-name></score-part></part-list>` +
  `<part id="P1"><measure number="1">${'<note><pitch><step>G</step><octave>4</octave></pitch><duration>1</duration><type>quarter</type></note>'.repeat(notes)}</measure></part></${root}>`;

test('listTunes', () => {
  const files = [
    { name: 'b.musicxml', xml: xmlOf('Twinkle') },
    { name: 'a.musicxml', xml: xmlOf(null) },
    { name: 'c.musicxml', xml: xmlOf('Ode to Joy', 40) },
    { name: '.DS_Store', xml: '' },
  ];
  const list = [
    sourced('a.musicxml'),
    { ...sourced('b.musicxml'), title: { hr: 'Blistaj, blistaj' } },
    { ...sourced('c.musicxml'), title: { en: 'Ode to Joy (Beethoven)' }, level: 3 as const },
  ];
  const en = listTunes(files, list, 'en');
  assert.deepEqual(en.problems, []);
  assert.deepEqual(en.tunes.map((t) => t.title), ['a', 'Ode to Joy (Beethoven)', 'Twinkle']);
  assert.deepEqual(en.tunes.map((t) => [t.letter, t.level, t.length]), [['A', 1, 1], ['O', 3, 2], ['T', 1, 1]]);
  const hr = listTunes(files, list, 'hr');
  assert.deepEqual(hr.tunes.map((t) => t.title), ['a', 'Blistaj, blistaj', 'Ode to Joy (Beethoven)']);
  assert.equal(hr.tunes[1].href, '/musicxml/b.musicxml');
});

test('listTunes finds the entry of a decomposed name and links the name as stored', () => {
  const decomposed = 'Z\u030Caba.musicxml';
  const { tunes, problems } = listTunes([{ name: decomposed, xml: xmlOf(null) }], [{ ...sourced('\u017Daba.musicxml'), title: { hr: 'Žaba' } }], 'hr');
  assert.deepEqual(problems, []);
  assert.equal(tunes[0].title, 'Žaba');
  assert.equal(tunes[0].href, '/musicxml/' + encodeURIComponent(decomposed));
});

test('listTunes refuses a tune it cannot read', () => {
  const files = [
    { name: 'empty.musicxml', xml: '' },
    { name: 'timewise.musicxml', xml: xmlOf('T', 3, 'score-timewise') },
  ];
  const { problems } = listTunes(files, files.map((f) => sourced(f.name)), 'en');
  assert.equal(problems.length, 2, problems.join(' | '));
  assert.ok(problems[0].includes('empty.musicxml') && problems[0].includes('no notes'), problems[0]);
  assert.ok(problems[1].includes('timewise.musicxml') && problems[1].includes('partwise'), problems[1]);
});

test('listTunes includes the entries gate', () => {
  const { problems } = listTunes([{ name: 'a.musicxml', xml: xmlOf('A') }], [{ file: 'a.musicxml', source: '' }], 'en');
  assert.equal(problems.length, 1);
  assert.ok(problems[0].includes('no source line'));
});

// The words with the count in them, as a reader and a search engine get them: a template alone hides a line too long once
// filled, and a noun said twice (the count brings its own: "87 canzoni").
for (const lang of langCodes) {
  const t = words[lang];
  const count = countText(t.tunes, lang, entries.length);

  test(`${lang}: the tune library's search line fits before Google's cut, its count filled in`, () => {
    const line = describeLibrary(t.tunes, lang, entries.length);
    assert.ok(line.includes(count), line);
    assert.ok(line.length <= 155, `${lang}: ${line.length} characters, at most 155: ${line}`);
  });

  test(`${lang}: the home page's library card says its count once, with one noun`, () => {
    const cards = JSON.stringify(t).match(/[^"]*\{count\}[^"]*/g) ?? [];
    assert.equal(cards.length, 2, 'the home page card and the search line');
    for (const card of cards) {
      const filled = card.replace('{count}', count);
      assert.doesNotMatch(filled, /\b(ne ha|en compte) \d/, `${lang}: ${filled}`);
    }
  });
}

// The header's Play button is the tune library's one link to the app, and narrow phones have no room for it: the badge
// under the page's lead stands in for it there, and only there (2026-12-18, the user's yes).
test('the tune library shows the Play badge exactly where the header has no Play button', () => {
  const site = join(import.meta.dirname, '..');
  const css = readFileSync(join(site, 'src', 'styles', 'global.css'), 'utf8');
  const at = (rule: RegExp) => css.match(rule)?.[1];
  const buttonGoes = at(/@media \(max-width: (\d+)px\) \{\s*\.header-play \{\s*display: none;/);
  const badgeComes = at(/@media \(max-width: (\d+)px\) \{\s*\.tunes__get \{\s*display: block;/);
  assert.ok(buttonGoes, 'the width the header button goes at');
  assert.equal(badgeComes, buttonGoes);
  assert.match(css, /\n\.tunes__get \{\s*display: none;/, 'nowhere else');
  const page = readFileSync(join(site, 'src', 'pages', '[...lang]', 'tunes', 'index.astro'), 'utf8');
  assert.match(page, /<p class="lead">\{t\.lead\}<\/p>\s*<p class="tunes__get"><PlayBadge lang=\{lang\} placement="tunes" \/><\/p>/);
});
