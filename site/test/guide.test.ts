// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// The practice guide (/guide/): its structure, that every language has every word of it, and that every card has its
// picture. Run from site/, as `npm test` does.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { existsSync } from 'node:fs';
import { join } from 'node:path';
import { cardIds, skillIds, chapters, cardSkills, cardShot, cornerShot, routine } from '../src/data/guide.ts';
import { captureFile } from '../src/data/shots.ts';
import { langCodes, words } from '../src/i18n/words.ts';

const tabs = ['flute', 'metronome', 'tuner', 'notes', 'fingers'];
const languages = Object.fromEntries(langCodes.map((lang) => [lang, words[lang].guide]));
const sorted = (list: readonly string[]) => [...list].sort();

test('the chapters are the five tabs in the app’s order, with fifteen cards, each once', () => {
  assert.deepEqual(chapters.map((c) => c.id), tabs);
  const inChapters = chapters.flatMap((c) => c.cards);
  assert.equal(inChapters.length, 15);
  assert.deepEqual(sorted(inChapters), sorted(cardIds));
});

test('the Notes chapter follows the app’s grid of games, then Pick; Scales is the card for playing from memory', () => {
  assert.deepEqual(chapters.find((c) => c.id === 'notes')?.cards, ['find', 'hear', 'hold', 'scales', 'pick']);
  assert.deepEqual(cardIds.filter((id) => (cardSkills[id] as string[]).includes('memory')), ['scales']);
});

test('every card practises one to three skills, and every skill is practised somewhere', () => {
  for (const id of cardIds) {
    const skills = cardSkills[id];
    assert.ok(skills.length >= 1 && skills.length <= 3, `${id}: ${skills.length} skills`);
    assert.equal(new Set(skills).size, skills.length, `${id} names a skill twice`);
    for (const skill of skills) assert.ok(skillIds.includes(skill), `${id}: ${skill}`);
  }
  assert.deepEqual(sorted([...new Set(cardIds.flatMap((id) => cardSkills[id]))]), sorted(skillIds));
});

test('the routine walks cards that exist, each once', () => {
  assert.ok(routine.length >= 4);
  assert.equal(new Set(routine).size, routine.length);
  for (const id of routine) assert.ok(cardIds.includes(id), id);
});

for (const [lang, guide] of Object.entries(languages)) {
  test(`${lang}: every card, skill, chapter and routine step has its words, and nothing else`, () => {
    assert.deepEqual(sorted(Object.keys(guide.cards)), sorted(cardIds));
    assert.deepEqual(sorted(Object.keys(guide.skills)), sorted(skillIds));
    assert.deepEqual(sorted(Object.keys(guide.chapters)), sorted(tabs));
    assert.deepEqual(sorted(Object.keys(guide.routine.steps)), sorted(routine));
    for (const id of cardIds) {
      const card = guide.cards[id];
      for (const part of ['does', 'why', 'how'] as const) {
        assert.ok(card[part].trim().length >= 40, `${lang} ${id}.${part} is not written`);
      }
      assert.ok(card.title.trim().length > 0, `${lang} ${id}.title`);
      assert.ok(card.shotAlt.trim().length >= 20, `${lang} ${id}.shotAlt`);
    }
    const everyWord = JSON.stringify(guide);
    // Case-sensitive and whole words: Spanish "todo" and Italian "metodo" are words, a TODO is a gap.
    assert.ok(!/\bTODO\b|\bTBD\b|[Ll]orem ipsum/.test(everyWord), `${lang}: a text is left unwritten`);
  });

  test(`${lang}: every card has its picture`, () => {
    for (const id of cardIds) {
      const shot = cardShot[id];
      const file =
        'store' in shot
          ? join('..', 'docs', 'release', 'play-listing', 'captures', lang, `${captureFile[shot.store]}.jpg`)
          : join('src', 'assets', 'guide', lang, `${shot.guide}.jpg`);
      assert.ok(existsSync(file), `${lang} ${id}: no picture at ${file}`);
    }
  });

  test(`${lang}: the grown-ups’ corner has its words and its picture`, () => {
    const corner = guide.corner;
    for (const part of ['has', 'why', 'how'] as const) {
      assert.ok(corner[part].trim().length >= 40, `${lang} corner.${part} is not written`);
      assert.ok(corner.parts[part].trim().length > 0, `${lang} corner.parts.${part}`);
    }
    for (const text of [corner.nav, corner.title, corner.lead, corner.card]) assert.ok(text.trim().length > 0, `${lang} corner`);
    assert.ok(corner.shotAlt.trim().length >= 20, `${lang} corner.shotAlt`);
    const file = join('src', 'assets', 'guide', lang, `${cornerShot}.jpg`);
    assert.ok(existsSync(file), `${lang} corner: no picture at ${file}`);
  });

  test(`${lang}: the corner ends by asking how it goes, in a heading, a short line and a link`, () => {
    const { title, text, link } = guide.corner.feedback;
    for (const words of [title, link]) assert.ok(words.trim().length > 0 && words.length <= 40, `${lang} corner.feedback: “${words}”`);
    assert.ok(text.trim().length >= 40 && text.length <= 200, `${lang} corner.feedback.text: ${text.length} characters`);
  });
}

// Low cognitive load (2026-12-02): a card's part is a couple of short sentences, so a parent reads a card at a glance.
// Croatian runs about a tenth longer than English, and so do the other four.
const partLimit = { en: 300, hr: 340, es: 340, it: 340, de: 340, fr: 340 };

for (const [lang, g] of Object.entries(languages)) {
  test(`${lang}: a card's parts stay short`, () => {
    const limit = partLimit[lang as keyof typeof partLimit];
    for (const id of cardIds) {
      for (const part of ['does', 'why', 'how'] as const) {
        const words = g.cards[id][part];
        assert.ok(words.length <= limit, `${lang} ${id}.${part}: ${words.length} characters, at most ${limit}`);
      }
    }
    for (const part of ['has', 'why', 'how'] as const) {
      const words = g.corner[part];
      assert.ok(words.length <= limit, `${lang} corner.${part}: ${words.length} characters, at most ${limit}`);
    }
  });
}

for (const [lang, g] of Object.entries(languages)) {
  test(`${lang}: the guide's search line fits before Google's cut`, () => {
    assert.ok(g.meta.description.length <= 155, `${lang}: ${g.meta.description.length} characters, at most 155`);
  });
}

test('every language says that a held key, past the full bar, starts over', () => {
  const again = { en: /starts over/, hr: /ispočetka/, de: /von vorn/, es: /vuelve a empezar/, it: /ricomincia/, fr: /recommence/ };
  assert.deepEqual(Object.keys(again).sort(), Object.keys(languages).sort());
  for (const [lang, says] of Object.entries(again)) {
    assert.match(languages[lang as keyof typeof languages].cards.write.does, says, lang);
  }
});
