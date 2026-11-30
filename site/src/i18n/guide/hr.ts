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
      'Vodič za roditelje i nastavnike flaute: čemu služi svaki ekran aplikacije Flute Assistant, zašto je takav, kako ga koristiti kod kuće i koju vještinu na flauti vježba.',
  },
  nav: 'Vodič za vježbanje',
  title: 'Kako Flute Assistant pomaže djetetu vježbati',
  lead: 'Šetnja kroz sve ekrane: čemu koji služi, zašto radi baš tako i kako od njega dobiti najviše kod kuće. Za roditelje i nastavnike flaute.',
  routine: {
    title: 'Kratko vježbanje, od početka do kraja',
    lead: 'Evo jednog načina, redom kojim često ide i sat. Dodirnite korak da pročitate više.',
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
  },
  chapters: {
    flute: {
      title: 'Skladba: na papiru, u uhu, na flauti',
      lead: 'Ekran Flauta mjesto je gdje skladba živi. Dijete je zapiše, posluša, a zatim odsvira na pravoj flauti dok mobitel sluša.',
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
      title: 'Čitanje, slušanje i dugi tonovi, kao igre',
      lead: 'Ekran Note ima tri kratke igre. Dvije se igraju prstom na crtovlju, treća flautom.',
    },
    fingers: {
      title: 'Svaki grif, nacrtan kako ga crta nastavnik',
      lead: 'Ekran Grifovi tablica je grifova kakvu nastavnik ispiše rukom, za svaki ton koji flauta svira.',
    },
  },
  cards: {
    write: {
      title: 'Zapisivanje pjesmice',
      does: 'Dijete pritišće šarene tipke sa slovima i pjesmica se pojavljuje na pravom crtovlju, zajedno s taktnim crtama i imenima nota ispod. Četiri tipke iznad biraju oktavu, ♯♭ sljedeću notu povisi ili snizi, a ⌒ je poveže s prethodnom. Tu su i tipke za stanku i za udah. Nota traje onoliko koliko se tipka drži, od brze šesnaestinke do cijele note. Dodirom na već zapisanu notu dijete je odabire, pa je može promijeniti ili obrisati.',
      why: 'Crtovlje zapisuje pjesmicu kao tiskana knjiga, pa dijete ovdje vidi ono što ga čeka u početnici. Trajanje dolazi samo od držanja tipke. Tipki za notne vrijednosti nema, pa ekran ostaje pregledan. Svaka tipka pokazuje točno onu notu koju zapisuje, zajedno s oktavom, a aplikacija nikad ne određuje oktavu umjesto djeteta.',
      how: 'Zajedno prepišite u knjigu nekoliko taktova skladbe koja se ovaj tjedan vježba i naglas izgovarajte ime svake note. Zatim predajte mobitel djetetu da zapiše svoju pjesmicu. Izmišljanje je brz način da čuje što rade duga nota, stanka ili luk.',
      shotAlt:
        'Ekran Flauta: pjesmica od sedam nota na crtovlju s imenima ispod, posljednja nota raste dok se njezina tipka drži, četiri tipke za oktave, sedam tipki sa slovima te tipke za predznake, lukove, stanke i udahe.',
    },
    play: {
      title: 'Odsviraj: kako to zvuči',
      does: 'Odsviraj odbroji jedan takt, a zatim odsvira pjesmicu zvukom prave, snimljene flaute. Životinja skakuće s note na notu, a crtovlje klizi ispod nje, pa nota koja zvuči uvijek stoji na istom mjestu na ekranu.',
      why: 'Zvuk je snimljena flauta, pa dijete čuje zvuk kakav treba imati i njegova flauta. Odbrojavanje je isto kao kod „Poslušaj me“. Glazba klizi, a životinja stoji na mjestu, jer je djetetu bilo teško pratiti životinju koja skače amo-tamo.',
      how: 'Poslušajte jednom i pokazujte svaku notu dok zvuči. Poslušajte ponovno s flautom u rukama, a dijete neka hvata note bez puhanja. Ako pjesmica proleti prebrzo, najprije smanjite brzinu.',
      shotAlt:
        'Odsviraj usred pjesmice: zec iznad note koja zvuči, a ona je žuto zaokružena na crtovlju i u retku s imenima; ispod je tipka Stani.',
    },
    listen: {
      title: 'Poslušaj me: na pravoj flauti',
      does: 'Dijete svira pjesmicu na svojoj flauti dok mobitel sluša. Prvo dođe takt odbrojavanja, jedan kamen za svaki otkucaj. Zatim pjesmica krene odabranom brzinom uz otkucaje i ne čeka nikoga. Kad prođe vrijeme neke note, nota dobije znak. Zvjezdica znači da je bila dobra. Strelica lijevo ili desno znači da je došla prerano ili prekasno, a strelica dolje ili gore da je bila previsoka ili preniska. Pješčani sat ili ruka znače da je puštena prerano ili držana predugo, a škare da su dvije povezane note odvojene jezikom. Jedan redak ispod crtovlja kaže što promijeniti.',
      why: 'Ritam vodi jer je to tražila nastavnica flaute: držati ujednačen puls i nastaviti dalje nakon pogreške ono je što početniku najviše nedostaje. Odbrojavanje je red kamenja jer dijete nije znalo kada početi. Znakovi pokazuju smjer i ne daju ocjenu, a ne spremaju se. Ni tu aplikacija ne nagađa: kad ne može točno znati kada se otkucaj čuo, znakove za prerano i prekasno potpuno izostavi. Stanke se nikad ne ocjenjuju. Zvuk se obrađuje na mobitelu dok dijete svira i nikad se ne snima niti šalje.',
      how: 'Počnite sporije nego što se čini potrebnim, s pužem ili kornjačom. Neka dijete učini ono što kaže redak ispod crtovlja, pa krenite ponovno. Kad sviranje donese uglavnom zvjezdice, malo povećajte brzinu. Ako sviranje završi retkom „Probaj sporije“, poslušajte savjet. Mobitel stavite na stalak za note, blizu flaute. Kad je ritam siguran, probajte isključiti otkucaje zvoncem na ploči za brzinu.',
      shotAlt:
        'Poslušaj me pri kraju pjesmice: dvije zvjezdice, strelica desno ispod note koja je zakasnila, strelica dolje ispod previsoke note i redak „Malo niže“.',
    },
    speed: {
      title: 'Brzina i takt',
      does: 'Dodir na bubanj na vrhu crtovlja otvara metronomov krug za tempo odmah tu: pet životinja od puža do geparda za brzinu, − i + za dvije do šest doba u taktu te zvonce koje uključuje ili isključuje otkucaje, u „Poslušaj me“ i u odbrojavanju prije Odsviraj.',
      why: 'U aplikaciji je jedna brzina: promijenite je ovdje ili na ekranu Metronom i mijenja se na oba mjesta, a svaka knjiga pamti svoju. Zvonce postoji jer bi stišavanje mobitela utišalo i Odsviraj.',
      how: 'Odaberite najsporiju životinju uz koju dijete može odsvirati cijelu pjesmicu bez zastajanja. Gepard može pričekati. Broj doba uskladite sa skladbom i gledajte kako se taktne crte na crtovlju pomiču s njim.',
      shotAlt:
        'Ploča za brzinu na ekranu Flauta: četiri mjehurića za dobe između − i +, krug za tempo s pet životinja i zecom na gumbu, zvonce i tipka U redu.',
    },
    books: {
      title: 'Šest knjiga i knjižnica pjesama',
      does: 'Šest knjiga čuva šest pjesmica. Svaka ima slatkiš na koricama i ispod njega prve note svoje pjesmice. Nove pjesme čekaju u knjižnici pjesama na ovoj stranici: dodirnite jednu na mobitelu, otvorite je aplikacijom Flute Assistant i odaberite knjigu u koju ide. Odrasla osoba može otvoriti i MusicXML datoteku koja je već na mobitelu: dugim pritiskom na robota na vrhu aplikacije, a zatim dodirom na „Otvori datoteku s pjesmom“.',
      why: 'Dijete koje ne čita imena datoteka ipak će pronaći knjigu s lizalicom. Knjižnica i biranje datoteke skriveni su iza dugog pritiska na robota, pa s djetetovih ekrana ništa ne vodi izvan aplikacije.',
      how: 'U knjigama držite skladbe sa sata. Nastavnik može skladbu zapisati u programu za note, spremiti je kao MusicXML i poslati obitelji. Aplikacija prima jednostavne jednoglasne pjesme i javlja kad datoteka sadrži nešto što još ne zna zapisati. Nova pjesma zamjenjuje ono što je odabrana knjiga čuvala, zato odaberite praznu (ili onu s kojom se možete oprostiti).',
      shotAlt:
        'Polica sa šest knjiga ispod riječi „Dodirni knjigu za novu pjesmu“; prva knjiga pokazuje note pjesmice koju čuva, ostale su prazne.',
    },
    ring: {
      title: 'Krug za tempo sa životinjama',
      does: 'Dijete povlači žuti gumb po krugu ili dodirne životinju da skoči na njezinu brzinu: puž, kornjača, patka, zec ili gepard. Tipke − i + biraju od dvije do šest doba u taktu, a prva doba svakog takta zvuči više. Dok metronom kuca, životinja skakuće na svaku dobu baš kad se ona čuje. Metronom kuca i dok je otvorena druga aplikacija, a zaustavlja se iz obavijesti.',
      why: 'Talijanske oznake tempa i broj otkucaja u minuti stručni su izrazi koje dijete u osnovnoj školi ne poznaje, pa su brzine pet životinja, a broj brzine stoji u sredini kruga. Tapkanje tempa, podjele dobe i drugi zvukovi otkucaja izostavljeni su da ekran ostane jednostavan.',
      how: 'Koristite ga za sve što nije u aplikaciji: ljestvice, duge tonove, početnicu. Prije sviranja neka dijete ritam otplješće ili izgovori uz otkucaje, a kod spore životinje ostanite dok skladba ne zazvuči ujednačeno.',
      shotAlt:
        'Ekran Metronom dok kuca: dobe takta kao mjehurići sa životinjom na onoj koja zvuči i krug za tempo s pužem, kornjačom, patkom, zecom i gepardom.',
    },
    which: {
      title: 'Koji? Ime tona koji zvuči',
      does: 'Dijete odsvira bilo koji ton. Štimer ga imenuje, pokaže njegovu kućicu i mjehurić koji lebdi iznad ili ispod nje, a ispod je grif tog tona. Kad ton nije čist, jedan redak kaže na koju stranu malo zakrenuti flautu: „Zakreni flautu malo k sebi“ ili „Zakreni flautu malo od sebe“. Kad se mjehurić smjesti u kućicu, redak kaže „Savršeno!“.',
      why: 'Kazaljka i broj početniku kažu da nešto nije u redu, ali ne i što učiniti. Zato ovdje nema brojeva, samo smjer i način. Granica za čist ton malo je šira nego na štimeru za profesionalce, jer dječji ton podrhtava.',
      how: 'Posegnite za njim kad neki ton zvuči čudno: je li to uopće ton koji je dijete htjelo odsvirati? Ako štimer imenuje neki drugi ton, pogledajte prste na ekranu Grifovi. Tražite jedan dug, miran ton, blizu mobitela.',
      shotAlt:
        'Prikaz Koji? u štimeru čuje malo prenizak a: mjehurić ispod kućice, strelica prema gore, redak „Zakreni flautu malo od sebe“ i grif za a.',
    },
    tune: {
      title: 'Ugodi: jedan ton, dok ne dođe kući',
      does: 'Dijete dvjema strelicama odabere ton, dodirne kućicu da ga čuje, zatim ga odsvira i dovede mjehurić u kućicu. Tu je svaki ton flaute, od najnižeg c pa tri oktave naviše, svaki sa svojim grifom. Redak kaže što promijeniti: kod tona a spominje glavu flaute, kod ostalih zakretanje flaute. Ako umjesto njega iskoči oktava iznad ili ispod, traži nježniji ili brži zrak, a za bilo koji drugi krivi ton kaže „Provjeri prste“.',
      why: 'Ugađanje na odabrani ton drži cilj na mjestu. Ako dijete zabunom odsvira drugi ton, štimer ne pomiče cilj: odsvirani ton pokaže se u svojoj boji na vrhu ili na dnu prozora, pa krivi ton i nečist ton izgledaju različito. Oktava iznad ili ispod dobiva svoju poruku jer početnik prepuhne ili premalo puhne, a to se popravlja zrakom, ne prstima.',
      how: 'Svako vježbanje počnite ovdje, dugim tonom a. Zatim uzmite dva ili tri tona iz skladbe koji zvuče nečisto i svaki držite dok ne dođe kući. To je vježba dugih tonova s ciljem pred očima.',
      shotAlt:
        'Prikaz Ugodi u štimeru: a1 u svojoj kućici između dviju strelica kojima se bira ton, redak „Odsviraj a1“ i grif za a ispod.',
    },
    howtotune: {
      title: 'Kako ugoditi flautu',
      does: 'Četiri kartice sa slikama: „Prvo zagrij flautu“, „Ugodi na a1“ pomicanjem glave flaute unutra ili van za debljinu novčića, „Provjeri svaki ton“ i „Jedan ton još ne štima?“. Kartice se otvaraju dodirom na štimerov redak kad god on govori o glavi flaute ili o zakretanju flaute.',
      why: 'Kad početnik zna da je ton prenizak, još ne zna što promijeniti na flauti. To pokazuju kartice. Svaka je slika s rečenicom ili dvije, jer ih čita dijete koje drži flautu.',
      how: 'Jednom zajedno prođite sve četiri kartice, s flautom u ruci. Nakon toga prve dvije postaju rutina prije svakog vježbanja: nekoliko dugih tonova da se flauta zagrije, zatim a.',
      shotAlt:
        'Druga kartica vodiča Kako ugoditi flautu: dva crteža flaute, jedan s glavom gurnutom unutra i jedan s izvučenom, iznad riječi „Ugodi na a1“.',
    },
    find: {
      title: 'Nađi: od imena do mjesta',
      does: 'Pojavi se ime note, a dijete prstom klizi gore-dolje po crtovlju do njezine crte ili praznine i pusti. Deset nota čini krug. Pogoci zaredom pale plamičke, a krug završava peharom.',
      why: 'Na ekranu nema brojeva: krug završava peharom i tipkama nota koje su bile tražene, bez ocjene. Dodir koji se prekine ne računa se kao odgovor, a nota koju dijete dovoljno često pronađe iz prve dobije zvjezdicu na svojoj tipki.',
      how: 'Jedan krug dnevno sasvim je dovoljan. Tipkom Odaberi ograničite krug na note skladbe koja se upravo vježba i dodajte novu notu kad god je doda nastavnik.',
      shotAlt:
        'Igra Nađi: tražen je c1 i pronađen na crtovlju, četiri plamička za četiri pogotka zaredom i četiri zvjezdice za dosadašnji dio kruga.',
    },
    hear: {
      title: 'Slušaj: od zvuka do papira',
      does: 'Mobitel odsvira kratku frazu i pokaže njezinu prvu notu na crtovlju. Dijete ostatak zapiše po sluhu, notu po notu, istim kliženjem i puštanjem. Tipka sa zvučnikom odsvira frazu ponovno, koliko god puta treba.',
      why: 'To je isto crtovlje, ali po sluhu. Fraze počinju s dvije note, rastu do četiri kako uspijevaju, a nakon pogreške se opet skrate. Kreću se u sekundama i tercama jer početnik korake čuje mnogo prije skokova.',
      how: 'Neka dijete frazu najprije otpjeva, pa je tek onda zapiše. Ponovno slušanje uvijek je dopušteno. U početku u Odaberi ostavite tek nekoliko nota.',
      shotAlt:
        'Igra Slušaj: prva nota fraze na crtovlju, mjesto s upitnikom za sljedeću i tipka sa zvučnikom koja frazu svira ponovno.',
    },
    hold: {
      title: 'Drži: dugi tonovi s balonom',
      does: 'Dijete odsvira ton koji piše na balonu i drži ga. Balon raste dok taj ton zvuči i pukne kad se napuni, nakon takta od četiri spore dobe. Ako se ton prekine, balon splasne i spreman je za novi pokušaj. Drugi ton ne napuhuje balon: pokaže se pokraj njega, a redak kaže što promijeniti. Iznad balona je grif tog tona.',
      why: 'Da balon na kraju pukne, dječja je zamisao, s prvog isprobavanja igre. Glasnoća, intonacija i držanje dulje od punog balona nikad se ne ocjenjuju; kad dijete zvuk forsira, redak samo kaže „Nježno i mirno“. Svaki balon traži isti puni takt.',
      how: 'Odigrajte krug na početku vježbanja, odmah nakon ugađanja. Dijete neka udahne kad redak kaže „Udahni“, a zatim svira nježno i mirno. Tipkom Odaberi izaberite tonove i ubacite među njih one nove.',
      shotAlt:
        'Igra Drži: balon s oznakom g1 gotovo do pune veličine, redak „Nježno i mirno“ i grif za g iznad njega.',
    },
    pick: {
      title: 'Odaberi: koje note',
      does: 'Odaberi otvara svih petnaest nota koje igre mogu tražiti, od c1 dvije oktave naviše. Dodir uključuje ili isključuje notu, a jedan prekidač određuje hoće li se nota čuti kad je dijete pronađe.',
      why: 'Koje se note vježbaju, odlučuju dijete i nastavnik, pa aplikacija nikad sama ne dodaje note.',
      how: 'Uključite note koje je dijete upoznalo na satu i nijednu drugu. Isti izbor vrijedi za sve tri igre, pa te note vježbaju i Slušaj i Drži.',
      shotAlt: 'Biranje nota: petnaest tipki s notama, uključene su c1 do g1, prekidač za zvuk i tipka U redu.',
    },
    chart: {
      title: 'Tablica grifova',
      does: 'Dijete dodirne slovo, uz ♯♭ za povišen ili snižen ton, i vidi taj ton u svakoj oktavi koju flauta svira: na crtovlju, po imenu i kao tipke flaute, a one koje treba pritisnuti su ispunjene. Označene su lijeva i desna ruka. Dodir na grif otvara taj ton u štimeru.',
      why: 'Tražila ju je nastavnica flaute, i nacrtana je onako kako ta nastavnica učenicima rukom ispisuje grifove: svaka tipka koncertne flaute tamo gdje je na rukom pisanom listu, zajedno s onima za trilere.',
      how: 'Otvorite je kad god dijete nije sigurno u neki ton u skladbi. Brzi pogled bolji je od pogađanja. Zatim dodirnite grif i provjerite ton u štimeru.',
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
    has: 'Držite prst na robotu na vrhu aplikacije i otvorit će se zasluge: verzija aplikacije, dvije tipke, adresa ove stranice i odakle su robot i zvuk flaute. „Knjižnica pjesama“ otvara pjesme s ove stranice u pregledniku mobitela. „Otvori datoteku s pjesmom“ otvara birač datoteka na mobitelu, za MusicXML datoteku. Pjesma otvorena na bilo koji od ta dva načina stiže na policu ekrana Flauta, a dodir na knjigu sprema je u nju.',
    why: 'Dugi pritisak način je ulaska za roditelje, pa s djetetovih ekrana ništa ne vodi izvan aplikacije. Dvije tipke i adresa stranice jedini su putovi iz aplikacije na internet i svi su ovdje.',
    how: 'Tipkom „Knjižnica pjesama“ pronađite nove skladbe: dodirnite pjesmu na stranici, otvorite je aplikacijom Flute Assistant i odaberite knjigu. Datoteku od nastavnika najprije spremite na mobitel, a zatim je odaberite tipkom „Otvori datoteku s pjesmom“: dodir na datoteku u upravitelju datoteka možda uopće neće ponuditi Flute Assistant.',
    shotAlt:
      'Zasluge iznad ekrana Flauta: ime i verzija aplikacije, tipke Knjižnica pjesama i Otvori datoteku s pjesmom, adresa stranice, autorska prava, retci o robotu i zvuku flaute te tipka U redu.',
  },
  toChapters: 'Sva poglavlja',
  cta: {
    title: 'Isprobajte na sljedećem vježbanju',
    text: 'Flute Assistant je besplatan, bez oglasa i bez računa.',
  },
};
