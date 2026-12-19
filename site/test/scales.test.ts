// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readdirSync } from 'node:fs';
import { hrefFor } from '../src/data/library.ts';
import { checkScales, loadScales, scaleLinkLabel, scaleName, type ScaleGrade, type ScaleRow } from '../src/data/scales.ts';
import { en } from '../src/i18n/en.ts';
import { hr } from '../src/i18n/hr.ts';
import { de } from '../src/i18n/de.ts';
import { es } from '../src/i18n/es.ts';
import { it } from '../src/i18n/it.ts';
import { fr } from '../src/i18n/fr.ts';

const files = (name: string) => ({ tongued: `${name} - tongued.musicxml`, slurred: `${name} - slurred.musicxml` });
const row = (letter: string, alter: number, mode: ScaleRow['mode'], kind: ScaleRow['kind'] = 'scale'): Pick<ScaleRow, 'tonic' | 'mode' | 'kind'> => ({ tonic: { letter, alter }, mode, kind });
const grades: ScaleGrade[] = [
  { grade: 1, rows: [{ kind: 'scale', tonic: { letter: 'G', alter: 0 }, mode: 'major', span: 'octave', scale: files('G scale'), arpeggio: files('G arpeggio') }] },
  { grade: 2, rows: [{ kind: 'scale', tonic: { letter: 'A', alter: 0 }, mode: 'harmonic', span: 'octave', scale: files('A scale'), arpeggio: null }] },
];
const all = ['G scale', 'G arpeggio', 'A scale'].flatMap((n) => Object.values(files(n)));

test('checkScales', () => {
  assert.deepEqual(checkScales(all, grades), []);
  assert.deepEqual(checkScales([...all, '.DS_Store'], grades), []);
  assert.equal(checkScales(all.filter((f) => f !== 'A scale - slurred.musicxml'), grades).length, 1);
  assert.match(checkScales([...all, 'B scale - tongued.musicxml'], grades)[0], /B scale - tongued\.musicxml/);
  assert.match(checkScales([...all, 'notes.txt'], grades)[0], /notes\.txt/);
});

test('the published list matches the folder', () => {
  assert.deepEqual(checkScales(readdirSync('public/scales'), loadScales()), []);
});

test("a scale's address is in the scales folder, its name encoded", () => {
  assert.equal(hrefFor('Grade 1 - G major scale - slurred.musicxml', 'scales'), '/scales/Grade%201%20-%20G%20major%20scale%20-%20slurred.musicxml');
  assert.equal(hrefFor('Grade 2 - F major arpeggio, twelfth - tongued.musicxml', 'scales'), '/scales/Grade%202%20-%20F%20major%20arpeggio%2C%20twelfth%20-%20tongued.musicxml');
});

test('a download is named apart from every other for a screen reader', () => {
  const words = en.tunes.scales;
  const f = { grade: 1, name: 'F major', span: 'octave' as const, kind: words.scale };
  assert.equal(scaleLinkLabel({ ...f, slurred: false }, words), 'Grade 1, F major, one octave, Scale, tongued');
  assert.equal(scaleLinkLabel({ ...f, slurred: true }, words), 'Grade 1, F major, one octave, Scale, slurred');
  assert.notEqual(
    scaleLinkLabel({ ...f, slurred: false }, words),
    scaleLinkLabel({ ...f, grade: 2, span: 'twelfth', slurred: false }, words),
  );
  assert.equal(scaleLinkLabel({ ...f, name: 'F-dur', span: 'twelfth', kind: hr.tunes.scales.arpeggio, slurred: true }, hr.tunes.scales), '1. stupanj, F-dur, duodecima, Razloženi akord, vezano');
});

test('scaleName in English', () => {
  const words = en.tunes.scales;
  assert.equal(scaleName(row('G', 0, 'major'), 'en', words), 'G major');
  assert.equal(scaleName(row('A', 0, 'harmonic'), 'en', words), 'A minor, harmonic');
  assert.equal(scaleName(row('E', 0, 'natural'), 'en', words), 'E minor, natural');
  assert.equal(scaleName(row('B', -1, 'major'), 'en', words), 'B♭ major');
  assert.equal(scaleName(row('F', 1, 'melodic'), 'en', words), 'F♯ minor, melodic');
});

test('scaleName in Croatian', () => {
  const words = hr.tunes.scales;
  assert.equal(scaleName(row('G', 0, 'major'), 'hr', words), 'G-dur');
  assert.equal(scaleName(row('A', 0, 'harmonic'), 'hr', words), 'a-mol, harmonijska');
  assert.equal(scaleName(row('E', 0, 'natural'), 'hr', words), 'e-mol, prirodna');
  assert.equal(scaleName(row('B', -1, 'major'), 'hr', words), 'B-dur');
  assert.equal(scaleName(row('B', 0, 'natural'), 'hr', words), 'h-mol, prirodna');
  assert.equal(scaleName(row('F', 1, 'melodic'), 'hr', words), 'fis-mol, melodijska');
  assert.equal(scaleName(row('E', -1, 'major'), 'hr', words), 'Es-dur');
  assert.equal(scaleName(row('A', -1, 'major'), 'hr', words), 'As-dur');
  assert.equal(scaleName(row('C', 1, 'natural'), 'hr', words), 'cis-mol, prirodna');
  assert.equal(scaleName(row('D', -1, 'major'), 'hr', words), 'Des-dur');
});

