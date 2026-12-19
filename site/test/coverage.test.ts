// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// What the app supports, told where a family reads about it (the user, 2026-12-02: "check is something that is supported
// still missing from copy?"): every feature in the Play listing's full description, and the three a parent should meet on
// the home page. A feature the app drops leaves this list with it; one it gains joins it.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { words } from '../src/i18n/words.ts';
import { LISTING_LANGS, type ListingLang } from '../scripts/listing-words.ts';

const full = (lang: string) =>
  readFileSync(join(import.meta.dirname, '..', '..', 'docs', 'release', 'play-listing', 'text', lang, 'full-description.txt'), 'utf8');

// Each feature as each listing language tells it (since 2026-12-18 a column per language of the listing).
const features: [string, Record<ListingLang, RegExp>][] = [
  ['Listen to me and its signs', {
    en: /Listen to me[\s\S]*star/i,
    hr: /Poslušaj me[\s\S]*zvjezdic/i,
    de: /Hör mir zu[\s\S]*Stern/i,
    es: /Escúchame[\s\S]*estrella/i,
    it: /Ascoltami[\s\S]*stell/i,
    fr: /Écoute-moi[\s\S]*étoile/i,
  }],
  ['the bell that turns the tick off', {
    en: /\bbell\b/i,
    hr: /zvonc/i,
    de: /Glocke/i,
    es: /campana/i,
    it: /campanell/i,
    fr: /cloche/i,
  }],
  ['the slower-speed hint after a run', {
    en: /slower speed/i,
    hr: /sporij/i,
    de: /langsamer/i,
    es: /más despacio/i,
    it: /più lento/i,
    fr: /plus lentement/i,
  }],
  ['rests and breath marks', {
    en: /\brest\b[\s\S]*breath|breath[\s\S]*\brest\b/i,
    hr: /stank[\s\S]*udah|udah[\s\S]*stank/i,
    de: /Pause[\s\S]*Atem|Atem[\s\S]*Pause/i,
    es: /silencio[\s\S]*respira|respira[\s\S]*silencio/i,
    it: /pausa[\s\S]*respir|respir[\s\S]*pausa/i,
    fr: /silence[\s\S]*respiration|respiration[\s\S]*silence/i,
  }],
  ['the blue line for the next note', {
    en: /blue line/i,
    hr: /plava crta/i,
    de: /blaue Linie/i,
    es: /línea azul/i,
    it: /linea blu/i,
    fr: /ligne bleue/i,
  }],
  ['changing or erasing a written note', {
    en: /changed or erased/i,
    hr: /promijeniti ili obrisati/i,
    de: /ändern oder löschen/i,
    es: /cambiar o borrar/i,
    it: /cambiare o cancellare/i,
    fr: /changer ou effacer/i,
  }],
  ['long notes tied over a bar line', {
    en: /bar line/i,
    hr: /taktn/i,
    de: /Taktstrich/i,
    es: /barra de compás/i,
    it: /stanghetta/i,
    fr: /barre de mesure/i,
  }],
  ['loud and soft, and the marks', {
    en: /loud[\s\S]*soft|staccato|accent/i,
    hr: /glasno[\s\S]*tiho|staccato|naglas/i,
    de: /laut[\s\S]*leise|Staccato|Akzent/i,
    es: /fuerte[\s\S]*suave|staccato|acento/i,
    it: /forte[\s\S]*piano|staccato|accent/i,
    fr: /fort[\s\S]*doux|staccato|accent/i,
  }],
  ['the piano heard in Play', {
    en: /piano/i,
    hr: /klavir/i,
    de: /Klavier/i,
    es: /piano/i,
    it: /pianoforte/i,
    fr: /piano/i,
  }],
  ['choosing a part to play', {
    en: /part of (the|a|your) tune|choose a part/i,
    hr: /dio pjesm/i,
    de: /Teil des Liedes/i,
    es: /parte de la canción/i,
    it: /parte della canzone/i,
    fr: /partie de la chanson/i,
  }],
  ['the tune library', {
    en: /tune library/i,
    hr: /knjižnic/i,
    de: /Liedersammlung/i,
    es: /biblioteca de canciones/i,
    it: /raccolta di canzoni/i,
    fr: /bibliothèque de chansons/i,
  }],
  ['the folder that brings in a tune', {
    en: /folder/i,
    hr: /mapa|mapu/i,
    de: /Ordner/i,
    es: /carpeta/i,
    it: /cartella/i,
    fr: /dossier/i,
  }],
  ['MusicXML with key signatures, pickups and repeats', {
    en: /key signature[\s\S]*pickup[\s\S]*repeat/i,
    hr: /predzna[kc][\s\S]*predtakt[\s\S]*ponavlj/i,
    de: /Vorzeichen[\s\S]*Auftakt[\s\S]*Wiederholung/i,
    es: /armadura[\s\S]*anacrusa[\s\S]*repetici/i,
    it: /armatura[\s\S]*levare[\s\S]*ritornell/i,
    fr: /armure[\s\S]*anacrouse[\s\S]*reprise/i,
  }],
  ['two to six beats in a bar', {
    en: /two to six beats/i,
    hr: /od dvije do šest dob/i,
    de: /zwei bis sechs Schläge/i,
    es: /de dos a seis tiempos/i,
    it: /da due a sei tempi/i,
    fr: /de deux à six temps/i,
  }],
  ['the first beat sounds higher', {
    en: /first beat/i,
    hr: /prva doba/i,
    de: /erste Schlag/i,
    es: /primer tiempo/i,
    it: /primo tempo/i,
    fr: /premier temps/i,
  }],
  ['stop from the notification', {
    en: /notification/i,
    hr: /obavijest/i,
    de: /Benachrichtigung/i,
    es: /notificación/i,
    it: /notifica/i,
    fr: /notification/i,
  }],
  ['the tuner names any note', {
    en: /names (any|every) note|which note/i,
    hr: /imenuje|koja je nota|koji je ton/i,
    de: /nennt jeden Ton/i,
    es: /nombra cualquier nota/i,
    it: /nome di ogni nota/i,
    fr: /nomme chaque note/i,
  }],
  ['the tuner plays the note to hear', {
    en: /tap it to hear|to hear it/i,
    hr: /da (ga|je) čuješ/i,
    de: /um ihn zu hören/i,
    es: /para oírla/i,
    it: /per sentirla/i,
    fr: /pour l.entendre/i,
  }],
  ['the scales game', {
    en: /scale/i,
    hr: /ljestvic/i,
    de: /Tonleiter/i,
    es: /escala/i,
    it: /scal[ae]\b/i,
    fr: /gamme/i,
  }],
  ['flames and a trophy', {
    en: /flame[\s\S]*trophy/i,
    hr: /plamič[\s\S]*pehar/i,
    de: /Flamme[\s\S]*Pokal/i,
    es: /llama[\s\S]*trofeo/i,
    it: /fiammell[\s\S]*coppa/i,
    fr: /flamme[\s\S]*coupe/i,
  }],
  ['left and right hand, trill keys', {
    en: /left[\s\S]{0,40}right[\s\S]*trill|trill[\s\S]*(left[\s\S]{0,40}right|both hands)/i,
    hr: /lijev[\s\S]{0,40}desn[\s\S]*triler|triler[\s\S]*lijev[\s\S]{0,40}desn/i,
    de: /Triller[\s\S]*link[\s\S]{0,40}recht|link[\s\S]{0,40}recht[\s\S]*Triller/i,
    es: /trino[\s\S]*izquierda[\s\S]{0,40}derecha|izquierda[\s\S]{0,40}derecha[\s\S]*trino/i,
    it: /trill[\s\S]*sinistra[\s\S]{0,40}destra|sinistra[\s\S]{0,40}destra[\s\S]*trill/i,
    fr: /trille[\s\S]*gauche[\s\S]{0,40}droite|gauche[\s\S]{0,40}droite[\s\S]*trille/i,
  }],
  ['the screen stays awake', {
    en: /awake/i,
    hr: /ne gasi|ostaje upaljen/i,
    de: /Bildschirm bleibt an/i,
    es: /no se apaga/i,
    it: /resta acceso/i,
    fr: /reste allumé/i,
  }],
  ['six languages', {
    en: /German[\s\S]*Spanish[\s\S]*Italian[\s\S]*French/,
    hr: /njemačk[\s\S]*španjolsk[\s\S]*talijansk[\s\S]*francusk/i,
    de: /Deutsch[\s\S]*Spanisch[\s\S]*Italienisch[\s\S]*Französisch/,
    es: /Español[\s\S]*alemán[\s\S]*italiano[\s\S]*francés/i,
    it: /Italiano[\s\S]*tedesco[\s\S]*spagnolo[\s\S]*francese/i,
    fr: /Français[\s\S]*allemand[\s\S]*espagnol[\s\S]*italien/i,
  }],
  ['works offline', {
    en: /offline|without the internet/i,
    hr: /bez interneta/i,
    de: /offline|ohne Internet/i,
    es: /sin conexión/i,
    it: /offline|senza internet/i,
    fr: /hors ligne/i,
  }],
  ['the practice guide on the website', {
    en: /practice guide/i,
    hr: /vodič/i,
    de: /Übungsleitfaden/i,
    es: /guía de práctica/i,
    it: /guida allo studio/i,
    fr: /guide d.entraînement/i,
  }],
];

