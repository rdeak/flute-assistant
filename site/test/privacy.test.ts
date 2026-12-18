// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// The privacy policy (docs/release/privacy-policy*.md, the page the Play Console links to) tells what the app does today
// (the last pass of 2026-12-02 found it a version behind): the three features that listen, the credits' ways out, what is
// kept on the phone.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { join } from 'node:path';

const policy = (file: string) => readFileSync(join(import.meta.dirname, '..', '..', 'docs', 'release', file), 'utf8');
const section = (text: string, heading: string) => text.split(`## ${heading}`)[1]?.split('\n## ')[0] ?? '';

const languages = {
  en: {
    text: policy('privacy-policy.md'),
    microphone: 'Microphone',
    stored: 'Data stored on your device',
    listening: [/tuner/i, /Listen to me/, /\bHold\b/],
    wrong: [/two features/i, /follows/i, /one button/i, /two games/i, /note reading game do not/i],
    credits: [/Tunes on the website/, /A file on the phone/],
    kept: [/tick/i, /balloon/i, /three games/i],
  },
  hr: {
    text: policy('privacy-policy.hr.md'),
    microphone: 'Mikrofon',
    stored: 'Podaci spremljeni na uređaju',
    listening: [/štimer/i, /Poslušaj me/, /\bDrži\b/],
    wrong: [/dvije mogućnosti/i, /prati/i, /jedna tipka/i, /dvije igre/i, /igra čitanja nota ne koriste/i, /hvatov/i, /knjižic/i],
    credits: [/Pjesmice na webu/, /Datoteka s mobitela/],
    kept: [/otkucaj/i, /balon/i, /tri igre/i],
  },
};

for (const [lang, l] of Object.entries(languages)) {
  test(`${lang}: the policy names every feature that listens, and nothing it no longer is`, () => {
    const microphone = section(l.text, l.microphone);
    assert.ok(microphone, `${lang}: the microphone section`);
    for (const feature of l.listening) assert.match(microphone, feature, `${lang}: ${feature}`);
    for (const wrong of l.wrong) assert.doesNotMatch(l.text, wrong, `${lang}: ${wrong}`);
  });

  test(`${lang}: the policy tells the Load drawer's two ways in and what is kept on the phone`, () => {
    for (const way of l.credits) assert.match(l.text, way, `${lang}: the Load drawer's ${way}`);
    const stored = section(l.text, l.stored);
    assert.ok(stored, `${lang}: the stored-data section`);
    for (const kept of l.kept) assert.match(stored, kept, `${lang}: ${kept}`);
  });
}
