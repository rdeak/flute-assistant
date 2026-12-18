// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// Claims a fact-check against the app's own record turned down (2026-12-02), in the site's words and the Play
// listing's: each is untrue of the app, or says more than the TalkBack walk-through backs, or tells the app's history.
// A phrase here may come back only with the record changed first.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readdirSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
import { words as site } from '../src/i18n/words.ts';
import { LISTING_LANGS } from '../scripts/listing-words.ts';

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
    [/Open a tune file|Tune library button|choose a book|pick a book|sweet on its cover|lollipop|Flute screen|Flute shelf|English and Croatian|in the book you choose/i, 'the app before 2026-12-10: the Load drawer, numbered slots, the Tunes tab, six languages'],
    [/Three note games|three short games|all three games|and the Hold game (listen|need)/i, 'four note games since 2026-12-03: Scales listens too, and has its own Pick'],
    [/goes into the book that is open\./i, 'a tune brought in replaces the open one: say so'],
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
    [/Otvori datoteku s pjesmom|tipk[aeu] „Knjižnica pjesama“|šest knjiga|odaberite knjigu|knjiga čuvala|svaka knjiga|slatkiš|lizalic|ekran(a|u)? Flaut|\bpolic[aiu]\b|engleski i hrvatski|u knjigu koju odaberete/i, 'aplikacija prije 2026-12-10: ladica Učitaj, pjesmice s brojevima, kartica Pjesmice, šest jezika'],
    [/Tri igre s notama|tri kratke igre|sve tri igre|i igra Drži (slušaju|moraju)/i, 'četiri igre s notama od 2026-12-03: i Ljestvice slušaju'],
  ],
  // The listing's four languages (2026-12-18): the same claims, in their words, on the listing and the site.
  de: [
    [/folgt dem Kind|folgt dem Lied/i, 'die App folgt dem Kind nicht: der Takt führt'],
    [/werden vorgelesen|liest jede Zeile vor/i, 'TalkBack ist nicht geprüft (die Zeilen sind zum Vorlesen eingerichtet)'],
    [/für jedes Kind/i, 'ein blindes Kind nur zum Teil'],
    [/spielt im Takt/i, 'Hör mir zu spielt nichts: das Kind spielt'],
    [/Notenspiele funktionieren ohne/i, 'Halten hört eine echte Flöte'],
    [/drei (Notenspiele|kurze Spiele)|alle drei Spiele|und das Spiel Halten\b/i, 'vier Notenspiele seit 2026-12-03: auch Tonleitern hört zu und hat seine eigene Auswahl'],
    [/Englisch und Kroatisch|Süßigkeit|Lutscher|\bRegal\b|in dem Buch, das/i, 'die App vor 2026-12-10: Nummern statt Süßigkeiten, sechs Sprachen'],
    [/in das Lied, das offen ist/i, 'ein neues Lied ersetzt das offene: so sagen'],
  ],
  es: [
    [/sigue al niño|sigue la canción/i, 'la app no sigue al niño: manda el compás'],
    [/\btrae\b/i, 'la tecla de la carpeta dice «Cargar una canción»: el verbo de la app'],
    [/se leen en voz alta/i, 'TalkBack no está comprobado (las líneas están configuradas para leerse)'],
    [/para todos los niños/i, 'un niño ciego solo en parte'],
    [/toca al compás/i, 'Escúchame no toca nada: toca el niño'],
    [/juegos de notas funcionan sin/i, 'Sostener escucha una flauta de verdad'],
    [/tres juegos (de notas|cortos)|los tres juegos(?! Buscar)|y el juego Sostener\b/i, 'cuatro juegos de notas desde 2026-12-03: Escalas también escucha y tiene su propia elección'],
    [/inglés y croata|caramelo|piruleta|\bestante\b|en el libro que/i, 'la app antes de 2026-12-10: números en vez de dulces, seis idiomas'],
    [/(entra en|a) la canción que está abierta/i, 'una canción nueva sustituye a la abierta: decirlo'],
  ],
  it: [
    [/segue il bambino|segue la canzone/i, "l'app non segue il bambino: guida il tempo"],
    [/(vengono|sono) lette ad alta voce/i, 'TalkBack non è verificato (le righe sono impostate per essere lette)'],
    [/per ogni bambino/i, 'un bambino cieco solo in parte'],
    [/suona a tempo/i, 'Ascoltami non suona nulla: suona il bambino'],
    [/giochi di note funzionano senza/i, 'Tieni ascolta un flauto vero'],
    [/tre (giochi di note|brevi giochi)|i tre giochi(?! Trova)|e il gioco Tieni\b/i, 'quattro giochi di note dal 2026-12-03: anche Scale ascolta e ha la sua scelta'],
    [/inglese e croato|caramell|lecca-lecca|\bscaffale\b|nel libro che/i, "l'app prima del 2026-12-10: numeri al posto dei dolci, sei lingue"],
    [/nella canzone aperta/i, 'una canzone nuova sostituisce quella aperta: dirlo'],
  ],
  fr: [
    [/suit l.enfant|suit la chanson/i, "l'application ne suit pas l'enfant : la pulsation mène"],
    [/sont lues à voix haute/i, 'TalkBack non vérifié (les lignes sont prévues pour être lues)'],
    [/pour chaque enfant/i, 'un enfant aveugle seulement en partie'],
    [/joue en rythme/i, 'Écoute-moi ne joue rien : l’enfant joue'],
    [/jeux de notes fonctionnent sans/i, 'Tenir écoute une vraie flûte'],
    [/trois (jeux de notes|petits jeux)|les trois jeux(?! Trouver)|et le jeu Tenir\b/i, 'quatre jeux de notes depuis le 2026-12-03 : Gammes écoute aussi et a son propre choix'],
    [/anglais et croate|bonbon|sucette|étagère|dans le livre qui/i, "l'appli d'avant le 2026-12-10 : des numéros et non des friandises, six langues"],
    [/dans la chanson ouverte/i, "une nouvelle chanson remplace celle qui est ouverte : le dire"],
    [/clés à appuyer|à boucher/i, "les clés « à presser », comme l'annonce de Play"],
    [/panneau que le dossier|même panneau/i, 'le tiroir des chansons est « le tiroir » partout ; le panneau est celui de la vitesse'],
  ],
} as const;

