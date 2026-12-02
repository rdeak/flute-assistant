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
      'Besplatna Android aplikacija za djecu koja uče flautu. Bez oglasa, radi bez interneta: digitalna flauta, metronom, štimer, igre s notama i hvatovi.',
    ogImageAlt: 'Flute Assistant: Android robot svira flautu.',
  },
  skipLink: 'Preskoči na sadržaj',
  languageMenu: 'Jezik',
  getApp: 'Preuzmite',
  nav: { main: 'Glavna', footer: 'Podnožje' },
  hero: {
    eyebrow: 'Besplatno za Android',
    title: 'Veseli pomoćnik za djecu koja uče flautu',
    lead: 'Odsviraj pjesmicu i poslušaj je zvukom prave flaute. Drži ritam, ugodi flautu, nauči čitati note i pronađi hvat za svaku notu. Pet velikih, šarenih ekrana za osnovnoškolce koji tek počinju, gotovo bez čitanja.',
    chips: ['Besplatno', 'Bez oglasa', 'Radi bez interneta', 'Hrvatski i engleski'],
    platform: 'Za Android mobitele i tablete',
    shotAlt: 'Flute Assistant na tabletu i mobitelu: pjesmica na crtovlju uz šarene tipke s notama i metronomov krug sa životinjama.',
  },
  badgeAlt: 'Preuzmite na Google Playu',
  features: {
    title: 'Pet ekrana, jedan prijatelj za flautu',
    lead: 'Sve što mali flautist treba, na satu ili kod kuće, u jednom džepu.',
    more: 'Kako to pomaže djetetu vježbati',
    items: [
      {
        id: 'flute',
        name: 'Flauta',
        title: 'Odsviraj, vidi zapisano, poslušaj',
        text: 'Drži jednu od sedam šarenih tipki sa slovima i zazvuči njezin ton: što je dulje držiš, to je nota dulja. Četiri tipke biraju oktavu, ♯♭ daje povisilicu ili snizilicu, a ⌒ povezuje dvije note u legato. Sve što odsviraš sleti na pravo crtovlje, s imenima nota ispod.',
        points: [
          'Pritisni Odsviraj i poslušaj svoju pjesmicu zvukom prave flaute',
          'Pritisni „Poslušaj me“ i odsviraj pjesmicu na svojoj flauti uz otkucaje: zvjezdica za svaku pogođenu notu, a za ostale znak što trebaš popraviti',
          'Šest knjižica sa slatkišem na koricama čuva šest pjesmica. Još ih stiže iz knjižnice pjesama ili iz nastavnikove MusicXML datoteke',
        ],
        shotAlt: 'Ekran Flauta: kratka pjesmica na crtovlju s imenima nota ispod, četiri tipke za oktave, sedam šarenih tipki s notama te tipke ♯♭ i ⌒.',
      },
      {
        id: 'metronome',
        name: 'Metronom',
        title: 'Od puža do geparda',
        text: 'Pet životinja sjedi na krugu za tempo, od najsporije do najbrže. Povuci životinju po krugu ili dodirni jednu da odmah skočiš na njezinu brzinu. Odaberi od dvije do šest doba u taktu i pokreni.',
        points: [
          'Životinja skakuće na svaku dobu koju čuješ',
          'Kuca i dok su ti note otvorene u drugoj aplikaciji',
          'Zaustavljaš ga izravno iz obavijesti',
        ],
        shotAlt:
          'Ekran Metronom: krug za tempo s pužem, kornjačom, patkom, zecom i gepardom, i dobe takta kao mjehurići.',
      },
      {
        id: 'tuner',
        name: 'Štimer',
        title: 'Vrati notu kući',
        text: 'Odsviraj ton i gledaj kako lebdi kao mjehurić iznad ili ispod svoje kućice. Jedan redak kaže što promijeniti, na primjer da malo zakreneš flautu, puhneš nježnije ili gurneš glavu flaute unutra. Dovedi mjehurić kući i štimer kaže „Savršeno!“.',
        points: [
          'Ili odaberi notu, dodirni je da je čuješ i pogledaj njezin hvat',
          'Dodirni savjet o flauti i četiri kartice sa slikama pokažu kako je ugoditi',
          'Bez brojeva za čitanje',
        ],
        shotAlt: 'Ekran Štimer: nota za ugađanje u svojoj kućici između dvije strelice, a ispod nje hvat te note.',
      },
      {
        id: 'notes',
        name: 'Note',
        title: 'Nađi, slušaj, drži',
        text: 'Tri igre. U igri Nađi pojavi se ime note: povuci prst do njezina mjesta na crtovlju i pusti. U igri Slušaj mobitel odsvira kratku melodiju, a ti je zapisuješ po sluhu, notu po notu. U igri Drži sviraš jedan dug ton na svojoj flauti, a balon raste i raste dok ne pukne.',
        points: [
          'Nađi i Slušaj: deset nota po krugu, plamičci za pogotke zaredom i pehar na kraju',
          'Sam biraš koje note vježbaš',
          'Petnaest nota kroz prve dvije oktave flaute',
        ],
        shotAlt: 'Ekran Note: igre Nađi, Slušaj i Drži, pronađena nota na crtovlju i zvjezdice za ovaj krug.',
      },
      {
        id: 'fingers',
        name: 'Grifovi',
        title: 'Koji prsti za ovu notu?',
        text: 'Odaberi notu tipkom sa slovom (♯♭ daje njezinu povisilicu ili snizilicu) i vidi je u svakoj oktavi koju flauta svira: na crtovlju, po imenu i kao tipke flaute nacrtane onako kako ih crta nastavnik, s obojenima onima koje pritišćeš. Dodirni hvat i štimer se otvori na toj noti.',
        points: [
          'Sve tipke koncertne flaute, i one za trilere',
          'Sve note od c1 tri oktave naviše',
          'Lijeva i desna ruka označene na svakoj flauti',
        ],
        shotAlt:
          'Ekran Grifovi: g u tri oktave, svaki na malom crtovlju uz tipke flaute s obojenima onima koje treba pritisnuti, i tipke sa slovima ispod.',
      },
    ],
  },
  parents: {
    title: 'Za roditelje: ono važno',
    lead: 'Flute Assistant je napravljen za djecu, pa smo izostavili sve zbog čega bi se roditelji brinuli.',
    items: [
      { icon: '🎁', title: 'Besplatno', text: 'U aplikaciji se ništa ne kupuje, a nema ni pretplate.' },
      { icon: '🚫', title: 'Bez oglasa', text: 'Ništa za slučajno dodirnuti, a na djetetovim ekranima nema vrata koja vode van iz aplikacije.' },
      { icon: '🙂', title: 'Bez računa', text: 'Nema registracije ni lozinke. Dijete otvori aplikaciju i odmah svira.' },
      {
        icon: '🔒',
        title: 'Ništa ne napušta mobitel',
        text: 'Mikrofon sluša na samo tri mjesta: u štimeru, kod „Poslušaj me“ i u igri Drži. Ništa se ne snima i ništa se ne šalje.',
      },
      { icon: '📴', title: 'Radi bez interneta', text: 'Internet nije potreban: kod kuće, u glazbenoj školi ili na putu do nje.' },
      { icon: '🧒', title: 'Za malu djecu', text: 'Oznaka PEGI 3, velike tipke za male prste i gotovo bez teksta.' },
    ],
    privacyLink: 'Pročitajte pravila privatnosti',
  },
  teachers: {
    title: 'Predajete flautu?',
    text: 'Preporučite Flute Assistant svojim učenicima za dane između satova. Metronom kuca i dok su im note otvorene u drugoj aplikaciji, štimer početniku pokazuje kamo treba ići, bez ijednog broja, a hvatovi pokazuju svaku notu na cijeloj koncertnoj flauti.',
    guide: 'Pogledajte kako svaki ekran pomaže učeniku vježbati',
    share: 'Podijelite ovu stranicu',
    shareText: 'Flute Assistant: besplatna aplikacija za djecu koja tek uče flautu',
    copied: 'Poveznica je kopirana',
  },
  faq: {
    title: 'Česta pitanja roditelja',
    items: [
      {
        q: 'Je li Flute Assistant besplatan?',
        a: 'Da, potpuno. Preuzimanje i korištenje su besplatni, bez oglasa, bez kupnje unutar aplikacije i bez pretplate.',
      },
      {
        q: 'Za koju je dob?',
        a: 'Napravljen je za djecu u osnovnoj školi, otprilike od 6 do 12 godina, koja tek počinju svirati flautu. Koriste ga i stariji početnici te roditelji koji sviraju s djecom.',
      },
      {
        q: 'Je li prilagođeno djeci s daltonizmom?',
        a: 'Jest. Svaka nota ima svoje ime: na tipkama, ispod crtovlja, u štimeru i u igrama s notama, pa dijete koje drukčije vidi boje nikad ne mora razlikovati note po boji. Boje se dobro vide danju i noću, a note na crtovlju flaute crno-bijele su, kao u knjizi s notama.',
      },
      {
        q: 'S kojom flautom radi?',
        a: 'S koncertnom (poprečnom) flautom. Digitalna flauta, štimer i hvatovi pokrivaju sve note od c1 tri oktave naviše. Metronom i igre s notama pomoći će svakom malom glazbeniku.',
      },
      {
        q: 'Pokazuje li hvatove za flautu?',
        a: 'Da. Ekran Grifovi pokazuje svaku notu od c1 tri oktave naviše kao tablicu tipki koncertne flaute, s obojenima onima koje treba pritisnuti, a štimer pokazuje hvat note koju ugađate.',
      },
      {
        q: 'Kako se njime ugađa flauta?',
        a: 'Otvorite Štimer, odaberite a1 u načinu Ugodi i odsvirajte jedan dug, miran a1. Ako lebdi iznad svoje kućice, štimer kaže da malo izvučete glavu flaute; dodirnite taj savjet za četiri slike o ugađanju flaute. Na drugim notama kaže što promijeniti, na primjer da malo zakrenete flautu ili puhnete nježnije. Kad se ton vrati kući, piše „Savršeno!“.',
      },
      {
        q: 'Mogu li dodati svoje pjesme?',
        a: 'Da, kao MusicXML datoteke (.musicxml ili .mxl). Najlakše je preko knjižnice pjesama na ovoj stranici: na mobitelu dodirnite pjesmu, otvorite preuzetu datoteku aplikacijom Flute Assistant i odaberite knjigu za nju. Za datoteku od nastavnika ili iz programa za note držite prst na robotu na vrhu aplikacije, dodirnite „Otvori datoteku s pjesmom“ i odaberite datoteku. Aplikacija prima jednostavne jednoglasne pjesme i javlja kad datoteka sadrži nešto što još ne zna zapisati. Nova pjesma zamjenjuje ono što je knjiga čuvala, zato odaberite praznu.',
      },
      {
        q: 'Treba li aplikaciji internet?',
        a: 'Ne. Sve u aplikaciji radi bez interneta i sama se aplikacija nikad ne spaja na internet. Internet treba samo knjižnici pjesama, koja je dio ove stranice.',
      },
      {
        q: 'Zašto traži mikrofon?',
        a: 'Štimer, „Poslušaj me“ i igra Drži moraju čuti flautu. Zvuk se analizira u memoriji mobitela dok svirate i nikad se ne snima, ne sprema i ne šalje.',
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
    text: 'Preuzmite Flute Assistant besplatno i odsvirajte prvu pjesmicu još danas, makar i puževom brzinom.',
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
      'Besplatna Android aplikacija za djecu u osnovnoj školi koja uče flautu: digitalna flauta, metronom, štimer za flautu, igra čitanja nota i hvatovi za flautu.',
    features: [
      'Digitalna flauta sa sedam tipki sa slovima i četiri tipke za oktavu, od c1 tri oktave naviše, s povisilicama, snizilicama i legatom, koja pjesmicu zapisuje na crtovlje i svira je zvukom prave flaute',
      'Poslušaj me: prati pjesmicu odsviranu na pravoj flauti uz otkucaje, daje zvjezdicu za svaku pogođenu notu i kaže što popraviti',
      'Metronom s pet životinja za brzinu i od dvije do šest doba u taktu',
      'Štimer za flautu sa savjetima, hvatovima i uputama za ugađanje, bez brojeva',
      'Tri igre s notama: Nađi (smjesti notu po imenu na crtovlje s violinskim ključem), Slušaj (zapiši kratku melodiju po sluhu) i Drži (drži jedan dug ton na flauti dok balon ne pukne)',
      'Knjižnica pjesama: besplatne pjesme na stranici koje se otvaraju u aplikaciji; otvaraju se i MusicXML datoteke s mobitela',
      'Hvatovi za flautu: svaka nota od c1 tri oktave naviše, sa svim tipkama koncertne flaute',
      'Bez oglasa, bez računa, bez prikupljanja podataka, radi bez interneta',
    ],
  },
};