test('the chromatic scales and the sevenths are named', () => {
  const words = en.tunes.scales;
  assert.equal(scaleName(row('G', 0, null, 'chromatic'), 'en', words), 'Chromatic scale on G');
  assert.equal(scaleName(row('C', 1, null, 'chromatic'), 'en', words), 'Chromatic scale on C♯');
  assert.equal(scaleName(row('G', 0, 'major', 'dominantSeventh'), 'en', words), 'Dominant seventh in G');
  assert.equal(scaleName(row('E', -1, null, 'diminishedSeventh'), 'en', words), 'Diminished seventh on E♭');
  const hrw = hr.tunes.scales;
  assert.equal(scaleName(row('G', 0, null, 'chromatic'), 'hr', hrw), 'Kromatska ljestvica od g');
  assert.equal(scaleName(row('C', 1, null, 'chromatic'), 'hr', hrw), 'Kromatska ljestvica od cis');
  assert.equal(scaleName(row('G', 0, 'major', 'dominantSeventh'), 'hr', hrw), 'Dominantni septakord u G-duru');
  assert.equal(scaleName(row('B', -1, 'major', 'dominantSeventh'), 'hr', hrw), 'Dominantni septakord u B-duru');
  assert.equal(scaleName(row('E', -1, null, 'diminishedSeventh'), 'hr', hrw), 'Smanjeni septakord od es');
});

test('scaleName in German: the letters as Croatian names them, Dur and Moll', () => {
  const words = de.tunes.scales;
  assert.equal(scaleName(row('G', 0, 'major'), 'de', words), 'G-Dur');
  assert.equal(scaleName(row('A', 0, 'harmonic'), 'de', words), 'a-Moll, harmonisch');
  assert.equal(scaleName(row('B', 0, 'natural'), 'de', words), 'h-Moll, natürlich');
  assert.equal(scaleName(row('F', 1, 'melodic'), 'de', words), 'fis-Moll, melodisch');
  assert.equal(scaleName(row('E', -1, 'major'), 'de', words), 'Es-Dur');
  assert.equal(scaleName(row('B', -1, 'major'), 'de', words), 'B-Dur');
  assert.equal(scaleName(row('C', 1, null, 'chromatic'), 'de', words), 'Chromatische Tonleiter ab cis');
  assert.equal(scaleName(row('G', 0, 'major', 'dominantSeventh'), 'de', words), 'Dominantseptakkord in G-Dur');
  assert.equal(scaleName(row('E', -1, null, 'diminishedSeventh'), 'de', words), 'Verminderter Septakkord ab es');
});

test('scaleName in Spanish, Italian and French: fixed do, always capitalised', () => {
  const e = es.tunes.scales;
  assert.equal(scaleName(row('G', 0, 'major'), 'es', e), 'Sol mayor');
  assert.equal(scaleName(row('A', 0, 'harmonic'), 'es', e), 'La menor, armónica');
  assert.equal(scaleName(row('B', -1, 'major'), 'es', e), 'Si♭ mayor');
  assert.equal(scaleName(row('F', 1, 'melodic'), 'es', e), 'Fa♯ menor, melódica');
  assert.equal(scaleName(row('C', 1, null, 'chromatic'), 'es', e), 'Escala cromática desde Do♯');
  assert.equal(scaleName(row('G', 0, 'major', 'dominantSeventh'), 'es', e), 'Séptima de dominante en Sol mayor');
  assert.equal(scaleName(row('E', -1, null, 'diminishedSeventh'), 'es', e), 'Séptima disminuida desde Mi♭');
  const i = it.tunes.scales;
  assert.equal(scaleName(row('G', 0, 'major'), 'it', i), 'Sol maggiore');
  assert.equal(scaleName(row('A', 0, 'harmonic'), 'it', i), 'La minore, armonica');
  assert.equal(scaleName(row('B', -1, 'major'), 'it', i), 'Si♭ maggiore');
  assert.equal(scaleName(row('F', 1, 'melodic'), 'it', i), 'Fa♯ minore, melodica');
  assert.equal(scaleName(row('E', 0, 'natural'), 'it', i), 'Mi minore, naturale');
  assert.equal(scaleName(row('C', 1, null, 'chromatic'), 'it', i), 'Scala cromatica da Do♯');
  assert.equal(scaleName(row('G', 0, 'major', 'dominantSeventh'), 'it', i), 'Settima di dominante in Sol maggiore');
  assert.equal(scaleName(row('E', -1, null, 'diminishedSeventh'), 'it', i), 'Settima diminuita da Mi♭');
  const f = fr.tunes.scales;
  assert.equal(scaleName(row('G', 0, 'major'), 'fr', f), 'Sol majeur');
  assert.equal(scaleName(row('A', 0, 'harmonic'), 'fr', f), 'La mineur, harmonique');
  assert.equal(scaleName(row('B', -1, 'major'), 'fr', f), 'Si♭ majeur');
  assert.equal(scaleName(row('F', 1, 'melodic'), 'fr', f), 'Fa♯ mineur, mélodique');
  assert.equal(scaleName(row('D', 0, 'major'), 'fr', f), 'Ré majeur');
  assert.equal(scaleName(row('C', 1, null, 'chromatic'), 'fr', f), 'Gamme chromatique sur Do♯');
  assert.equal(scaleName(row('G', 0, 'major', 'dominantSeventh'), 'fr', f), 'Septième de dominante en Sol majeur');
  assert.equal(scaleName(row('E', -1, null, 'diminishedSeventh'), 'fr', f), 'Septième diminuée sur Mi♭');
});