// The site's words carry the guide's (strings.guide); the policy is a page of the site too.
const policy = (file: string) => readFileSync(join(import.meta.dirname, '..', '..', 'docs', 'release', file), 'utf8');

const words = {
  en: JSON.stringify(site.en) + policy('privacy-policy.md') + listingText('en'),
  hr: JSON.stringify(site.hr) + policy('privacy-policy.hr.md') + listingText('hr'),
  de: JSON.stringify(site.de) + policy('privacy-policy.de.md') + listingText('de'),
  es: JSON.stringify(site.es) + policy('privacy-policy.es.md') + listingText('es'),
  it: JSON.stringify(site.it) + policy('privacy-policy.it.md') + listingText('it'),
  fr: JSON.stringify(site.fr) + policy('privacy-policy.fr.md') + listingText('fr'),
};

test('every listing language has its turned-down claims and its words here', () => {
  assert.deepEqual(Object.keys(turnedDown).sort(), [...LISTING_LANGS].sort());
  assert.deepEqual(Object.keys(words).sort(), [...LISTING_LANGS].sort());
});

for (const [lang, rules] of Object.entries(turnedDown)) {
  test(`${lang}: no claim the fact-check turned down`, () => {
    for (const [pattern, why] of rules) {
      const hit = words[lang as keyof typeof words].match(pattern);
      assert.equal(hit, null, `${lang}: “${hit?.[0]}”: ${why}`);
    }
  });
}
