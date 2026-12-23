// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

import type { Guide } from '../types';

// Vodič za vježbanje na hrvatskom, pisan roditelju ili nastavniku flaute (na „vi“, kao ostatak stranice). Sve što
// aplikacija imenuje nosi njezine riječi (app/src/main/res/values-hr/strings.xml): kartice, tipke, retke, „grif“ za
// prstomet i „knjiga“ za mjesto gdje pjesmica stoji; redak koji aplikacija kaže djetetu stoji u navodnicima, na „ti“
// kako ga ona kaže. Svaka kartica opisuje jedan prikaz aplikacije kako ga pokazuje njezina slika (src/data/guide.ts).
export const guideHr: Guide = {
  meta: {
    title: 'Kako Flute Assistant pomaže djetetu vježbati flautu',
    description:
      'Za roditelje i nastavnike flaute: čemu služi svaki ekran aplikacije Flute Assistant, zašto je takav, kako ga koristiti kod kuće i što vježba na flauti.',
  },
  nav: 'Vodič za vježbanje',
  title: 'Kako Flute Assistant pomaže djetetu vježbati',
  lead: 'Šetnja kroz sve ekrane: čemu koji služi, zašto radi baš tako i kako od njega dobiti najviše kod kuće. Za roditelje i nastavnike flaute. Niste sigurni što učiniti u aplikaciji? Dodirnite robota na vrhu i pokazat će djetetu otvoreni ekran.',
  routine: {
    title: 'Kratko vježbanje, od početka do kraja',
    lead: 'Evo jednog načina, od zagrijavanja do posljednje igre. Zaslon se ne gasi dok dijete svira. Dodirnite korak da pročitate više.',
    steps: {
      tune: 'Zagrijte flautu i ugodite je na tonu a.',
      hold: 'Nekoliko dugih tonova, za svaki jedan balon.',
      play: 'Poslušajte današnju skladbu i pratite note.',
      listen: 'Dijete svira skladbu uz otkucaje i popravlja ono što znakovi kažu.',
      find: 'Za kraj jedan krug čitanja nota.',
      chart: 'Kad dijete nije sigurno u neki ton, pogledajte njegov grif.',
    },
  },
  parts: {
    does: 'Što dijete radi',
    why: 'Zašto radi ovako',
    how: 'Kako to koristiti',
    practises: 'Što se vježba',
  },
  skills: {
    beat: 'Ujednačen ritam',
    lengths: 'Trajanje nota',
    reading: 'Čitanje nota',
    ear: 'Sluh',
    intune: 'Čista intonacija',
    tone: 'Ton i dah',
    fingerings: 'Grifovi',
    slurs: 'Legato i jezik',
    piece: 'Sviranje skladbe do kraja',
    memory: 'Sviranje napamet',
  },
  chapters: {
    flute: {
      title: 'Skladba: na papiru, u uhu, na flauti',
      lead: 'Ekran Pjesmice mjesto je gdje skladba živi. Dijete je zapiše, posluša, a zatim odsvira na pravoj flauti dok mobitel sluša. Nova instalacija počinje pjesmicom Twinkle, Twinkle uz pratnju klavira, a dodir na robota donosi pomoć za ono što je upravo otvoreno.',
    },
    metronome: {
      title: 'Tempo koji dijete zna imenovati',
      lead: 'Ekran Metronom drži ritam za sve što se svira izvan aplikacije: ljestvice, početnicu, skladbu s papira.',
    },
    tuner: {
      title: 'U kojem smjeru i što učiniti',
      lead: 'Ekran Štimer odgovara na dva pitanja na koja početnik ne može odgovoriti sam: koji ton sviram i je li čist?',
    },
    notes: {
      title: 'Čitanje, slušanje, dugi tonovi i ljestvice, kao igre',
      lead: 'Ekran Note ima četiri kratke igre. Dvije se igraju prstom na crtovlju, a dvije flautom.',
    },
    fingers: {
      title: 'Svaki grif, nacrtan kako ga crta nastavnik',
      lead: 'Ekran Grifovi tablica je grifova kakvu nastavnik ispiše rukom, za svaki ton koji flauta svira.',
    },
  },
  cards: {
    write: {
      title: 'Zapisivanje pjesmice',
      does: 'Dijete pritišće tipke sa slovima i pjesmica se pojavljuje na pravom crtovlju, s imenima nota ispod. Što dulje drži tipku, nota je dulja, od brze šesnaestinke do punog takta, a zatim ispočetka. Plava crta pokazuje kamo ide sljedeća nota: dodirom na notu dijete piše iza nje, a drugim dodirom je mijenja.',
      why: 'Crtovlje zapisuje pjesmicu kao tiskana knjiga, pa dijete ovdje vidi ono što ga čeka u početnici. Trajanje dolazi samo od držanja tipke. Tipki za notne vrijednosti nema, pa ekran ostaje pregledan. Svaka tipka pokazuje točno onu notu koju zapisuje, zajedno s oktavom, a aplikacija nikad ne određuje oktavu umjesto djeteta.',
      how: 'Dijete može prepisati nekoliko taktova skladbe koja se ovaj tjedan vježba, naglas izgovarajući ime svake note, a zatim zapisati svoju pjesmicu. Izmišljanje je brz način da čuje što rade duga nota, stanka ili luk.',
      shotAlt:
        'Ekran Pjesmice: pjesmica od sedam nota na crtovlju s imenima ispod, posljednja nota raste dok se njezina tipka drži, četiri tipke za oktave, sedam tipki sa slovima te tipke za predznake, lukove, stanke i udahe.',
    },
    play: {
      title: 'Odsviraj: kako to zvuči',
      does: 'Odsviraj odbroji jedan takt, a zatim odsvira pjesmicu zvukom prave, snimljene flaute. Životinja skakuće s note na notu, a crtovlje klizi ispod nje, pa nota koja zvuči većinom stoji na istom mjestu na ekranu.',
      why: 'Odbrojavanje je isto kao kod „Poslušaj me“. Glazba klizi, a životinja stoji na mjestu, pa je notu koja zvuči lako pratiti pogledom.',
      how: 'Neka dijete jednom posluša i pokazuje svaku notu dok zvuči, a zatim posluša ponovno s flautom u rukama i prstima prati note bez puhanja. Ako pjesmica proleti prebrzo, najprije smanjite brzinu.',
      shotAlt:
        'Odsviraj usred pjesmice: zec iznad note koja zvuči, žuti pravokutnik iza te note i njezina imena u retku s imenima, a ispod tipka Stani.',
    },
    listen: {
      title: 'Poslušaj me: na pravoj flauti',
      does: 'Dijete svira pjesmicu na svojoj flauti dok mobitel sluša. Kamenje odbroji jedan takt, a onda pjesmica krene i ne čeka nikoga. Svaka nota dobije znak: zvjezdicu ako je dobra, strelicu ako je došla prerano ili prekasno ili bila previsoka ili preniska, a pješčani sat ili ruku ako je puštena prerano ili držana predugo.',
      why: 'Početniku najviše nedostaju ujednačen puls i nastavak nakon pogreške, zato ritam vodi. Znakovi pokazuju smjer bez ocjene i ne spremaju se. Kad aplikacija ne može točno znati kada se otkucaj čuo, izostavi znakove za prerano i prekasno. Stanke se nikad ne ocjenjuju, a ništa se ne snima.',
      how: 'Počnite sporije nego što se čini potrebnim, s pužem ili kornjačom, i učinite ono što kažu riječi iznad nota. Kad sviranje donese uglavnom zvjezdice, malo ubrzajte, a nakon „Probaj sporije“ usporite. Mobitel stavite blizu flaute. Kad je ritam siguran, isključite otkucaje zvoncem.',
      shotAlt:
        'Poslušaj me pri kraju pjesmice: dvije zvjezdice, strelica desno ispod note koja je zakasnila, strelica dolje ispod previsoke note i redak „Malo niže“.',
    },
    speed: {
      title: 'Brzina i takt',
      does: 'Dodir na bubanj na vrhu crtovlja otvara metronomov krug za tempo odmah tu: pet životinja od puža do geparda za brzinu, − i + za dvije do šest doba u taktu te zvonce koje uključuje ili isključuje otkucaje, u „Poslušaj me“ i u odbrojavanju prije Odsviraj.',
      why: 'U aplikaciji je jedna brzina: promijenite je ovdje ili na ekranu Metronom i mijenja se na oba mjesta, a svaka spremljena pjesmica pamti svoju. Zvonce postoji jer bi stišavanje mobitela utišalo i Odsviraj.',
      how: 'Odaberite najsporiju životinju uz koju dijete može odsvirati cijelu pjesmicu bez zastajanja. Gepard može pričekati. Broj doba uskladite sa skladbom i gledajte kako se taktne crte na crtovlju pomiču s njim.',
      shotAlt:
        'Ploča za brzinu na ekranu Pjesmice: četiri mjehurića za dobe između − i +, krug za tempo s pet životinja i zecom na gumbu, zvonce i tipka U redu.',
    },
    books: {
      title: 'Spremljene pjesmice i knjižnica pjesama',
      does: 'Šest pjesmica čuva se pod brojevima od 1 do 6, svaka s prvim notama ispod svog broja. 📂 na kartici pjesmice donosi nove, iz knjižnice pjesama na ovoj stranici ili datoteku s mobitela, umjesto pjesmice koja je otvorena.',
      why: 'Dijete pjesmicu pronalazi po broju, nikad po imenu datoteke, a ladica prije izbora pokazuje pod kojim će brojem nova pjesmica biti spremljena.',
      how: 'Skladbe sa sata držite među spremljenim pjesmicama. Nastavnik može skladbu spremiti kao MusicXML iz programa za note i poslati je kući. Aplikacija prima jednoglasne pjesme i javlja kad datoteka sadrži nešto što još ne zna zapisati. Nova pjesma dolazi umjesto otvorene pjesmice, zato otvorite praznu ili je ispraznite s 🗑️ ispod ključa.',
      shotAlt:
        'Šest spremljenih pjesmica u ladici ispod kartice pjesmice, svaka sa svojim brojem; prva, otvorena i plava, pokazuje svoje prve note, ostale su prazne.',
    },
    ring: {
      title: 'Krug za tempo sa životinjama',
      does: 'Dijete povlači žuti gumb po krugu ili dodirne životinju: puža, kornjaču, patku, zeca ili geparda. Tipke − i + biraju od dvije do šest doba u taktu, a prva doba zvuči više. Životinja skakuće na svaku dobu baš kad se čuje. Metronom kuca i dok je otvorena druga aplikacija, a zaustavlja se iz obavijesti.',
      why: 'Talijanske oznake tempa i broj otkucaja u minuti stručni su izrazi koje dijete u osnovnoj školi ne poznaje, pa su brzine pet životinja, a broj brzine stoji u sredini kruga. Podjela dobe nema, a osim brzine i broja doba nema što namještati.',
      how: 'Koristite ga za sve što nije u aplikaciji: ljestvice, duge tonove, početnicu. Prije sviranja neka dijete ritam otplješće ili izgovori uz otkucaje, a kod spore životinje ostanite dok skladba ne zazvuči ujednačeno.',
      shotAlt:
        'Ekran Metronom dok kuca: dobe takta kao mjehurići sa životinjom na onoj koja zvuči i krug za tempo s pužem, kornjačom, patkom, zecom i gepardom.',
    },
    which: {
      title: 'Koji? Ime tona koji zvuči',
      does: 'Dijete odsvira bilo koji ton. Štimer ga imenuje, pokaže njegovu kućicu i mjehurić koji lebdi iznad ili ispod nje, a ispod je grif tog tona. Kad ton nije čist, jedan redak kaže na koju stranu malo zakrenuti flautu: „Zakreni flautu malo k sebi“ ili „Zakreni flautu malo od sebe“. Kad se mjehurić smjesti u kućicu, redak kaže „Savršeno!“.',
      why: 'Kazaljka i broj početniku kažu da nešto nije u redu, ali ne i što učiniti. Zato štimer nema brojeva: kaže na koju je stranu ton otišao i što promijeniti. Granica za čist ton malo je šira nego na štimeru za profesionalce, jer dječji ton podrhtava.',
      how: 'Posegnite za njim kad neki ton zvuči čudno: je li to uopće ton koji je dijete htjelo odsvirati? Ako štimer imenuje neki drugi ton, pogledajte prste na ekranu Grifovi. Tražite jedan dug, miran ton, blizu mobitela.',
      shotAlt:
        'Prikaz Koji? u štimeru čuje malo prenizak a: mjehurić ispod kućice, strelica prema gore, redak „Zakreni flautu malo od sebe“ i grif za a.',
    },
    tune: {
      title: 'Ugodi: jedan ton, dok ne dođe kući',
      does: 'Dijete strelicama odabere ton, dodirne kućicu da ga čuje, zatim ga odsvira i dovede mjehurić kući. Tu je svaki ton od najnižeg c tri oktave naviše, sa svojim grifom. Kod tona a redak spominje glavu flaute, kod ostalih zakretanje flaute, a za krivi ton kaže „Provjeri prste“.',
      why: 'Odabrani ton drži cilj na mjestu. Krivi ton ga ne pomiče: odsvirani ton pokaže se u svojoj boji na vrhu ili na dnu prozora, pa izgleda drukčije od nečistog. Za oktavu iznad ili ispod traži se nježniji ili brži zrak, jer se prepuhivanje popravlja zrakom, ne prstima.',
      how: 'Svako vježbanje počnite ovdje, dugim tonom a. Zatim uzmite dva ili tri tona iz skladbe koji zvuče nečisto i svaki držite dok ne dođe kući: vježba dugih tonova s ciljem pred očima.',
      shotAlt:
        'Prikaz Ugodi u štimeru: a1 u svojoj kućici između dviju strelica kojima se bira ton, redak „Odsviraj a1“ i grif za a ispod.',
    },
    howtotune: {
      title: 'Kako ugoditi flautu',
      does: 'Četiri kartice sa slikama: „Prvo zagrij flautu“, „Ugodi na a1“ pomicanjem glave flaute unutra ili van za debljinu novčića, „Provjeri svaki ton“ i „Jedan ton još ne štima?“. Kartice se otvaraju dodirom na štimerov redak kad god on govori o glavi flaute ili o zakretanju flaute.',
      why: 'Kad početnik zna da je ton prenizak, još ne zna što promijeniti na flauti, pa to pokazuju kartice. Svaka je slika s rečenicom ili dvije, jer ih čita dijete koje drži flautu.',
      how: 'Jednom prođite sve četiri kartice, s flautom u ruci. Nakon toga prve dvije postaju rutina prije svakog vježbanja: nekoliko dugih tonova da se flauta zagrije, zatim a.',
      shotAlt:
        'Druga kartica vodiča Kako ugoditi flautu: dva crteža flaute, jedan s glavom gurnutom unutra i jedan s izvučenom, iznad riječi „Ugodi na a1“.',
    },
    find: {
      title: 'Nađi: od imena do mjesta',
      does: 'Pojavi se ime note, a dijete prstom klizi gore-dolje po crtovlju do njezine crte ili praznine i pusti. Deset nota čini krug. Pogoci zaredom pale plamičke, a krug završava peharom.',
      why: 'Na ekranu nema brojeva: krug završava peharom i tipkama nota koje su bile tražene, bez ocjene. Dodir koji se prekine ne računa se kao odgovor, a nota koju dijete dovoljno često pronađe iz prve dobije zvjezdicu na svojoj tipki.',
      how: 'Jedan krug dnevno sasvim je dovoljan. Tipkom Odaberi ograničite krug na note skladbe koja se upravo vježba i dodajte novu notu kad god je doda nastavnik.',
      shotAlt:
        'Igra Nađi: tražena nota pronađena na crtovlju, uz „Tako je!“, četiri plamička za četiri pogotka zaredom i četiri zvjezdice za dosadašnji dio kruga.',
    },
    hear: {
      title: 'Slušaj: od zvuka do papira',
      does: 'Mobitel odsvira kratku frazu i pokaže njezinu prvu notu na crtovlju. Dijete ostatak zapiše po sluhu, notu po notu, istim kliženjem i puštanjem. Tipka sa zvučnikom odsvira frazu ponovno, koliko god puta treba.',
      why: 'Crtovlje i kliženje ista su kao u igri Nađi, a note dolaze po sluhu. Fraze počinju s dvije note, rastu do četiri kako uspijevaju, a nakon pogreške se opet skrate. Kreću se u sekundama i tercama jer početnik korake čuje mnogo prije skokova.',
      how: 'Neka dijete frazu najprije otpjeva, pa je tek onda zapiše. Ponovno slušanje uvijek je dopušteno. U početku u Odaberi ostavite tek nekoliko nota.',
      shotAlt:
        'Igra Slušaj: prva nota fraze na crtovlju, mjesto s upitnikom za sljedeću i tipka sa zvučnikom koja frazu svira ponovno.',
    },
    hold: {
      title: 'Drži: dugi tonovi s balonom',
      does: 'Dijete odsvira ton koji piše na balonu i drži ga. Balon raste dok taj ton zvuči i pukne kad se napuni, nakon takta od četiri spore dobe. Ako se ton prekine, balon splasne i spreman je za novi pokušaj. Drugi ton ne napuhuje balon: pokaže se pokraj njega, a redak kaže što promijeniti. Iznad balona je grif tog tona.',
      why: 'Glasnoća, intonacija i držanje dulje od punog balona nikad se ne ocjenjuju, a svaki balon traži isti puni takt. Kad dijete zvuk forsira, balon podrhtava, a redak kaže „Nježniji zrak“.',
      how: 'Odigrajte krug na početku vježbanja, odmah nakon ugađanja. Dijete neka udahne kad redak kaže „Udahni“, a zatim svira nježno i mirno. Tipkom Odaberi izaberite tonove i ubacite među njih one nove.',
      shotAlt:
        'Igra Drži: balon s oznakom g gotovo do pune veličine, redak „Nježno i mirno“ i grif za g iznad njega.',
    },
    scales: {
      title: 'Ljestvice: napamet, nota po nota',
      does: 'Dijete na flauti svira ljestvicu ili akord, a zadana je samo prva nota. Svaka točna nota pojavi se na crtovlju, a igra čeka sljedeću. Kad nota nije točna, redak kaže „Pokušaj ponovno“. Nakon drugog promašaja igra pokaže notu i njezin grif, a ljestvica se nastavlja odatle.',
      why: 'Vježba se samo jedno, pamćenje: koje note dolaze i kojim redom, prema gore i natrag. Zato nema otkucaja, a ritam, glasnoća i ton se ne ocjenjuju. Za ljestvicu uz otkucaje, sa svim notama pred očima, otvorite jednu iz knjižnice pjesama i pritisnite „Poslušaj me“.',
      how: 'Počnite s ljestvicom koju je zadao nastavnik, u jednoj oktavi. Igra se otvara s četiri sličice: ljestvice, akordi, kromatske ljestvice i septakordi. Dodirnite jednu, a zatim naljepnicu koju dijete želi svirati. Dodir na ime ljestvice produljuje je. Krug u kojem nijednu notu nije trebalo pokazati ispuni dio njezine naljepnice.',
      shotAlt:
        'Igra Ljestvice: G-dur u jednoj oktavi, prve note na crtovlju, mjesto s upitnikom za sljedeću i redak „Odsviraj sljedeću notu“.',
    },
    pick: {
      title: 'Odaberi: koje note',
      does: 'Odaberi otvara svih petnaest nota koje igre mogu tražiti, od c1 dvije oktave naviše. Dodir uključuje ili isključuje notu, a jedan prekidač određuje hoće li se nota čuti kad je dijete pronađe.',
      why: 'Koje se note vježbaju, odlučuju dijete i nastavnik, pa aplikacija nikad sama ne dodaje note.',
      how: 'Uključite note koje je dijete upoznalo na satu i nijednu drugu. Isti izbor vrijedi za igre Nađi, Slušaj i Drži, pa te note vježbaju sve tri.',
      shotAlt: 'Biranje nota: petnaest tipki s notama, uključene su c1 do g1, prekidač za zvuk i tipka U redu.',
    },
    chart: {
      title: 'Tablica grifova',
      does: 'Dijete dodirne slovo, uz ♯♭ za povišen ili snižen ton, i vidi taj ton u svakoj oktavi koju flauta svira: na crtovlju, po imenu i kao tipke flaute, a one koje treba pritisnuti su ispunjene. Označene su lijeva i desna ruka. Dodir na grif otvara taj ton u štimeru.',
      why: 'Nacrtana je onako kako nastavnici flaute učenicima rukom ispisuju grifove: svaka tipka koncertne flaute tamo gdje je na rukom pisanom listu, zajedno s onima za trilere.',
      how: 'Otvorite je kad god dijete nije sigurno u neki ton u skladbi, zatim dodirnite grif i provjerite ton u štimeru.',
      shotAlt:
        'Ekran Grifovi: g u tri oktave, svaki na malom crtovlju uz tipke flaute, od kojih su ispunjene one koje treba pritisnuti, a ispod su tipke sa slovima.',
    },
  },
  corner: {
    nav: 'Za roditelje',
    title: 'Kutak za roditelje',
    lead: 'Jedan dio aplikacije namijenjen je vama, a ne djetetu. Skriva se iza robota na vrhu ekrana.',
    card: 'Zasluge: držite prst na robotu',
    parts: {
      has: 'Što je unutra',
      why: 'Zašto je skriven',
      how: 'Kako ga koristiti',
    },
    has: 'Držite prst na robotu na vrhu aplikacije i otvorit će se zasluge, s verzijom aplikacije, adresom ove stranice kao poveznicom te imenima onih koji stoje iza aplikacije i njezinih zvukova.',
    why: 'Dugi pritisak način je ulaska za roditelje. Kratki dodir na robota je za dijete: pokreće obilazak otvorenog ekrana. Zasluge su za vas i u njima nema ničega čime bi se dijete igralo.',
    how: 'Ovdje provjerite verziju kad javljate problem, a dodirom na adresu otvorite ovu stranicu. Nove skladbe dolaze preko 📂 na ekranu Pjesmice.',
    shotAlt:
      'Zasluge iznad ekrana Pjesmice: ime i verzija aplikacije, adresa stranice, autorska prava, retci o robotu i zvukovima flaute i klavira te tipka U redu.',
    feedback: {
      title: 'Javite nam kako ide',
      text: 'Gdje je vaše dijete zapelo, a što mu se svidjelo? Roditelji i nastavnici flaute, dovoljna je rečenica ili dvije.',
      link: 'Pišite nam',
    },
  },
  toChapters: 'Sva poglavlja',
  cta: {
    title: 'Isprobajte na sljedećem vježbanju',
    text: 'Flute Assistant je besplatan, bez oglasa i bez računa.',
  },
};
