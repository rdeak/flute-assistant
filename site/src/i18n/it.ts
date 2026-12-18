// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

import type { Strings } from './types';
// With its extension, so a script or a test run by node alone can import this file.
import { guideIt } from './guide/it.ts';

// Italian. The site's sentences speak to the grown-ups (Lei) and name no child's gender where a turn of phrase avoids
// it; a button or a link keeps the short imperative Italian pages use (Vai, Scarica, Leggi). What the app names takes the app's own word
// (values-it/strings.xml: Canzoni, Accordatore, Posizioni, Ascoltami, Tieni), the notes in fixed do (Do³, La³).
// Where the app has no word, the Play listing's glossary gives it (docs/superpowers/specs/2026-12-17-four-more-languages-glossaries.md).
export const it: Strings = {
  meta: {
    title: 'Flute Assistant: accordatore, metronomo e note di flauto per bambini',
    description:
      'App gratuita per Android che ascolta i bambini mentre suonano il flauto. Senza pubblicità, offline: accordatore, metronomo, giochi di note e posizioni.',
  },
  skipLink: 'Vai al contenuto',
  languageMenu: 'Lingua',
  getApp: 'Scarica',
  nav: { main: 'Principale', footer: 'Piè di pagina' },
  hero: {
    eyebrow: 'Per bambine e bambini che imparano il flauto',
    title: 'L’app di flauto che ascolta i bambini mentre suonano',
    lead: 'I bambini suonano una canzone sul proprio flauto. Flute Assistant ascolta a tempo, mette una stella sotto ogni nota giusta e mostra cosa cambiare nelle altre.',
    chips: ['Gratis', 'Senza pubblicità', 'Funziona offline'],
    platform: 'Per telefoni e tablet Android',
  },
  badgeAlt: 'Disponibile su Google Play',
  store: {
    alts: {
      listen:
        'Tu suoni, io ascolto! «Ascoltami» verso la fine di una canzone: stelle sotto le note giuste, una freccia sotto una nota arrivata tardi e una sotto una nota troppo acuta, e la riga «Un po’ più grave».',
      write:
        'Scrivi una canzone. Riascoltala. La schermata Canzoni durante la scrittura: una breve canzone su un pentagramma con i nomi delle note, l’ultima nota evidenziata in giallo, i sette tasti colorati da Do a Si e un pulsante OK.',
      tuner:
        'Riporta la nota a casa. L’accordatore sente un La³ un po’ calante: la nota sotto il suo anello, una freccia verso l’alto e la riga «Ruota il flauto un po’ in fuori».',
      hold: 'Tieni la nota, scoppia il palloncino! Il gioco Tieni: un palloncino con Sol³ che cresce fino alla sua grandezza piena, con la posizione di Sol³ sopra.',
      metronome:
        'Dalla lumaca al ghepardo. Il metronomo mentre suona: i movimenti di una battuta come bolle e l’anello di cinque animali, alla velocità del coniglio.',
      find: 'Trova la nota sul pentagramma. Il gioco Trova: «Proprio così!» sopra la nota richiesta, trovata sul pentagramma, con fiammelle per i colpi di fila e stelle per il giro fin qui.',
      fingers:
        'La posizione di ogni nota. La schermata Posizioni: Sol in tre ottave, ognuno su un piccolo pentagramma accanto alle chiavi del flauto, con le chiavi da premere annerite.',
      tunes:
        'Altre canzoni da suonare. Il pannello che la cartella apre nella schermata Canzoni: la riga che dice in quale canzone entra il brano, sopra due pulsanti, «Canzoni sul sito» e «Un file sul telefono».',
    },
    graphicAlt: 'Flute Assistant: il robot che suona il flauto, le parole «Suoni il flauto? Ti ascolto!» e i sette tasti delle note, da Do a Si.',
  },
  tabs: { flute: 'Canzoni', metronome: 'Metronomo', tuner: 'Accordatore', notes: 'Note', fingers: 'Posizioni' },
  listen: {
    title: 'Come funziona «Ascoltami»',
    steps: [
      { title: 'Il conto', text: 'L’animale saltella su una fila di sassi, uno per ogni clic, poi la canzone parte.' },
      { title: 'Seguire il tempo', text: 'La canzone va avanti alla velocità scelta e non si ferma per gli errori.' },
      {
        title: 'Vedere cosa cambiare',
        text: 'Una stella vuol dire che la nota era giusta. Una freccia dice se è arrivata presto o tardi, o se era troppo acuta o troppo grave, e una riga dice cosa correggere.',
      },
    ],
    why: 'Tenere un tempo regolare e andare avanti dopo un errore è ciò che costa di più a chi comincia, per questo guida il tempo. I segni indicano la strada senza punteggi, e niente viene salvato o registrato.',
  },
  screens: {
    title: 'Ogni schermata, un aiuto per il flauto',
    lead: 'Ogni schermata esercita qualcosa che serve a chi inizia il flauto. I dettagli sono nella guida allo studio.',
    more: 'Come aiuta',
    library: 'Sfoglia la raccolta di canzoni',
    cards: {
      write: {
        title: 'Scrivere una canzone e riascoltarla',
        text: 'Tenendo premuto un tasto si scrive una nota lunga, con un tocco breve una corta. La canzone appare su un vero pentagramma, e «Suona» la fa sentire col suono del flauto.',
      },
      tuner: {
        title: 'Riportare la nota a casa',
        text: 'Nomina ogni nota suonata. Se ne sceglie una e si guida la bolla nel suo anello: una riga dice cosa cambiare, senza numeri da leggere.',
      },
      hold: {
        title: 'Tenere la nota fino allo scoppio del palloncino',
        text: 'Si suona una nota e la si tiene. Il palloncino cresce finché dura la nota e scoppia dopo una battuta intera.',
      },
      metronome: {
        title: 'Dalla lumaca al ghepardo',
        text: 'Cinque animali, dalla lumaca al ghepardo, danno la velocità. Il clic continua mentre lo spartito è aperto in un’altra app.',
      },
      find: {
        title: 'Trovare la nota',
        text: 'Si fa scorrere la nota sulla sua linea o nel suo spazio del pentagramma. In Ascolta si scrive a orecchio una breve canzone.',
      },
      tunes: {
        title: 'Altre canzoni da suonare',
        text: 'La nostra raccolta di canzoni ne ha {count}, gratis, dalle filastrocche ai canti di Natale, per livello e lunghezza. Si aprono nell’app, come il file MusicXML di un insegnante.',
      },
      fingers: {
        title: 'La posizione di ogni nota',
        text: 'Ogni nota dal Do³ in su per tre ottave, su una tabella con le chiavi del flauto traverso e quelle da premere annerite.',
      },
    },
  },
  who: {
    title: 'Per genitori e insegnanti di flauto',
    parents: {
      title: 'Genitori',
      points: [
        'Pulsanti grandi e quasi niente da leggere, così i bambini trovano la strada da soli.',
        'Un giro di un gioco o di una canzone dura pochi minuti.',
        'Dopo un giro, i segni mostrano com’è andata. Nessun punteggio viene conservato.',
        'La guida allo studio su questo sito mostra cosa esercita ogni schermata, con una breve routine da seguire a casa.',
      ],
      guide: 'Leggi la guida allo studio',
    },
    teachers: {
      title: 'Insegnanti di flauto',
      points: [
        'Scelga il brano della settimana nella raccolta di canzoni gratuita, per livello e lunghezza, oppure invii il suo come file MusicXML.',
        'Il metronomo continua a battere mentre il metodo è aperto in un’altra app.',
        'La tabella delle posizioni è disegnata come un insegnante disegna le posizioni a mano.',
      ],
      guide: 'Scopri come ogni schermata aiuta a studiare',
      share: 'Condividi la pagina',
      shareText: 'Flute Assistant: un’app di flauto gratuita per bambini che iniziano',
      copied: 'Link copiato',
    },
  },
  access: {
    title: 'Accessibilità',
    items: [
      {
        icon: '🎨',
        title: 'Adatta ai bambini daltonici',
        text: 'Ogni nota mostra il suo nome: sui tasti, sotto il pentagramma, sui palloncini e nell’accordatore. Il colore non è mai l’unico indizio.',
      },
      {
        icon: '🔊',
        title: 'In parte pronta per TalkBack',
        text: 'Ogni pulsante ha un nome, e le righe delle schermate Canzoni, Accordatore e Note sono impostate per essere lette quando cambiano. Per leggere il pentagramma e i disegni delle posizioni serve ancora la vista.',
      },
      {
        icon: '🌙',
        title: 'Giorno, notte e in orizzontale',
        text: 'Un aspetto notturno per studiare la sera, una vista orizzontale per il telefono sul leggio e uno schermo che resta acceso mentre si suona.',
      },
    ],
  },
  promises: {
    title: 'Per i grandi',
    items: [
      { icon: '🎁', text: 'Gratis' },
      { icon: '🚫', text: 'Senza pubblicità' },
      { icon: '🙂', text: 'Nessun account' },
      { icon: '🔒', text: 'Niente registrato o inviato' },
      { icon: '📴', text: 'Funziona offline' },
      { icon: '🧒', text: 'PEGI 3' },
    ],
    privacyLink: 'Leggi l’informativa sulla privacy',
  },
  faq: {
    title: 'Le domande dei genitori',
    items: [
      {
        q: 'Flute Assistant è gratis?',
        a: 'Sì. Scaricarla e usarla è gratis, senza pubblicità, senza acquisti in-app e senza abbonamento.',
      },
      {
        q: 'Per che età è?',
        a: 'Per bambini della scuola primaria, più o meno dai 6 ai 12 anni, che iniziano il flauto. La usano anche principianti più grandi.',
      },
      {
        q: 'Come posso aiutare a studiare a casa?',
        a: 'Uno studio breve può seguire un ordine: accordare sul La³, qualche nota lunga con Tieni, ascoltare il brano con «Suona», suonarlo con «Ascoltami», poi un giro di Trova. La [[guida allo studio|guide]] spiega ogni passo e cosa esercita.',
      },
      {
        q: 'Serve un flauto vero?',
        a: 'Per alcune schermate. Scrivere una canzone e riascoltarla, i giochi Trova e Ascolta, il metronomo e la tabella delle posizioni funzionano senza. L’accordatore, «Ascoltami» e i giochi Tieni e Scale ascoltano un flauto vero.',
      },
      {
        q: 'Con quale flauto funziona?',
        a: 'Con il flauto traverso, dal Do³ in su per tre ottave: il flauto digitale, l’accordatore e la tabella delle posizioni coprono questa estensione. Il metronomo va bene per qualsiasi strumento.',
      },
      {
        q: 'Mostra le posizioni del flauto?',
        a: 'Sì. La schermata Posizioni mostra ogni nota dal Do³ in su per tre ottave, su una tabella con le chiavi del flauto traverso e quelle da premere annerite. L’accordatore mostra la posizione della nota che si sta accordando.',
      },
      {
        q: 'È adatta ai bambini daltonici?',
        a: 'Sì. Ogni nota mostra il suo nome, sui tasti, sotto il pentagramma del flauto, nell’accordatore, in Trova e sui palloncini di Tieni, così chi vede i colori in modo diverso non deve mai distinguere le note dal colore.',
      },
      {
        q: 'Può usarla chi non vede?',
        a: 'In parte. Con TalkBack, il lettore di schermo di Android, ogni pulsante ha un nome, il metronomo funziona a orecchio e le righe delle schermate Canzoni, Accordatore e Note sono impostate per essere lette quando cambiano. Per leggere il pentagramma e i disegni delle posizioni serve la vista, quindi i giochi di note e la tabella delle posizioni sono difficili da usare senza.',
      },
      {
        q: 'Come si accorda un flauto con l’app?',
        a: 'Apra l’Accordatore, scelga La³ in «Accorda» e suoni un La³ lungo e fermo. Se resta sopra il suo anello, l’accordatore dice di tirare un po’ fuori la testata; toccando quel consiglio compaiono quattro immagini su come accordare il flauto. Sulle altre note dice cosa cambiare, per esempio ruotare il flauto un po’ in dentro. Quando la nota arriva a casa, dice «Perfetto!».',
      },
      {
        q: 'Posso aggiungere canzoni mie?',
        a: 'Sì, come file MusicXML (.musicxml o .mxl). Il modo più semplice è la [[raccolta di canzoni]] di questo sito: nell’app tocchi 📂 sulla scheda della canzone, poi «Canzoni sul sito», tocchi una canzone e apra il download con Flute Assistant. Per il file di un insegnante tocchi invece «Un file sul telefono». L’app accetta canzoni su una sola riga, con armatura di chiave, levare e ritornelli, e lo dice quando un file contiene qualcosa che non sa ancora scrivere. La canzone nuova entra nella canzone aperta e sostituisce ciò che conteneva, quindi ne apra prima una vuota.',
      },
      {
        q: 'Serve internet?',
        a: 'No. L’app funziona offline e non si collega mai da sola a internet. Solo la raccolta di canzoni, una pagina di questo sito, ha bisogno di una connessione.',
      },
      {
        q: 'Perché chiede il microfono?',
        a: 'L’accordatore, «Ascoltami» e i giochi Tieni e Scale devono sentire il flauto. Il suono viene analizzato nella memoria del telefono mentre si suona, e non viene mai registrato, salvato o inviato da nessuna parte.',
      },
      {
        q: 'C’è un angolo per i grandi?',
        a: 'Sì: tenga premuto il robot in cima all’app. Si aprono i crediti, con la versione dell’app e un link a questo sito. Le canzoni nuove entrano dalla schermata Canzoni, con 📂 sulla scheda della canzone.',
      },
      {
        q: 'Esiste una versione per iPhone o iPad?',
        a: 'Non ancora. Flute Assistant è per telefoni e tablet Android (Android 7.0 o successivo), su Google Play.',
      },
      {
        q: 'In quali lingue è?',
        a: 'Inglese, croato, spagnolo, italiano, tedesco e francese. Segue la lingua del telefono, e la bandiera in cima allo schermo la cambia.',
      },
    ],
  },
  cta: {
    title: 'Pronti a suonare?',
    text: 'Scarichi Flute Assistant gratis: la prima canzone può suonare già oggi, a passo di lumaca se serve.',
    qr: 'Al computer? Inquadri questo codice con il telefono Android per aprire Google Play.',
    qrAlt: 'Codice QR che apre Flute Assistant su Google Play',
  },
  footer: {
    madeBy: 'Fatto in Croazia da Bertlab d.o.o.',
    contact: 'Contatti',
    privacy: 'Informativa sulla privacy',
    home: 'Pagina iniziale',
    playTrademark: 'Google Play e il logo Google Play sono marchi di Google LLC.',
    robot:
      'Il robot Android è riprodotto o modificato da un’opera creata e condivisa da Google e usato secondo i termini della licenza Creative Commons 3.0 Attribuzione.',
  },
  privacy: {
    title: 'Informativa sulla privacy di Flute Assistant',
    description: 'Come Flute Assistant e questo sito trattano i dati: l’app non raccoglie nulla e niente lascia il Suo dispositivo.',
    back: 'Torna a Flute Assistant',
  },
  tunes: {
    title: 'Raccolta di canzoni',
    metaTitle: 'Spartiti per flauto gratis per principianti',
    description:
      'Canzoni facili per flauto per principianti, {count} in tutto: filastrocche, l’Inno alla gioia e altri temi famosi, canti di Natale e inni, per livello e lunghezza.',
    lead: 'Spartiti per flauto gratis per principianti: filastrocche, canti popolari, temi classici famosi e canti di Natale, come file MusicXML. Ne tocchi uno e lo apra con l’app: entra nella canzone aperta.',
    how: 'Se il telefono non propone Flute Assistant per una canzone, nell’app tocchi 📂 sulla scheda della canzone, poi «Un file sul telefono», e scelga la canzone in Download. «Canzoni sul sito», nello stesso pannello, La riporta qui.',
    levelLabel: 'Livello',
    lengthLabel: 'Lunghezza',
    all: 'Tutte',
    lengths: ['Corta', 'Media', 'Lunga'],
    levelSpoken: 'Livello {n} di 3',
    lengthSpoken: ['corta', 'di media lunghezza', 'lunga'],
    noun: { one: 'canzone', other: 'canzoni' },
    nounOf: { one: 'canzone', other: 'canzoni' },
    countAll: '{total} {noun}',
    countSome: '{n} di {total} {noun}',
    jump: 'Vai a una lettera',
    empty: 'Nessuna canzone corrisponde a questa scelta. Provi «Tutte».',
    scales: {
      jump: 'Scale e arpeggi ↓',
      title: 'Scale e arpeggi',
      lead: 'Ne apra una nell’app e prema «Ascoltami». Ognuna è alla velocità che gli esami per gradi suggeriscono per il suo grado.',
      grade: 'Grado {n}',
      scale: 'Scala',
      arpeggio: 'Arpeggio',
      tongued: 'articolato',
      slurred: 'legato',
      octave: 'un’ottava',
      twelfth: 'una dodicesima',
      twoOctaves: 'due ottave',
      major: 'maggiore',
      minor: 'minore',
      natural: 'naturale',
      harmonic: 'armonica',
      melodic: 'melodica',
      chromatic: 'Scala cromatica da {note}',
      dominantSeventh: 'Settima di dominante in {Note} maggiore',
      diminishedSeventh: 'Settima diminuita da {note}',
    },
  },
  guide: guideIt,
  suggest: { text: 'Questa pagina c’è anche in italiano.', open: 'Leggila in italiano', dismiss: 'No, grazie' },
  notFound: {
    title: 'Pagina non trovata',
    text: 'Questa pagina è volata via come una nota soffiata troppo forte. Torniamo a casa.',
    home: 'Vai alla pagina iniziale',
  },
  app: {
    description:
      'Un’app gratuita per Android per bambini della scuola primaria che imparano il flauto, con flauto digitale, metronomo, accordatore per flauto, giochi di lettura delle note e tabella delle posizioni del flauto.',
    features: [
      'Flauto digitale con sette tasti delle note e quattro bottoni d’ottava, dal Do³ in su per tre ottave, con diesis, bemolle e legature, che scrive la canzone su un pentagramma e la fa sentire col suono di un vero flauto',
      'Ascoltami: ascolta a tempo una canzone suonata su un flauto vero, dà una stella per ogni nota giusta e dice cosa cambiare',
      'Metronomo con cinque velocità di animali e da due a sei movimenti per battuta',
      'Accordatore per flauto con consigli, posizioni e una guida per accordare, senza numeri',
      'Quattro giochi di note: Trova (mettere la nota nominata sul pentagramma in chiave di violino), Ascolta (scrivere a orecchio una breve canzone), Tieni (tenere una nota lunga sul flauto finché scoppia un palloncino) e Scale (suonare a memoria una scala o un arpeggio)',
      'Raccolta di canzoni: canzoni gratuite sul sito che si aprono nell’app; si aprono anche i file MusicXML sul telefono',
      'Tabella delle posizioni del flauto: ogni nota dal Do³ in su per tre ottave, con tutte le chiavi del flauto traverso',
      'Il colore non è mai l’unico indizio: ogni nota mostra il suo nome, per i bambini daltonici; in parte pronta per TalkBack (ogni pulsante ha un nome, le righe delle schermate Canzoni, Accordatore e Note sono impostate per essere lette)',
      'Lo schermo resta acceso mentre si suona',
      'Senza pubblicità, senza account, nessun dato raccolto, funziona offline',
    ],
    accessibility:
      'Ogni nota mostra il suo nome, così il colore non è mai l’unico indizio per i bambini daltonici. Con TalkBack ogni pulsante ha un nome e le righe delle schermate Canzoni, Accordatore e Note sono impostate per essere lette; per leggere il pentagramma e i disegni delle posizioni serve la vista.',
  },
};
