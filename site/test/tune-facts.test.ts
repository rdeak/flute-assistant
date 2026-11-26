// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readTuneFacts, levelOf, lengthOf, type TuneFacts } from '../src/data/tune-facts.ts';

/** A whole file around the given parts' contents, with a part list as music21 and MuseScore write it. */
function score(parts: string[], header = ''): string {
  const list = parts.map((_, i) => `<score-part id="P${i + 1}"><part-name>Fife</part-name></score-part>`).join('');
  const body = parts.map((p, i) => `<part id="P${i + 1}">${p}</part>`).join('');
  return `<?xml version="1.0" encoding="utf-8"?><score-partwise version="4.0">${header}<part-list>${list}</part-list>${body}</score-partwise>`;
}

const attributes = (fifths = 0, beats = 4, beatType = 4, timeAttrs = '') =>
  `<attributes><divisions>2</divisions><key><fifths>${fifths}</fifths></key><time${timeAttrs}><beats>${beats}</beats><beat-type>${beatType}</beat-type></time></attributes>`;

function note(step: string, octave: number, type = 'quarter', extra = '', alter?: number): string {
  const a = alter === undefined ? '' : `<alter>${alter}</alter>`;
  return `<note><pitch><step>${step}</step>${a}<octave>${octave}</octave></pitch><duration>2</duration>${extra}<type>${type}</type></note>`;
}

const rest = '<note><rest/><duration>2</duration><type>quarter</type></note>';
const measure = (content: string, attrs = 'number="1"') => `<measure ${attrs}>${content}</measure>`;
const oneG = (inside = '', head = attributes()) => score([measure(head + note('G', 4) + inside)]);

const plain: TuneFacts = {
  title: null, notes: 0, eighths: false, sixteenths: false, dotted: false, ties: false,
  keySignature: false, pickup: false, repeats: false, span: 0, compoundOrCut: false,
};

const flagNames = ['eighths', 'sixteenths', 'dotted', 'ties', 'keySignature', 'pickup', 'repeats', 'compoundOrCut'] as const;
const flagsOn = (f: TuneFacts) => flagNames.filter((k) => f[k]);

test('reads the title', () => {
  assert.equal(readTuneFacts(oneG().replace('<part-list>', '<work><work-title>Tony&apos;s Scared!</work-title></work><part-list>')).title, "Tony's Scared!");
  assert.equal(readTuneFacts(oneG().replace('<part-list>', '<movement-title>Tony&apos;s Scared!</movement-title><part-list>')).title, "Tony's Scared!");
  assert.equal(readTuneFacts(oneG().replace('<part-list>', '<work><work-title>Salt &amp; Pepper</work-title></work><movement-title>Other</movement-title><part-list>')).title, 'Salt & Pepper');
  assert.equal(readTuneFacts(oneG()).title, null);
});

test('counts sounding notes of the first part only', () => {
  const chord = '<note><chord/><pitch><step>B</step><octave>4</octave></pitch><duration>2</duration><type>quarter</type></note>';
  const grace = '<note><grace slash="yes"/><pitch><step>A</step><octave>4</octave></pitch><type>eighth</type></note>';
  const first = measure(attributes() + note('G', 4) + chord + note('A', 4) + rest + grace + note('B', 4));
  const second = measure(attributes() + note('C', 5).repeat(10));
  assert.equal(readTuneFacts(score([first, second])).notes, 3);
});

test('reads notes with attributes', () => {
  const xml = score([
    measure(
      attributes() +
        '<note default-x="12.5" color="#000000"><pitch><step>G</step><octave>4</octave></pitch><duration>2</duration><type>quarter</type></note>' +
        '<note print-object="yes"><rest measure="yes"/><duration>8</duration></note>',
      'number="0" width="200" implicit="yes"',
    ),
  ]);
  const f = readTuneFacts(xml);
  assert.equal(f.notes, 1);
  assert.equal(f.pickup, true);
});

