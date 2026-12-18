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
import { LISTING_LANGS, type ListingLang } from '../scripts/listing-words.ts';

const full = (lang: string) =>
  readFileSync(join(import.meta.dirname, '..', '..', 'docs', 'release', 'play-listing', 'text', lang, 'full-description.txt'), 'utf8');

// Each feature as each listing language tells it (since 2026-12-18 a column per language of the listing).
const features: [string, Record<ListingLang, RegExp>][] = [
  ['Listen to me and its signs', { en: /Listen to me[\s\S]*star/i, hr: /Poslušaj me[\s\S]*zvjezdic/i }],
  ['the bell that turns the tick off', { en: /\bbell\b/i, hr: /zvonc/i }],
  ['the slower-speed hint after a run', { en: /slower speed/i, hr: /sporij/i }],
  ['rests and breath marks', { en: /\brest\b[\s\S]*breath|breath[\s\S]*\brest\b/i, hr: /stank[\s\S]*udah|udah[\s\S]*stank/i }],
  ['the blue line for the next note', { en: /blue line/i, hr: /plava crta/i }],
  ['changing or erasing a written note', { en: /changed or erased/i, hr: /promijeniti ili obrisati/i }],
  ['long notes tied over a bar line', { en: /bar line/i, hr: /taktn/i }],
  ['loud and soft, and the marks', { en: /loud[\s\S]*soft|staccato|accent/i, hr: /glasno[\s\S]*tiho|staccato|naglas/i }],
  ['the piano heard in Play', { en: /piano/i, hr: /klavir/i }],
  ['choosing a part to play', { en: /part of (the|a|your) tune|choose a part/i, hr: /dio pjesm/i }],
  ['the tune library', { en: /tune library/i, hr: /knjižnic/i }],
  ['the folder that brings in a tune', { en: /folder/i, hr: /mapa|mapu/i }],
  ['MusicXML with key signatures, pickups and repeats', { en: /key signature[\s\S]*pickup[\s\S]*repeat/i, hr: /predzna[kc][\s\S]*predtakt[\s\S]*ponavlj/i }],
  ['two to six beats in a bar', { en: /two to six beats/i, hr: /od dvije do šest dob/i }],
  ['the first beat sounds higher', { en: /first beat/i, hr: /prva doba/i }],
  ['stop from the notification', { en: /notification/i, hr: /obavijest/i }],
  ['the tuner names any note', { en: /names (any|every) note|which note/i, hr: /imenuje|koja je nota|koji je ton/i }],
  ['the tuner plays the note to hear', { en: /tap it to hear|to hear it/i, hr: /da (ga|je) čuješ/i }],
  ['the scales game', { en: /scale/i, hr: /ljestvic/i }],
  ['flames and a trophy', { en: /flame[\s\S]*trophy/i, hr: /plamič[\s\S]*pehar/i }],
  ['left and right hand, trill keys', {
    en: /left[\s\S]{0,40}right[\s\S]*trill|trill[\s\S]*left[\s\S]{0,40}right/i,
    hr: /lijev[\s\S]{0,40}desn[\s\S]*triler|triler[\s\S]*lijev[\s\S]{0,40}desn/i,
  }],
  ['the screen stays awake', { en: /awake/i, hr: /ne gasi|ostaje upaljen/i }],
  ['six languages', { en: /German[\s\S]*Spanish[\s\S]*Italian[\s\S]*French/, hr: /njemačk[\s\S]*španjolsk[\s\S]*talijansk[\s\S]*francusk/i }],
  ['works offline', { en: /offline|without the internet/i, hr: /bez interneta/i }],
  ['the practice guide on the website', { en: /practice guide/i, hr: /vodič/i }],
];

for (const lang of LISTING_LANGS) {
  test(`${lang}: the full description tells every supported feature`, () => {
    const text = full(lang);
    for (const [label, says] of features) assert.match(text, says[lang], `${lang}: ${label}`);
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