for (const lang of LISTING_LANGS) {
  test(`${lang}: the full description tells every supported feature`, () => {
    const text = full(lang);
    for (const [label, says] of features) assert.match(text, says[lang], `${lang}: ${label}`);
  });
}

test('the home page tells the three a parent should meet', () => {
  const home = [
    [words.en, /names any note/i, /awake/i, /key signature[\s\S]*pickup[\s\S]*repeat/i],
    [words.hr, /imenuje/i, /ne gasi|ostaje upaljen/i, /predzna[kc][\s\S]*predtakt[\s\S]*ponavlj/i],
    [words.es, /nombra cualquier nota/i, /no se apaga/i, /armadura[\s\S]*anacrusa[\s\S]*repetici/i],
    [words.it, /nomina ogni nota/i, /resta acceso/i, /armatura[\s\S]*levare[\s\S]*ritornell/i],
    [words.de, /benennt jeden Ton/i, /bleibt an/i, /Vorzeichen[\s\S]*Auftakt[\s\S]*Wiederholung/i],
    [words.fr, /nomme chaque note/i, /reste allumé/i, /armure[\s\S]*anacrouse[\s\S]*reprise/i],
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
    [words.en, /listens/i, /colour/i, /TalkBack/, /awake/i],
    [words.hr, /sluša/i, /daltoniz/i, /TalkBack/, /ne gasi/i],
    [words.es, /escucha/i, /daltonismo/i, /TalkBack/, /no se apaga/i],
    [words.it, /ascolta/i, /daltonic/i, /TalkBack/, /resta acceso/i],
    [words.de, /hört zu|zuhört/i, /farbenblind/i, /TalkBack/, /bleibt an/i],
    [words.fr, /écoute/i, /daltonien/i, /TalkBack/, /reste allumé/i],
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

// The bare word can be read as the recorder a school teaches, so the first things said name the instrument (as the Play
// listing's opening does, test/listing.test.ts): the search line, and the line over the headline.
test('the top of the home page names the concert flute where the bare word could be a recorder', () => {
  const flute = { de: 'Querflöte', es: 'flauta transversal', it: 'flauto traverso', fr: 'flûte traversière' } as const;
  for (const [lang, name] of Object.entries(flute)) {
    const t = words[lang as keyof typeof flute];
    assert.ok(t.meta.description.includes(name), `${lang}: the search line: ${t.meta.description}`);
    assert.ok(t.hero.eyebrow.includes(name), `${lang}: over the headline: ${t.hero.eyebrow}`);
  }
});
