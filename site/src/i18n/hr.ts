// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

import type { Strings } from './types';
// With its extension, so a script or a test run by node alone can import this file.
import { guideHr } from './guide/hr.ts';

// Croatian. Like the app, what the child does is said to the child (ti: "Drži tipku"); what a
// parent or teacher decides is said to them (vi: "Preuzmite"). Quotation marks „…“.
export const hr: Strings = {
  meta: {
    title: 'Flute Assistant: štimer, metronom i note za flautu za djecu',
    description:
      'Besplatna Android aplikacija koja sluša dijete dok svira flautu. Bez oglasa, radi bez interneta: štimer, metronom sa životinjama, igre s notama i grifovi.',
  },
  skipLink: 'Preskoči na sadržaj',
  languageMenu: 'Jezik',
  getApp: 'Preuzmite',
  nav: { main: 'Glavna', footer: 'Podnožje' },
  hero: {
    eyebrow: 'Za djecu koja uče flautu',
    title: 'Pomoćnik za flautu koji sluša kako vaše dijete svira',
    lead: 'Dijete svira pjesmicu na svojoj flauti. Flute Assistant ga sluša u ritmu, ispod svake dobre note stavi zvjezdicu, a za ostale pokaže što promijeniti.',
    chips: ['Besplatno', 'Bez oglasa', 'Radi bez interneta'],
    platform: 'Za Android mobitele i tablete',
  },
  badgeAlt: 'Preuzmite na Google Playu',
  store: {
    captions: {
      listen: ['Ti sviraš,', 'a ja slušam!'],
      write: ['Napiši pjesmicu.', 'Odsviraj je.'],
      tuner: ['Vrati notu', 'kući'],
      hold: ['Drži notu', 'dok balon ne pukne!'],
      metronome: ['Od puža', 'do geparda'],
      find: ['Nađi notu', 'na crtovlju'],
      fingers: ['Grif za', 'svaku notu'],
      tunes: ['Još pjesama', 'za sviranje'],
    },
    alts: {
      listen:
        'Ti sviraš, a ja slušam! Poslušaj me pri kraju pjesmice: zvjezdice ispod dobrih nota, strelica ispod note koja je zakasnila i jedna ispod previsoke note te redak „Malo niže“.',
      write:
        'Napiši pjesmicu. Odsviraj je. Ekran Flauta: kratka pjesmica na crtovlju s imenima nota, sedam šarenih tipki sa slovima i tipke Odsviraj i Poslušaj me.',
      tuner:
        'Vrati notu kući. Štimer čuje malo prenizak a: nota ispod svoje kućice, strelica prema gore i redak „Zakreni flautu malo od sebe“.',
      hold: 'Drži notu dok balon ne pukne! Igra Drži: balon s oznakom g raste prema punoj veličini, a iznad njega je grif za g.',
      metronome:
        'Od puža do geparda. Metronom dok kuca: dobe takta kao mjehurići i krug s pet životinja, namješten na brzinu zeca.',
      find: 'Nađi notu na crtovlju. Igra Nađi: „Tako je!“ iznad tražene note, pronađene na crtovlju, plamičci za pogotke zaredom i zvjezdice za dosadašnji dio kruga.',
      fingers:
        'Grif za svaku notu. Ekran Grifovi: g u tri oktave, svaki na malom crtovlju uz tipke flaute, s ispunjenim tipkama koje treba pritisnuti.',
      tunes:
        'Još pjesama za sviranje. Polica sa šest knjiga ispod riječi „Dodirni knjigu za novu pjesmu“: pjesma iz knjižnice pjesama čeka svoju knjigu, a prva knjiga pokazuje note pjesmice koju čuva.',
    },
    graphic: ['Sviraš flautu?', 'Ja te slušam!'],
    graphicAlt: 'Flute Assistant: robot koji svira flautu, riječi Sviraš flautu? Ja te slušam! i sedam tipki s notama od c do h.',
  },
  tabs: { flute: 'Flauta', metronome: 'Metronom', tuner: 'Štimer', notes: 'Note', fingers: 'Grifovi' },
  listen: {
    title: 'Kako radi „Poslušaj me“',
    steps: [
      { title: 'Odbrojavanje', text: 'Životinja prelazi red kamenja, jedan kamen na svaki otkucaj, a onda pjesmica krene.' },
      { title: 'Sviranje u ritmu', text: 'Pjesmica ide dalje odabranom brzinom i ne staje zbog pogreške.' },
      {
        title: 'Što promijeniti',
        text: 'Zvjezdica znači da je nota bila dobra. Strelica kaže da je došla prerano ili prekasno, ili da je bila previsoka ili preniska, a jedan redak kaže što popraviti.',
      },
    ],
    why: 'Početniku je najteže držati ujednačen ritam i nastaviti nakon pogreške, zato ritam vodi. Znakovi pokazuju put bez ocjene, a ništa se ne sprema ni ne snima.',
  },
  screens: {
    title: 'Svaki ekran, jedan prijatelj za flautu',
    lead: 'Svaki ekran vježba nešto što mali flautist treba. Pojedinosti su u vodiču za vježbanje.',
    more: 'Kako pomaže',
    library: 'Pregledajte knjižnicu pjesama',
    cards: {
      write: {
        title: 'Napiši pjesmicu i odsviraj je',
        text: 'Drži tipku sa slovom za dugu notu, dodirni je za kratku. Pjesmica se zapiše na pravo crtovlje, a Odsviraj je svira zvukom flaute.',
      },
      tuner: {
        title: 'Vrati notu kući',
        text: 'Imenuje svaki ton koji odsviraš. Odaberi jedan i dovedi mjehurić u kućicu: jedan redak kaže što promijeniti, bez ijednog broja.',
      },
      hold: {
        title: 'Drži notu dok balon ne pukne',
        text: 'Odsviraj jednu notu i drži je. Balon raste dok nota traje i pukne nakon punog takta.',
      },
      metronome: {
        title: 'Od puža do geparda',
        text: 'Pet životinja, od puža do geparda, bira brzinu. Metronom kuca i dok su note otvorene u drugoj aplikaciji.',
      },
      find: {
        title: 'Nađi notu',
        text: 'Povuci prst do crte ili praznine na kojoj nota stoji. U igri Slušaj zapiši kratku melodiju po sluhu.',
      },
      tunes: {
        title: 'Još pjesama za sviranje',
        text: 'Naša knjižnica pjesama ima {count}, besplatno, od dječjih pjesmica do božićnih pjesama, po razini i duljini. Otvaraju se u aplikaciji, kao i MusicXML datoteka od nastavnika.',
      },
      fingers: {
        title: 'Grif za svaku notu',
        text: 'Svaka nota od c1 tri oktave naviše, na tablici tipki koncertne flaute s ispunjenima onima koje treba pritisnuti.',
      },
    },
  },
  who: {
    title: 'Za roditelje i nastavnike flaute',
    parents: {
      title: 'Roditelji',
      points: [
        'Velike tipke i gotovo bez čitanja, pa se dijete samo snalazi.',
        'Jedan krug igre ili jedno sviranje pjesmice traje nekoliko minuta.',
        'Nakon sviranja znakovi pokažu kako je prošlo. Bodovi se ne vode.',
        'Vodič za vježbanje na ovoj stranici pokazuje što vježba svaki ekran i kratki redoslijed vježbanja kod kuće.',
      ],
      guide: 'Pročitajte vodič za vježbanje',
    },
    teachers: {
      title: 'Nastavnici flaute',
      points: [
        'Odaberite skladbu za ovaj tjedan u besplatnoj knjižnici pjesama, po razini i duljini, ili pošaljite svoju kao MusicXML datoteku.',
        'Metronom kuca i dok su note otvorene u drugoj aplikaciji.',
        'Tablica grifova nacrtana je onako kako ih nastavnik crta rukom.',
      ],
      guide: 'Pogledajte kako svaki ekran pomaže učeniku vježbati',
      share: 'Podijelite ovu stranicu',
      shareText: 'Flute Assistant: besplatna aplikacija za djecu koja tek uče flautu',
      copied: 'Poveznica je kopirana',
    },
  },
  access: {
    title: 'Pristupačnost',
    items: [
      {
        icon: '🎨',
        title: 'Prilagođen djeci s daltonizmom',
        text: 'Svaka nota ima svoje ime: na tipkama, ispod crtovlja, na balonima i u štimeru. Boja nikad nije jedini trag.',
      },
      {
        icon: '🔊',
        title: 'Djelomično prilagođen TalkBacku',
        text: 'Svaka tipka ima ime, a retci na ekranima Flauta, Štimer i Note postavljeni su da se pročitaju naglas kad se promijene. Za čitanje crtovlja i slika grifova još treba vid.',
      },
      {
        icon: '🌙',
        title: 'Danju, noću i vodoravno',
        text: 'Noćni izgled za večernje vježbanje, vodoravni raspored za mobitel na stalku za note i zaslon koji se ne gasi dok dijete svira.',
      },
    ],
  },
  promises: {
    title: 'Ono važno za roditelje',
    items: [
      { icon: '🎁', text: 'Besplatno' },
      { icon: '🚫', text: 'Bez oglasa' },
      { icon: '🙂', text: 'Bez računa' },
      { icon: '🔒', text: 'Ništa se ne snima ni ne šalje' },
      { icon: '📴', text: 'Radi bez interneta' },
      { icon: '🧒', text: 'PEGI 3' },
    ],
    privacyLink: 'Pročitajte pravila privatnosti',
  },
  faq: {
    title: 'Česta pitanja roditelja',
    items: [
      {
        q: 'Je li Flute Assistant besplatan?',
        a: 'Da. Preuzimanje i korištenje su besplatni, bez oglasa, bez kupnje unutar aplikacije i bez pretplate.',
      },
      {
        q: 'Za koju je dob?',
        a: 'Za djecu u osnovnoj školi, otprilike od 6 do 12 godina, koja tek počinju svirati flautu. Koriste ga i stariji početnici.',
      },
      {
        q: 'Kako mogu pomoći djetetu u vježbanju?',
        a: 'Kratko vježbanje može ići jednim redom: ugađanje na a1, nekoliko dugih tonova u igri Drži, slušanje skladbe tipkom „Odsviraj“, sviranje uz „Poslušaj me“ i na kraju jedan krug igre Nađi. [[Vodič za vježbanje|guide]] prolazi kroz svaki korak i kaže što vježba.',
      },
      {
        q: 'Treba li djetetu prava flauta?',
        a: 'Za neke ekrane. Pisanje i slušanje pjesmice, igre Nađi i Slušaj, metronom i grifovi rade i bez nje. Štimer, „Poslušaj me“ i igra Drži slušaju pravu flautu.',
      },
      {
        q: 'S kojom flautom radi?',
        a: 'S koncertnom (poprečnom) flautom, od c1 tri oktave naviše: toliko pokrivaju digitalna flauta, štimer i grifovi. Metronom radi za bilo koji instrument.',
      },
      {
        q: 'Pokazuje li hvatove za flautu?',
        a: 'Da. Ekran Grifovi pokazuje svaku notu od c1 tri oktave naviše kao tablicu tipki koncertne flaute, s ispunjenima onima koje treba pritisnuti, a štimer pokazuje grif note koju ugađate.',
      },
      {
        q: 'Je li prilagođen djeci s daltonizmom?',
        a: 'Jest. Svaka nota ima svoje ime: na tipkama, ispod crtovlja flaute, u štimeru, u igri Nađi i na balonima igre Drži, pa dijete koje drukčije vidi boje nikad ne mora razlikovati note po boji.',
      },
      {
        q: 'Može li ga koristiti slijepo dijete?',
        a: 'Djelomično. S TalkBackom, Androidovim čitačem zaslona, svaka tipka ima ime, metronom se koristi po sluhu, a retci na ekranima Flauta, Štimer i Note postavljeni su da se pročitaju naglas kad se promijene. Za čitanje crtovlja i slika grifova treba vid, pa su igre s notama i grifovi bez njega teški za korištenje.',
      },
      {
        q: 'Kako se njime ugađa flauta?',
        a: 'Otvorite Štimer, odaberite a1 u načinu Ugodi i odsvirajte jedan dug, miran a1. Ako lebdi iznad svoje kućice, štimer kaže da malo izvučete glavu flaute; dodirnite taj savjet za četiri slike o ugađanju flaute. Na drugim notama kaže što promijeniti, na primjer da malo zakrenete flautu. Kad se ton vrati kući, piše „Savršeno!“.',
      },
      {
        q: 'Mogu li dodati svoje pjesme?',
        a: 'Da, kao MusicXML datoteke (.musicxml ili .mxl). Najlakše je preko [[knjižnice pjesama]] na ovoj stranici: na mobitelu dodirnite pjesmu, otvorite preuzetu datoteku aplikacijom Flute Assistant i odaberite knjigu za nju. Za datoteku od nastavnika držite prst na robotu na vrhu aplikacije, dodirnite „Otvori datoteku s pjesmom“ i odaberite datoteku. Aplikacija prima jednoglasne pjesme, s ključnim predznacima, predtaktom i ponavljanjima, i javlja kad datoteka sadrži nešto što još ne zna zapisati. Nova pjesma zamjenjuje ono što je knjiga čuvala, zato odaberite praznu.',
      },
      {
        q: 'Treba li aplikaciji internet?',
        a: 'Ne. Aplikacija radi bez interneta i sama se nikad ne spaja na njega. Internet treba samo knjižnici pjesama, koja je dio ove stranice.',
      },
      {
        q: 'Zašto traži mikrofon?',
        a: 'Štimer, „Poslušaj me“ i igra Drži moraju čuti flautu. Zvuk se analizira u memoriji mobitela dok dijete svira i nikad se ne snima, ne sprema i ne šalje.',
      },
      {
        q: 'Postoji li kutak za roditelje?',
        a: 'Da, namjerno skriven, da s djetetovih ekrana ništa ne vodi izvan aplikacije: držite prst na robotu na vrhu aplikacije. Otvorit će se zasluge, s verzijom aplikacije, poveznicom na ovu stranicu, tipkom za knjižnicu pjesama i tipkom za otvaranje datoteke s pjesmom.',
      },
      {
        q: 'Postoji li verzija za iPhone ili iPad?',
        a: 'Zasad ne. Flute Assistant je za Android mobitele i tablete (Android 7.0 ili noviji), s Google Playa.',
      },
      {
        q: 'Na kojim je jezicima?',
        a: 'Na hrvatskom i engleskom. Prati jezik mobitela, a mijenja se i zastavicom na vrhu ekrana.',
      },
    ],
  },
  cta: {
    title: 'Spremni za sviranje?',
    text: 'Preuzmite Flute Assistant besplatno, a dijete neka odsvira prvu pjesmicu još danas, makar i puževom brzinom.',
    qr: 'Na računalu ste? Skenirajte kod Android mobitelom i otvorit će se Google Play.',
    qrAlt: 'QR kod koji otvara Flute Assistant na Google Playu',
  },
  footer: {
    madeBy: 'Napravljeno u Hrvatskoj, Bertlab d.o.o.',
    contact: 'Kontakt',
    privacy: 'Pravila privatnosti',
    home: 'Početna',
    playTrademark: 'Google Play i logotip Google Play zaštitni su znakovi tvrtke Google LLC.',
    robot:
      'Android robot preuzet je ili izmijenjen iz djela koje je stvorio i podijelio Google te se koristi u skladu s uvjetima licencije Creative Commons 3.0 Attribution.',
  },
  privacy: {
    title: 'Pravila privatnosti za Flute Assistant',
    description:
      'Kako Flute Assistant i ova stranica postupaju s podacima: aplikacija ništa ne prikuplja i ništa ne napušta vaš uređaj.',
    back: 'Natrag na Flute Assistant',
  },
  tunes: {
    title: 'Knjižnica pjesama',
    metaTitle: 'Besplatne note za flautu za početnike',
    description:
      '{count} za flautu za početnike, besplatno: dječje pjesmice, Oda radosti, adventske i božićne pjesme poput Tihe noći, sve po težini i duljini.',
    lead: 'Besplatne note za flautu za početnike: dječje pjesmice, narodne pjesme, poznate klasične teme te adventske i božićne pjesme, kao MusicXML datoteke. Dodirnite pjesmu, otvorite je u aplikaciji i odaberite knjigu u kojoj će živjeti.',
    how: 'Ako mobitel za pjesmu ne ponudi Flute Assistant, u aplikaciji držite prst na robotu, dodirnite „Otvori datoteku s pjesmom“ i odaberite pjesmu u mapi Preuzimanja. „Knjižnica pjesama“ na istom mjestu vraća vas ovamo.',
    levelLabel: 'Razina',
    lengthLabel: 'Duljina',
    all: 'Sve',
    lengths: ['Kratka', 'Srednja', 'Duga'],
    levelSpoken: 'Razina {n} od 3',
    lengthSpoken: ['kratka', 'srednje duljine', 'duga'],
    noun: { one: 'pjesma', few: 'pjesme', other: 'pjesama' },
    nounOf: { one: 'pjesme', few: 'pjesme', other: 'pjesama' },
    countAll: '{total} {noun}',
    countSome: '{n} od {total} {noun}',
    jump: 'Skoči na slovo',
    empty: 'Nijedna pjesma ne odgovara odabiru. Pokušajte „Sve“.',
    scales: {
      jump: 'Ljestvice i razloženi akordi ↓',
      title: 'Ljestvice i razloženi akordi',
      lead: 'Otvorite datoteku u aplikaciji i dodirnite „Poslušaj me“. Svaka je zapisana brzinom koju ispiti predlažu za taj stupanj.',
      grade: '{n}. stupanj',
      scale: 'Ljestvica',
      arpeggio: 'Razloženi akord',
      tongued: 's jezikom',
      slurred: 'vezano',
      octave: 'jedna oktava',
      twelfth: 'duodecima',
      twoOctaves: 'dvije oktave',
      major: 'dur',
      minor: 'mol',
      natural: 'prirodna',
      harmonic: 'harmonijska',
      melodic: 'melodijska',
      chromatic: 'Kromatska ljestvica od {note}',
      dominantSeventh: 'Dominantni septakord u {Note}-duru',
      diminishedSeventh: 'Smanjeni septakord od {note}',
    },
  },
  guide: guideHr,
  suggest: { text: 'Ova stranica postoji i na hrvatskom.', open: 'Otvori na hrvatskom', dismiss: 'Ne, hvala' },
  notFound: {
    title: 'Stranica nije pronađena',
    text: 'Ova je stranica odletjela kao prepuhana nota. Vratimo se kući.',
    home: 'Na početnu stranicu',
  },
  app: {
    description:
      'Besplatna Android aplikacija za djecu u osnovnoj školi koja uče flautu: digitalna flauta, metronom, štimer za flautu, igre čitanja nota i grifovi za flautu.',
    features: [
      'Digitalna flauta sa sedam tipki sa slovima i četiri tipke za oktavu, od c1 tri oktave naviše, s povisilicama, snizilicama i legatom, koja pjesmicu zapisuje na crtovlje i svira je zvukom prave flaute',
      'Poslušaj me: u ritmu sluša pjesmicu odsviranu na pravoj flauti, daje zvjezdicu za svaku pogođenu notu i kaže što popraviti',
      'Metronom s pet životinja za brzinu i od dvije do šest doba u taktu',
      'Štimer za flautu sa savjetima, grifovima i uputama za ugađanje, bez brojeva',
      'Tri igre s notama: Nađi (smjesti notu po imenu na crtovlje s violinskim ključem), Slušaj (zapiši kratku melodiju po sluhu) i Drži (drži jedan dug ton na flauti dok balon ne pukne)',
      'Knjižnica pjesama: besplatne pjesme na stranici koje se otvaraju u aplikaciji; otvaraju se i MusicXML datoteke s mobitela',
      'Grifovi za flautu: svaka nota od c1 tri oktave naviše, sa svim tipkama koncertne flaute',
      'Boja nikad nije jedini trag: svaka nota ima svoje ime, za djecu s daltonizmom; djelomično prilagođen TalkBacku (svaka tipka ima ime, retci na ekranima Flauta, Štimer i Note postavljeni su da se pročitaju naglas)',
      'Zaslon se ne gasi dok dijete svira',
      'Bez oglasa, bez računa, bez prikupljanja podataka, radi bez interneta',
    ],
    accessibility:
      'Svaka nota ima svoje ime, pa boja nikad nije jedini trag za djecu s daltonizmom. S TalkBackom svaka tipka ima ime, a retci na ekranima Flauta, Štimer i Note postavljeni su da se pročitaju naglas; za čitanje crtovlja i slika grifova treba vid.',
  },
};
