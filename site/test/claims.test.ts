// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// Claims a fact-check against the app's own record turned down (2026-12-02), in the site's words and the Play
// listing's: each is untrue of the app, or says more than the TalkBack walk-through backs, or tells the app's history.
// A phrase here may come back only with the record changed first.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readdirSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
import { en } from '../src/i18n/en.ts';
import { hr } from '../src/i18n/hr.ts';

const listing = join(import.meta.dirname, '..', '..', 'docs', 'release', 'play-listing', 'text');
const listingText = (lang: string) =>
  readdirSync(join(listing, lang))
    .filter((f) => f === 'full-description.txt' || f === 'short-description.txt' || f === 'whats-new-2.1.0.txt' || f === 'whats-new-2.2.0.txt')
    .map((f) => readFileSync(join(listing, lang, f), 'utf8'))
    .join('\n');

const turnedDown = {
  en: [
    [/follows along|follows the tune/i, 'the app does not follow the child: the beat leads (ui/flute/CLAUDE.md)'],
    [/lights up on every tick/i, 'the count-in stones do not light up: the animal steps along them'],
    [/say their words aloud|each screen.s line|hears the tuner|are read out/i, 'TalkBack speech is unchecked (lines are set to be read out), and Metronome and Fingers have no line'],
    [/made for every child/i, 'a blind child is only partly served (the walk-through)'],
    [/instead of numbers/i, 'the metronome shows its tempo figure'],
    [/note games work without/i, 'Hold listens to a real flute'],
    [/plays on the beat/i, 'Listen to me plays nothing: the child plays'],
    [/a child.s own idea|a child found|a flute teacher asked|were left out/i, 'a reason told as history'],
    [/drawing of the concert flute/i, 'the chart shows the keys a finger touches, with no tube'],
    [/parents who play along/i, 'a child practising alone (Teacher Approved)'],
    [/only says .Soft and steady/i, 'a pushed note gets "Gentler air"'],
    [/a note reading game\b/i, 'there are three note games'],
  ],
  hr: [
    [/prati u ritmu|ga prati|prati pjesmicu/i, 'aplikacija ne prati dijete: vodi ritam'],
    [/zasvijetli/i, 'kamenje odbrojavanja ne svijetli'],
    [/naglas izgovore|na svakom ekranu naglas|TalkBack sada čuje|(?<![a-zčćđšž])čitaju (se )?naglas/i, 'govor TalkBacka nije provjeren (retci su postavljeni da se pročitaju)'],
    [/za svako dijete/i, 'slijepo dijete samo djelomično'],
    [/umjesto brojeva/i, 'metronom pokazuje broj tempa'],
    [/igre s notama, metronom i grifovi rade/i, 'igra Drži sluša pravu flautu'],
    [/svira u ritmu/i, 'Poslušaj me ne svira'],
    [/dječja je zamisao|Tražila ju je nastavnica|djetetu bilo teško/i, 'razlog ispričan kao povijest'],
    [/na crtežu koncertne flaute/i, 'tablica tipki, bez cijevi'],
    [/roditelji koji sviraju/i, 'dijete vježba samo'],
    [/hvata note|Više note/i, 'riječi aplikacije'],
  ],
} as const;

const words = { en: JSON.stringify(en) + listingText('en'), hr: JSON.stringify(hr) + listingText('hr') };

for (const [lang, rules] of Object.entries(turnedDown)) {
  test(`${lang}: no claim the fact-check turned down`, () => {
    for (const [pattern, why] of rules) {
      const hit = words[lang as keyof typeof words].match(pattern);
      assert.equal(hit, null, `${lang}: “${hit?.[0]}”: ${why}`);
    }
  });
}
