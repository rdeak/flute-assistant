// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// The privacy policy (docs/release/privacy-policy*.md, the page the Play Console links to) tells what the app does today
// (the last pass of 2026-12-02 found it a version behind): the four features that listen, the Load drawer's ways in, what
// is kept on the phone. Every language but English is a translation that names the English text as binding (since
// 2026-12-18, the user's pick "a").
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { existsSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
import { langCodes } from '../src/i18n/words.ts';

const policyPath = (file: string) => join(import.meta.dirname, '..', '..', 'docs', 'release', file);
const policy = (file: string) => (existsSync(policyPath(file)) ? readFileSync(policyPath(file), 'utf8') : '');
const section = (text: string, heading: string) => text.split(`## ${heading}`)[1]?.split('\n## ')[0] ?? '';

const languages = {
  en: {
    text: policy('privacy-policy.md'),
    microphone: 'Microphone',
    stored: 'Data stored on your device',
    listening: [/tuner/i, /Listen to me/, /\bHold\b/, /\bScales\b/],
    wrong: [/two features/i, /three features/i, /three games/i, /follows/i, /one button/i, /two games/i, /note reading game do not/i],
    credits: [/Tunes on the website/, /A file on the phone/],
    kept: [/tick/i, /balloon/i, /\bScales\b/],
    binding: undefined,
  },
  hr: {
    text: policy('privacy-policy.hr.md'),
    microphone: 'Mikrofon',
    stored: 'Podaci spremljeni na uređaju',
    listening: [/štimer/i, /Poslušaj me/, /\bDrži\b/, /Ljestvice/],
    wrong: [/dvije mogućnosti/i, /tri mogućnosti/i, /tri igre/i, /prati/i, /jedna tipka/i, /dvije igre/i, /igra čitanja nota ne koriste/i, /hvatov/i, /knjižic/i],
    credits: [/Pjesmice na webu/, /Datoteka s mobitela/],
    kept: [/otkucaj/i, /balon/i, /Ljestvice/],
    binding: /Mjerodavna je \[engleska verzija\]\(\/privacy\/\)/,
  },
  es: {
    text: policy('privacy-policy.es.md'),
    microphone: 'Micrófono',
    stored: 'Datos guardados en su dispositivo',
    listening: [/afinador/i, /Escúchame/, /\bSostener\b/, /\bEscalas\b/],
    wrong: [/tres funciones/i, /tres juegos/i, /\blibros?\b/i],
    credits: [/Canciones en la web/, /Un archivo del teléfono/],
    kept: [/clic/i, /globo/i, /\bEscalas\b/],
    binding: /vinculante es la \[versión en inglés\]\(\/privacy\/\)/,
  },
  it: {
    text: policy('privacy-policy.it.md'),
    microphone: 'Microfono',
    stored: 'Dati salvati sul dispositivo',
    listening: [/accordatore/i, /Ascoltami/, /\bTieni\b/, /\bScale\b/],
    wrong: [/tre funzioni/i, /tre giochi/i, /\blibr[oi]\b/i],
    credits: [/Canzoni sul sito/, /Un file sul telefono/],
    kept: [/clic/i, /palloncin/i, /\bScale\b/],
    binding: /Fa fede la \[versione inglese\]\(\/privacy\/\)/,
  },
  de: {
    text: policy('privacy-policy.de.md'),
    microphone: 'Mikrofon',
    stored: 'Auf Ihrem Gerät gespeicherte Daten',
    listening: [/Stimmgerät/, /Hör mir zu/, /\bHalten\b/, /\bTonleitern\b/],
    wrong: [/drei Funktionen/i, /drei Spiele/i, /\bBüch/i],
    credits: [/Lieder auf der Website/, /Eine Datei auf dem Handy/],
    kept: [/Klick/i, /Ballon/i, /\bTonleitern\b/],
    binding: /Die \[englische Fassung\]\(\/privacy\/\) ist verbindlich/,
  },
  fr: {
    text: policy('privacy-policy.fr.md'),
    microphone: 'Microphone',
    stored: 'Données conservées sur votre appareil',
    listening: [/accordeur/i, /Écoute-moi/, /\bTenir\b/, /\bGammes\b/],
    wrong: [/trois fonctions/i, /trois jeux/i, /\blivres?\b/i],
    credits: [/Chansons sur le site/, /Un fichier du téléphone/],
    kept: [/clic/i, /ballon/i, /\bGammes\b/],
    binding: /Seule la \[version anglaise\]\(\/privacy\/\) fait foi/,
  },
};

// src/components/PrivacyPolicy.astro shows the English text for a language with no file of its own, so a language left out
// here would pass unseen.
test('every language of the site has its policy here', () => {
  assert.deepEqual(Object.keys(languages).sort(), [...langCodes].sort());
});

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

for (const [lang, l] of Object.entries(languages)) {
  test(`${lang}: a translation names the English text as binding, before its first section; English names none`, () => {
    assert.ok(l.text, `${lang}: the policy file`);
    if (!l.binding) {
      assert.doesNotMatch(l.text, /\]\(\/privacy\/\)/, 'English does not point to itself');
      return;
    }
    const head = l.text.split('\n## ')[0];
    assert.match(head, l.binding, `${lang}: the binding line`);
  });
}

// The guide's corner asks grown-ups to write (since 2026-12-23), so the policy says what happens to their email.
test('every language says what an email to us is used for', () => {
  const says = {
    en: /If you email us/,
    hr: /Ako nam pišete/,
    de: /Wenn Sie uns eine E-Mail schreiben/,
    es: /Si nos escribe/,
    it: /Se ci scrive/,
    fr: /Si vous nous écrivez/,
  };
  assert.deepEqual(Object.keys(says).sort(), Object.keys(languages).sort());
  for (const [lang, pattern] of Object.entries(says)) {
    assert.match(languages[lang as keyof typeof languages].text, pattern, lang);
  }
});
