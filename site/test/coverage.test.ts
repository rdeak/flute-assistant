// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// What the app supports, told where a family reads about it (the user, 2026-12-02: "check is something that is supported
// still missing from copy?"): every feature in the Play listing's full description, and the three a parent should meet on
// the home page. A feature the app drops leaves this list with it; one it gains joins it.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { en } from '../src/i18n/en.ts';
import { hr } from '../src/i18n/hr.ts';

const full = (lang: string) =>
  readFileSync(join(import.meta.dirname, '..', '..', 'docs', 'release', 'play-listing', 'text', lang, 'full-description.txt'), 'utf8');

const features: [string, RegExp, RegExp][] = [
  ['Listen to me and its signs', /Listen to me[\s\S]*star/i, /Poslušaj me[\s\S]*zvjezdic/i],
  ['the bell that turns the tick off', /\bbell\b/i, /zvonc/i],
  ['the slower-speed hint after a run', /slower speed/i, /sporij/i],
  ['rests and breath marks', /\brest\b[\s\S]*breath|breath[\s\S]*\brest\b/i, /stank[\s\S]*udah|udah[\s\S]*stank/i],
  ['changing or erasing a written note', /tap a (written )?note[\s\S]{0,40}(change|erase)/i, /dodirni[\s\S]{0,40}(promijen|obri)/i],
  ['long notes tied over a bar line', /bar line/i, /taktn/i],
  ['the tune library', /tune library/i, /knjižnic/i],
  ['MusicXML with key signatures, pickups and repeats', /key signature[\s\S]*pickup[\s\S]*repeat/i, /predzna[kc][\s\S]*predtakt[\s\S]*ponavlj/i],
  ['two to six beats in a bar', /two to six beats/i, /od dvije do šest dob/i],
  ['the first beat sounds higher', /first beat/i, /prva doba/i],
  ['stop from the notification', /notification/i, /obavijest/i],
  ['the tuner names any note', /names (any|every) note|which note/i, /imenuje|koja je nota|koji je ton/i],
  ['the tuner plays the note to hear', /tap it to hear|to hear it/i, /da (ga|je) čuješ/i],
  ['flames and a trophy', /flame[\s\S]*trophy/i, /plamič[\s\S]*pehar/i],
  ['left and right hand, trill keys', /left[\s\S]{0,40}right[\s\S]*trill|trill[\s\S]*left[\s\S]{0,40}right/i, /lijev[\s\S]{0,40}desn[\s\S]*triler|triler[\s\S]*lijev[\s\S]{0,40}desn/i],
  ['the screen stays awake', /awake/i, /ne gasi|ostaje upaljen/i],
  ['works offline', /offline|without the internet/i, /bez interneta/i],
  ['the grown-ups\' corner behind the robot', /hold the robot/i, /robot/i],
  ['the practice guide on the website', /practice guide/i, /vodič/i],
];

for (const [lang, pick] of [['en', 1], ['hr', 2]] as const) {
  test(`${lang}: the full description tells every supported feature`, () => {
    const text = full(lang);
    for (const feature of features) assert.match(text, feature[pick], `${lang}: ${feature[0]}`);
  });
}

test('the home page tells the three a parent should meet', () => {
  const home = [
    [en, /names any note/i, /awake/i, /key signature[\s\S]*pickup[\s\S]*repeat/i],
    [hr, /imenuje/i, /ne gasi|ostaje upaljen/i, /predzna[kc][\s\S]*predtakt[\s\S]*ponavlj/i],
  ] as const;
  for (const [t, tuner, awake, musicxml] of home) {
    assert.match(t.screens.cards.tuner.text, tuner, 'the tuner card: it names any note');
    assert.match(t.access.items[2].text, awake, 'the third access card: the screen stays awake');
    const tunesAnswer = t.faq.items.find((item) => /MusicXML/.test(item.a))?.a ?? '';
    assert.match(tunesAnswer, musicxml, 'the FAQ on own tunes: key signatures, pickups, repeats');
  }
});

test('search engines and AI tools hear the main message: the app listens, colour-blind and TalkBack, the screen awake', () => {
  const summary = [
    [en, /listens/i, /colour/i, /TalkBack/, /awake/i],
    [hr, /sluša/i, /daltoniz/i, /TalkBack/, /ne gasi/i],
  ] as const;
  for (const [t, listens, colour, talkback, awake] of summary) {
    assert.match(t.meta.description, listens, 'the home page search line');
    assert.ok(t.meta.description.length <= 155, `the search line fits before Google's cut: ${t.meta.description.length}`);
    const features = t.app.features.join(' ');
    assert.match(features, colour);
    assert.match(features, talkback);
    assert.match(features, awake);
    assert.match(t.app.accessibility, colour, 'the accessibility summary');
  }
});

