// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// The home page (layout 1 of 2026-12-02): Listen to me first, then a card per other screen with its store picture, the
// skills it practises and its chapter of the guide; every picture's words reach a screen reader.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { existsSync } from 'node:fs';
import { homeCards } from '../src/data/home.ts';
import { cardIds, skillIds } from '../src/data/guide.ts';
import { storeShots } from '../src/data/store.ts';
import { words, type Lang } from '../src/i18n/words.ts';
import { storeInput } from '../scripts/store-inputs.ts';
import { pictureWords } from '../scripts/listing-words.ts';

const strings = words;

test('every home card has its words, picture, guide card and skills', () => {
  for (const [lang, t] of Object.entries(strings)) {
    for (const card of homeCards) {
      const words = t.screens.cards[card.id];
      assert.ok(words?.title && words.text, `${lang} ${card.id}: words`);
      assert.ok(existsSync(storeInput(lang, card.shot)), `${lang} ${card.id}: picture`);
      assert.ok((cardIds as readonly string[]).includes(card.guide), `${card.id}: guide card ${card.guide}`);
      assert.ok(card.skills.length > 0, `${card.id}: skills`);
      for (const skill of card.skills) assert.ok((skillIds as readonly string[]).includes(skill), `${card.id}: ${skill}`);
    }
  }
});

test('the cards show every store picture but Listen to me, which is the hero', () => {
  assert.deepEqual(
    homeCards.map((c) => c.shot),
    storeShots.map((s) => s.id).filter((id) => id !== 'listen'),
  );
});

test("every store picture's alt starts with its caption", () => {
  for (const [lang, t] of Object.entries(strings)) {
    for (const { id } of storeShots) {
      assert.ok(t.store.alts[id].startsWith(pictureWords(lang).captions[id].join(' ')), `${lang} ${id}`);
    }
  }
});

test('Listen to me has three steps in every language', () => {
  for (const [lang, t] of Object.entries(strings)) {
    assert.equal(t.listen.steps.length, 3, lang);
    for (const step of t.listen.steps) assert.ok(step.title && step.text, lang);
  }
});

test('the FAQ answers whether a real flute is needed and whether a blind child can use it', () => {
  // Each language's question words, lower case.
  const asked: Record<Lang, [string, string]> = {
    en: ['real flute', 'blind'],
    hr: ['prava flauta', 'slijep'],
    es: ['flauta de verdad', 'no ve'],
    it: ['flauto vero', 'non vede'],
    de: ['echte flöte', 'blind'],
    fr: ['vraie flûte', 'aveugle'],
  };
  for (const [lang, t] of Object.entries(strings)) {
    for (const w of asked[lang as Lang]) assert.ok(t.faq.items.some((item) => item.q.toLowerCase().includes(w)), `${lang}: ${w}`);
  }
});

test('three accessibility cards and the promises in every language', () => {
  for (const [lang, t] of Object.entries(strings)) {
    assert.equal(t.access.items.length, 3, lang);
    assert.ok(t.promises.items.length >= 5, lang);
  }
});

test('the Find pictures\' alts name no note: the game asks a random one, so a retake changes it', () => {
  for (const [lang, t] of Object.entries(strings)) {
    for (const alt of [t.store.alts.find, t.guide.cards.find.shotAlt]) {
      assert.doesNotMatch(alt, /\b([A-Ha-h]|Do|R[eé]|Mi|Fa|Sol|La|Si)[0-9¹²³]? (asked|found|pronađen|pedid|encontrad|chiest|trovat|gesucht|gefunden|demandé|trouvé)|tražen je [a-h]/, `${lang}: ${alt}`);
    }
  }
});

test('the tunes card leads to the guide\'s books card and says MusicXML in every language', () => {
  const card = homeCards.find((c) => c.id === 'tunes');
  assert.equal(card?.guide, 'books');
  for (const [lang, t] of Object.entries(strings)) assert.match(t.screens.cards.tunes.text, /MusicXML/, lang);
});

test('the tunes card counts the library from the list, links to it, and the FAQ links it too', () => {
  assert.equal(homeCards.find((c) => c.id === 'tunes')?.library, true);
  for (const [lang, t] of Object.entries(strings)) {
    const text = t.screens.cards.tunes.text;
    assert.ok(text.includes('{count}'), `${lang}: the count comes from the list`);
    assert.doesNotMatch(text, /\d/, `${lang}: no number typed`);
    assert.ok(t.screens.library, `${lang}: the library link's words`);
    assert.ok(t.faq.items.some((item) => /\[\[[^\]]+\]\]/.test(item.a)), `${lang}: an FAQ answer links the library`);
  }
});

test('the parents meet the practice guide: a link in their card and an FAQ answer that links it', () => {
  for (const [lang, t] of Object.entries(strings)) {
    assert.ok(t.who.parents.guide, `${lang}: the parents' link to the guide`);
    assert.ok(t.who.parents.points.some((point) => /guide|vodič|Leitfaden|guía|guida/i.test(point)), `${lang}: a point names the guide`);
    assert.ok(t.faq.items.some((item) => /\[\[[^\]|]+\|guide\]\]/.test(item.a)), `${lang}: an FAQ answer links the guide`);
  }
});

