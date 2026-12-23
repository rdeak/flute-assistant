// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

import type { Guide } from '../types';

// The practice guide in Italian, written to a parent or a flute teacher (Lei), from the English one: each card tells
// one view of the app as its picture shows it, every reason comes from the app's own design record, nobody is named and
// nothing is promised. No child is gendered: what the child does is said with "si" ("si suona"), the child is "chi
// scrive", "chi impara" or "chi comincia"; a teacher is "insegnante", whose article is masculine. What the app names,
// and what a line in it says, is the app's own Italian (values-it/strings.xml).
export const guideIt: Guide = {
  meta: {
    title: 'Come Flute Assistant aiuta a studiare il flauto',
    description:
      'Per genitori e insegnanti di flauto: cosa fa ogni schermata di Flute Assistant, perché funziona così, come usarla a casa e cosa esercita.',
  },
  nav: 'Guida allo studio',
  title: 'Come Flute Assistant aiuta a studiare',
  lead: 'Un giro di tutte le schermate: a cosa servono, perché funzionano così e come sfruttarle al meglio a casa. Scritto per genitori e insegnanti di flauto. Non sa cosa fare nell’app? Tocchi il robot in alto, e mostrerà la schermata aperta passo per passo.',
  routine: {
    title: 'Uno studio breve, dall’inizio alla fine',
    lead: 'Ecco un modo di usarla, dal riscaldamento all’ultimo gioco. Lo schermo resta acceso mentre si suona. Tocchi un passo per saperne di più.',
    steps: {
      tune: 'Scaldare il flauto e accordarlo sul La³.',
      hold: 'Qualche nota lunga, un palloncino per ciascuna.',
      play: 'Ascoltare il brano di oggi seguendo le note.',
      listen: 'Suonare il brano col tempo e correggere ciò che dicono i segni.',
      find: 'Finire con un giro di lettura delle note.',
      chart: 'Controllare la posizione ogni volta che una nota è incerta.',
    },
  },
  parts: {
    does: 'Cosa si fa',
    why: 'Perché funziona così',
    how: 'Come usarlo',
    practises: 'Cosa esercita',
  },
  skills: {
    beat: 'Un tempo regolare',
    lengths: 'La durata delle note',
    reading: 'La lettura delle note',
    ear: 'L’orecchio',
    intune: 'Suonare intonati',
    tone: 'Suono e respiro',
    fingerings: 'Le posizioni',
    slurs: 'Legato e articolazione',
    piece: 'Suonare un brano fino in fondo',
    memory: 'Suonare a memoria',
  },
  chapters: {
    flute: {
      title: 'Il brano: sulla carta, nell’orecchio, sul flauto',
      lead: 'La schermata Canzoni è la casa di un brano. Si scrive, si ascolta e poi si suona sul flauto vero mentre il telefono ascolta. Appena installata l’app c’è già Twinkle, Twinkle con un pianoforte che accompagna, e un tocco sul robot dà aiuto sulla vista aperta in quel momento.',
    },
    metronome: {
      title: 'Un tempo con il nome di un animale',
      lead: 'La schermata Metronomo tiene il tempo per tutto ciò che si suona fuori dall’app: le scale, il metodo, un brano su carta.',
    },
    tuner: {
      title: 'Da che parte, e cosa fare',
      lead: 'La schermata Accordatore risponde a due domande a cui chi comincia non sa rispondere senza aiuto: che nota sto suonando, ed è intonata?',
    },
    notes: {
      title: 'Lettura, ascolto, note lunghe e scale, come giochi',
      lead: 'La schermata Note ha quattro brevi giochi. Due si giocano con un dito sul pentagramma e due col flauto.',
    },
    fingers: {
      title: 'Ogni posizione, disegnata come la disegna un insegnante',
      lead: 'La schermata Posizioni è la tabella delle posizioni che un insegnante scrive a mano, per ogni nota che suona il flauto.',
    },
  },
  cards: {
    write: {
      title: 'Scrivere una canzone',
      does: 'Premendo i tasti delle note, la canzone appare su un vero pentagramma, con i nomi delle note. Più a lungo si tiene un tasto, più lunga è la nota, da una semicroma a una battuta intera, poi ricomincia. Una linea blu indica dove va la nota successiva: un tocco su una nota scrive dopo, un secondo tocco la cambia.',
      why: 'Il pentagramma è scritto come in un libro stampato, così corrisponde al metodo. La durata viene solo da quanto si tiene il tasto, senza pulsanti per le figure. Ogni tasto mostra esattamente la nota che scrive, ottava compresa: l’app non decide mai l’ottava al posto di chi scrive.',
      how: 'Si possono copiare alcune battute del brano della settimana in una canzone salvata, dicendo il nome di ogni nota, poi scriverne una propria. Inventarne una è un modo veloce per sentire cosa fa una nota lunga, una pausa o una legatura.',
      shotAlt:
        'La schermata Canzoni: una canzone di sette note su un pentagramma con i nomi sotto, l’ultima che cresce mentre il suo tasto è tenuto premuto, quattro bottoni d’ottava, sette tasti delle note e i tasti per alterazioni, legature, pause e respiri.',
    },
    play: {
      title: 'Suona: sentire come va',
      does: '«Suona» conta una battuta e poi suona la canzone col suono di un vero flauto registrato. Un animale salta di nota in nota e il pentagramma scorre sotto di lui, così la nota che suona resta quasi sempre nello stesso punto dello schermo.',
      why: 'Il conto è lo stesso di «Ascoltami». La musica scorre mentre l’animale resta fermo, così è facile seguire la nota che suona.',
      how: 'Ascoltare una volta indicando ogni nota mentre suona. Ascoltare di nuovo col flauto in mano, mettendo le posizioni senza soffiare. Se la canzone corre troppo per seguirla, abbassare prima la velocità.',
      shotAlt:
        '«Suona» a metà di una canzone: un coniglio sopra la nota che suona, un rettangolo giallo dietro quella nota e il suo nome nella fila dei nomi, e un pulsante Ferma.',
    },
    listen: {
      title: 'Ascoltami: suonarla sul flauto vero',
      does: 'Si suona la canzone sul proprio flauto mentre il telefono ascolta. Dei sassi contano una battuta, poi la canzone parte e non aspetta. Ogni nota riceve un segno: una stella se è giusta, una freccia se arriva presto o tardi, troppo acuta o troppo grave, una clessidra o una mano se è lasciata troppo presto o tenuta troppo.',
      why: 'Un tempo regolare, e andare avanti dopo un errore, sono ciò che più manca a chi comincia: per questo è il tempo a guidare. I segni non danno punti e non si salvano. Se l’app non sa quando è stato sentito il clic, non dice presto né tardi. Le pause non si giudicano mai e niente viene registrato.',
      how: 'Partire più lenti del necessario, con la lumaca o la tartaruga, e fare ciò che dicono le parole sopra la musica. Se escono quasi solo stelle, alzare un po’ la velocità; dopo «Prova più lento», rallentare. Mettere il telefono vicino al flauto. Con un tempo saldo, provare la campanella che spegne il clic.',
      shotAlt:
        '«Ascoltami» verso la fine di una canzone: due stelle, una freccia a destra sotto una nota arrivata tardi, una freccia in giù sotto una troppo acuta e la riga «Un po’ più grave».',
    },
    speed: {
      title: 'La velocità e il tempo',
      does: 'Un tocco sul tamburo sopra il pentagramma apre lì stesso l’anello del metronomo: cinque animali dalla lumaca al ghepardo per la velocità, − e + per due fino a sei movimenti per battuta e una campanella che accende o spegne il clic in «Ascoltami» e nel conto di «Suona».',
      why: 'L’app ha una sola velocità: cambiata qui o nella schermata Metronomo, cambia in entrambe, e ogni canzone salvata ricorda la propria. La campanella c’è perché abbassare il volume del telefono zittirebbe anche «Suona».',
      how: 'Scegliere l’animale più lento con cui si suona tutta la canzone senza fermarsi. Il ghepardo può aspettare. Impostare i movimenti come nel brano e guardare le stanghette del pentagramma che si spostano con loro.',
      shotAlt:
        'Il pannello della velocità del flauto: quattro bolle dei movimenti tra − e +, l’anello del tempo con i suoi cinque animali e il coniglio sulla rotella, una campanella e un pulsante OK.',
    },
    books: {
      title: 'Canzoni salvate e la raccolta di canzoni',
      does: 'Sei canzoni salvate, ognuna col suo numero da 1 a 6 e le sue prime note sotto. 📂 sulla scheda della canzone ne carica una nuova, dalla raccolta di canzoni di questo sito o da un file del telefono, al posto di quella aperta.',
      why: 'Una canzone si trova dal suo numero, mai dal nome di un file, e il pannello mostra in quale canzone entrerà la nuova prima che si scelga qualcosa.',
      how: 'Tenere lì i brani della lezione. Un insegnante può salvare un brano come MusicXML da un programma di notazione e mandarlo a casa. L’app accetta canzoni su una sola riga e lo dice quando un file contiene qualcosa che non sa ancora scrivere. Una canzone nuova sostituisce quella aperta; 🗑️ sotto la chiave la svuota prima.',
      shotAlt:
        'Il pannello «Canzoni salvate» sotto la scheda della canzone: sei canzoni, ognuna col suo numero; la prima, aperta e blu, mostra le sue prime note, le altre sono vuote.',
    },
    ring: {
      title: 'L’anello degli animali',
      does: 'Si trascina la rotella gialla lungo l’anello o si tocca un animale: lumaca, tartaruga, papera, coniglio o ghepardo. − e + impostano da due a sei movimenti per battuta, e il primo suona più acuto. L’animale salta su ogni movimento che si sente. Il metronomo continua mentre un’altra app è aperta e si ferma dalla sua notifica.',
      why: 'Indicazioni come Allegro o Andante e i battiti al minuto sono gergo che alla primaria non si conosce, quindi le velocità sono cinque animali, col numero della velocità al centro dell’anello. Non ci sono suddivisioni né altro da regolare oltre alla velocità e ai movimenti.',
      how: 'Usarlo per tutto ciò che non è nell’app: scale, note lunghe, il metodo. Battere le mani o dire il ritmo col clic prima di suonarlo, e restare su un animale lento finché il brano suona regolare.',
      shotAlt:
        'La schermata Metronomo mentre suona: i movimenti di una battuta come bolle, con l’animale su quella che suona, e l’anello del tempo con una lumaca, una tartaruga, una papera, un coniglio e un ghepardo.',
    },
    which: {
      title: 'Quale? Dare il nome alla nota suonata',
      does: 'Si suona una nota qualsiasi. L’accordatore le dà il nome e fa galleggiare una bolla sopra o sotto l’anello della nota, con la sua posizione sotto. Se la nota non è intonata, una riga dice da che parte ruotare un po’ il flauto, in dentro o in fuori. Quando la bolla si posa nel suo anello, la riga dice «Perfetto!».',
      why: 'Un ago e un numero dicono che qualcosa non va, ma non cosa fare. Per questo l’accordatore non mostra numeri: dice da che parte la nota è spostata e cosa cambiare. È anche un po’ più generoso di un accordatore professionale su cosa conta come intonato, perché il suono di chi comincia trema.',
      how: 'Lo usi quando una nota suona strana: è proprio la nota che si voleva suonare? Se l’accordatore ne nomina un’altra, cerchi la posizione nella schermata Posizioni. Chieda una nota lunga e ferma, vicino al telefono.',
      shotAlt:
        'La vista «Quale?» dell’accordatore che sente un La³ un po’ calante: la bolla sotto il suo anello, una freccia verso l’alto, la riga «Ruota il flauto un po’ in fuori» e la posizione del La³.',
    },
    tune: {
      title: 'Accorda: una nota, tenuta finché arriva a casa',
      does: 'Si sceglie una nota con le frecce, si tocca l’anello per sentirla, poi la si suona e si porta la bolla a casa. Ci sono tutte le note dal Do³ grave in su per tre ottave, con la loro posizione. Sul La³ la riga parla della testata, sulle altre note di ruotare il flauto; una nota sbagliata riceve «Controlla le dita».',
      why: 'Una nota scelta tiene fermo il bersaglio. Una nota sbagliata non lo sposta: compare nel suo colore in cima o in fondo alla finestra, così si distingue da una stonata. L’ottava sopra o sotto chiede un’aria più dolce o più veloce, perché il soffio eccessivo si corregge con l’aria.',
      how: 'Cominciare qui ogni studio, con un La³ lungo. Poi scegliere le due o tre note del brano che suonano stonate e tenerle una per una finché arrivano a casa: note lunghe con un bersaglio davanti.',
      shotAlt:
        'La vista «Accorda» dell’accordatore: La³ nel suo anello tra le due frecce che scelgono la nota, la riga «Suona La3» e sotto la posizione del La³.',
    },
    howtotune: {
      title: 'Come accordare il flauto',
      does: 'Quattro schede illustrate: prima scaldare il flauto; accordare sul La³ spingendo o tirando la testata dello spessore di una moneta; controllare ogni nota; e cosa fare se una nota resta stonata. Un tocco sulla riga dell’accordatore le apre ogni volta che parla della testata o di ruotare il flauto.',
      why: 'Sapere che una nota è calante non dice cosa cambiare sul flauto, quindi le schede lo mostrano. Ognuna è un disegno con una o due frasi, perché chi tiene il flauto è chi deve leggerla.',
      how: 'Sfogliare una volta tutte e quattro le schede, col flauto in mano. Dopo, le prime due sono la routine prima di ogni studio: qualche nota lunga per scaldare il flauto, poi il La³.',
      shotAlt:
        'La seconda scheda di «Come accordare il flauto»: due disegni di un flauto, uno con la testata spinta dentro e uno con la testata tirata fuori, sopra le parole «Accorda sul La3».',
    },
    find: {
      title: 'Trova: dal nome al posto',
      does: 'Appare il nome di una nota, si fa scorrere un dito su e giù per il pentagramma fino alla sua linea o al suo spazio, poi si lascia. Dieci note fanno un giro. I colpi di fila accendono le fiammelle, e il giro finisce con una coppa.',
      why: 'Sullo schermo non ci sono numeri: un giro finisce con una coppa e i tasti delle note chieste, senza punteggio. Un tocco annullato non conta come risposta, e una nota trovata al primo colpo abbastanza volte guadagna una stella sul suo tasto.',
      how: 'Un giro al giorno basta. Con «Scegli» il giro si limita alle note del brano del momento; aggiunga una nota nuova quando lo fa l’insegnante.',
      shotAlt:
        'Il gioco Trova: la nota richiesta, trovata sul pentagramma, con «Proprio così!», quattro fiammelle per quattro colpi di fila e quattro stelle per il giro fin qui.',
    },
    hear: {
      title: 'Ascolta: dal suono alla carta',
      does: 'Il telefono suona una breve frase e mostra la sua prima nota sul pentagramma. Il resto si scrive a orecchio, una nota alla volta, facendo scorrere e lasciando come in Trova. Il pulsante dell’altoparlante risuona la frase tutte le volte che serve.',
      why: 'Il pentagramma e il gesto sono quelli di Trova; le note arrivano dall’orecchio. Le frasi partono da due note, crescono fino a quattro quando riescono e si accorciano dopo un errore. Si muovono per gradi e terze, perché chi comincia sente i gradi molto prima dei salti.',
      how: 'Chiedere di cantare la frase prima di scriverla. Riascoltarla è sempre permesso. All’inizio, poche note in «Scegli».',
      shotAlt:
        'Il gioco Ascolta: la prima nota di una frase sul pentagramma, uno spazio con un punto interrogativo per la successiva e il pulsante dell’altoparlante che risuona la frase.',
    },
    hold: {
      title: 'Tieni: note lunghe con un palloncino',
      does: 'Si suona la nota del palloncino e la si tiene. Il palloncino cresce finché suona quella nota e scoppia quando è pieno, dopo una battuta di quattro movimenti lenti. Se la nota si interrompe, si sgonfia per un altro tentativo. Un’altra nota non fa crescere nulla, e la riga dice cosa cambiare. La posizione sta sopra.',
      why: 'Volume, intonazione e tenere oltre il pieno non si giudicano mai, e ogni palloncino chiede la stessa battuta intera. Quando il suono è forzato, il palloncino trema e la riga dice «Aria più dolce».',
      how: 'Fare un giro all’inizio dello studio, subito dopo aver accordato. Respirare quando la riga dice «Respira», poi suonare piano e in modo uniforme. Con «Scegli» si scelgono le note; aggiunga quelle nuove.',
      shotAlt: 'Il gioco Tieni: un palloncino con Sol³ quasi alla sua grandezza piena, la riga «Dolce e fermo» e la posizione del Sol³ sopra.',
    },
    scales: {
      title: 'Scale: a memoria, nota per nota',
      does: 'Si suona sul flauto una scala o un arpeggio, e solo la prima nota è data. Ogni nota giusta appare sul pentagramma, e il gioco aspetta la successiva. Se la nota non è quella, la riga dice «Riprova». Dopo il secondo errore il gioco mostra la nota e la sua posizione, e la scala riprende da lì.',
      why: 'Si allena una cosa sola, la memoria: quali note vengono e in che ordine, salendo e scendendo. Per questo non c’è nessun clic, e il ritmo, il volume e il suono non si giudicano. Per una scala a tempo, con tutte le note davanti, ne apra una dalla raccolta di canzoni e tocchi «Ascoltami».',
      how: 'Cominciare dalla scala data dall’insegnante, su un’ottava. Il gioco si apre con quattro figure: scale, arpeggi, cromatiche e settime. Se ne tocca una, poi l’adesivo da suonare. Un tocco sul nome della scala la allunga. Un giro senza nessuna nota mostrata riempie una parte dell’adesivo di quella scala.',
      shotAlt:
        'Il gioco Scale: Sol maggiore su un’ottava, le prime note sul pentagramma, un posto con un punto interrogativo per la successiva e la riga «Suona la nota dopo».',
    },
    pick: {
      title: 'Scegli: scegliere le note',
      does: '«Scegli» apre tutte le quindici note che i giochi possono chiedere, dal Do³ in su per due ottave. Un tocco accende o spegne una nota, e un interruttore decide se una nota suona quando viene trovata.',
      why: 'Quali note si studiano si decide a casa e con l’insegnante, quindi l’app non aggiunge mai una nota da sola.',
      how: 'Accendere solo le note incontrate a lezione. La stessa scelta vale per i tre giochi Trova, Ascolta e Tieni, quindi anche Ascolta e Tieni esercitano quelle note.',
      shotAlt: 'Il selettore delle note: quindici tasti delle note con quelli da Do³ a Sol³ accesi, un interruttore per il suono e un pulsante OK.',
    },
    chart: {
      title: 'La tabella delle posizioni',
      does: 'Si tocca una nota, con ♯♭ per un diesis o un bemolle, e la si vede in ogni ottava che suona il flauto: su un pentagramma, per nome e come chiavi del flauto, con quelle da premere annerite. Mano sinistra e mano destra sono indicate. Un tocco su una tabella apre quella nota nell’accordatore.',
      why: 'È disegnata come gli insegnanti di flauto scrivono a mano le posizioni per chi studia con loro: ogni chiave di un flauto traverso dove la mette il foglio scritto a mano, chiavi dei trilli comprese.',
      how: 'La apra ogni volta che una nota del brano è incerta, poi tocchi la tabella e controlli la nota nell’accordatore.',
      shotAlt:
        'La schermata Posizioni: Sol in tre ottave, ognuno su un piccolo pentagramma accanto alle chiavi del flauto, con quelle da premere annerite, e sotto i tasti delle note.',
    },
  },
  corner: {
    nav: 'Per i grandi',
    title: 'Un angolo per i grandi',
    lead: 'Un posto nell’app è pensato per Lei e non per chi impara. Si nasconde dietro il robot in cima allo schermo.',
    card: 'I crediti: tenere premuto il robot',
    parts: {
      has: 'Cosa c’è',
      why: 'Perché è nascosto',
      how: 'Come usarlo',
    },
    has: 'Tenga premuto il robot in cima all’app e si aprono i crediti, con la versione dell’app, l’indirizzo di questo sito come link e i nomi dietro l’app e i suoi suoni.',
    why: 'Una pressione lunga è la porta dei grandi. Un tocco breve sul robot è per chi impara: fa partire il giro della schermata aperta. I crediti sono per Lei, e niente lì dentro è un comando per chi impara.',
    how: 'Controlli qui la versione quando segnala un problema, e tocchi l’indirizzo per aprire questo sito. I brani nuovi entrano con 📂 nella schermata Canzoni.',
    shotAlt:
      'I crediti sopra la schermata Canzoni: il nome e la versione dell’app, l’indirizzo del sito, il copyright, le righe sul robot e sui suoni del flauto e del pianoforte, e un pulsante OK.',
    feedback: {
      title: 'Ci racconti come va',
      text: 'Dove si è bloccato chi impara, e che cosa gli è piaciuto? Per genitori e insegnanti di flauto: bastano una o due frasi.',
      link: 'Ci scriva',
    },
  },
  toChapters: 'Tutti i capitoli',
  cta: {
    title: 'La provi al prossimo studio',
    text: 'Flute Assistant è gratis, senza pubblicità e senza account da creare.',
  },
};