test('reads the marks', () => {
  assert.deepEqual(flagsOn(readTuneFacts(oneG())), []);
  assert.deepEqual(flagsOn(readTuneFacts(score([measure(attributes() + note('G', 4, 'eighth'))]))), ['eighths']);
  assert.deepEqual(flagsOn(readTuneFacts(score([measure(attributes() + note('G', 4, '16th'))]))), ['sixteenths']);
  assert.deepEqual(flagsOn(readTuneFacts(score([measure(attributes() + note('G', 4, '32nd'))]))), ['sixteenths']);
  assert.deepEqual(flagsOn(readTuneFacts(score([measure(attributes() + note('G', 4, 'quarter', '<dot/>'))]))), ['dotted']);
  assert.deepEqual(flagsOn(readTuneFacts(score([measure(attributes() + note('G', 4, 'quarter', '<tie type="start"/>'))]))), ['ties']);
  assert.deepEqual(flagsOn(readTuneFacts(score([measure(attributes() + note('G', 4, 'quarter', '<tie type="stop"/>'))]))), []);
  assert.deepEqual(flagsOn(readTuneFacts(oneG('', attributes(-1)))), ['keySignature']);
  assert.deepEqual(flagsOn(readTuneFacts(oneG('<barline location="right"><repeat direction="backward"/></barline>'))), ['repeats']);
  assert.deepEqual(flagsOn(readTuneFacts(oneG('<barline location="left"><ending number="1" type="start"/></barline>'))), ['repeats']);
  assert.deepEqual(flagsOn(readTuneFacts(oneG('', attributes(0, 6, 8)))), ['compoundOrCut']);
  assert.deepEqual(flagsOn(readTuneFacts(oneG('', attributes(0, 2, 2)))), ['compoundOrCut']);
  assert.deepEqual(flagsOn(readTuneFacts(oneG('', attributes(0, 4, 4, ' symbol="cut"')))), ['compoundOrCut']);
  assert.deepEqual(flagsOn(readTuneFacts(oneG('', attributes(0, 3, 8)))), []);
});

test('span', () => {
  assert.equal(readTuneFacts(score([measure(attributes() + note('G', 4) + note('D', 5))])).span, 7);
  assert.equal(readTuneFacts(score([measure(attributes() + note('C', 4) + note('B', 4, 'quarter', '', -1))])).span, 10);
  assert.equal(readTuneFacts(score([measure(attributes() + note('C', 4) + note('C', 5, 'quarter', '', 1))])).span, 13);
  assert.equal(readTuneFacts(score([measure(attributes() + rest)])).span, 0);
});

test('level points', () => {
  assert.equal(levelOf({ ...plain, span: 7 }), 1);
  assert.equal(levelOf({ ...plain, eighths: true }), 1);
  assert.equal(levelOf({ ...plain, eighths: true, dotted: true }), 2);
  assert.equal(levelOf({ ...plain, eighths: true, dotted: true, ties: true, pickup: true }), 2);
  assert.equal(levelOf({ ...plain, eighths: true, dotted: true, ties: true, pickup: true, repeats: true }), 3);
  assert.equal(levelOf({ ...plain, sixteenths: true, span: 13, keySignature: true }), 3);
  assert.equal(levelOf({ ...plain, span: 8 }), 1);
  assert.equal(levelOf({ ...plain, span: 13 }), 2);
  assert.equal(levelOf({ ...plain, compoundOrCut: true, span: 13 }), 2);
});

test('length', () => {
  assert.equal(lengthOf({ ...plain, notes: 30 }), 1);
  assert.equal(lengthOf({ ...plain, notes: 31 }), 2);
  assert.equal(lengthOf({ ...plain, notes: 55 }), 2);
  assert.equal(lengthOf({ ...plain, notes: 56 }), 3);
});

test('reads single-quoted attributes', () => {
  const pickup = score([measure(attributes() + note('G', 4), "number='0' implicit='yes'")]);
  assert.equal(readTuneFacts(pickup).pickup, true);
  assert.equal(readTuneFacts(oneG('', attributes(0, 4, 4, " symbol='cut'"))).compoundOrCut, true);
  assert.equal(readTuneFacts(score([measure(attributes() + note('G', 4, 'quarter', "<tie type='start'/>"))])).ties, true);
});

test('skips cue notes', () => {
  const cue = '<note><cue/><pitch><step>C</step><octave>6</octave></pitch><duration>2</duration><type>quarter</type></note>';
  const f = readTuneFacts(score([measure(attributes() + note('G', 4) + cue)]));
  assert.equal(f.notes, 1);
  assert.equal(f.span, 0);
});
