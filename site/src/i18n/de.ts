// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

import type { Strings } from './types';
// With its extension, so a script or a test run by node alone can import this file.
import { guideDe } from './guide/de.ts';

// German. The site speaks to the grown-ups (Sie); what the app names takes the app's own word (values-de/strings.xml:
// Lieder, Stimmgerät, Griffe, Hör mir zu, Halten), and the notes are named as the app names them (c¹, a¹, g¹; H and B).
// Where the app has no word, the Play listing's glossary gives it (docs/superpowers/specs/2026-12-17-four-more-languages-glossaries.md).
export const de: Strings = {
  meta: {
    title: 'Flute Assistant: Flöten-Stimmgerät, Metronom und Noten für Kinder',
    description:
      'Kostenlose Android-App für Kinder an der Querflöte, die beim Spielen zuhört. Ohne Werbung, offline: Stimmgerät, Tier-Metronom, Notenspiele und Griffe.',
  },
  skipLink: 'Zum Inhalt springen',
  languageMenu: 'Sprache',
  getApp: 'App laden',
  nav: { main: 'Hauptmenü', footer: 'Fußzeile' },
  hero: {
    eyebrow: 'Für Kinder, die Querflöte lernen',
    title: 'Die App, die Ihrem Kind beim Flötespielen zuhört',
    lead: 'Ihr Kind spielt ein Lied auf der eigenen Flöte. Flute Assistant hört im Takt zu, setzt einen Stern unter jede richtige Note und zeigt bei den anderen, was zu ändern ist.',
    chips: ['Kostenlos', 'Ohne Werbung', 'Funktioniert offline'],
    platform: 'Für Android-Handys und -Tablets',
  },
  badgeAlt: 'Jetzt bei Google Play',
  store: {
    alts: {
      listen:
        'Du spielst, ich höre zu! „Hör mir zu“ kurz vor dem Ende eines Liedes: Sterne unter den richtigen Noten, ein Pfeil unter einer Note, die zu spät kam, einer unter einer zu hohen Note und die Zeile „Ein bisschen tiefer“.',
      write:
        'Schreib ein Lied. Hör es dir an. Der Bildschirm Lieder beim Schreiben: ein kurzes Lied auf Notenlinien mit den Namen der Noten, die neueste Note gelb hinterlegt, die sieben bunten Buchstabentasten und ein OK-Knopf.',
      tuner:
        'Bring den Ton nach Hause. Das Stimmgerät hört ein a¹, das ein bisschen zu tief ist: der Ton unter seinem Ring, ein Pfeil nach oben und die Zeile „Dreh die Flöte ein bisschen nach außen“.',
      hold: 'Halte den Ton, bis der Ballon platzt! Das Spiel Halten: ein Ballon mit g¹, der zu seiner vollen Größe wächst, darüber der Griff für g¹.',
      metronome:
        'Von der Schnecke bis zum Gepard. Das Metronom beim Spielen: die Schläge eines Takts als Blasen und der Ring aus fünf Tieren, auf das Tempo des Hasen gestellt.',
      find: 'Finde die Note auf den Linien. Das Spiel Finden: „Genau!“ über der Note, nach der gefragt war, auf den Notenlinien gefunden, mit Flammen für Treffer in Folge und Sternen für die Runde bis hierher.',
      fingers:
        'Der Griff für jede Note. Der Bildschirm Griffe: g¹, g² und g³, jedes auf kleinen Notenlinien neben den Klappen der Flöte, die zu drückenden Klappen ausgefüllt.',
      tunes:
        'Noch mehr Lieder zum Spielen. Die Schublade, die der Ordner auf dem Bildschirm Lieder öffnet: die Zeile, die sagt, in welches Lied das neue kommt, über zwei Knöpfen, „Lieder auf der Website“ und „Eine Datei auf dem Handy“.',
    },
    graphicAlt: 'Flute Assistant: der Roboter, der Flöte spielt, die Worte „Spielst du Flöte? Ich höre zu!“ und die sieben Notentasten von C bis H.',
  },
  tabs: { flute: 'Lieder', metronome: 'Metronom', tuner: 'Stimmgerät', notes: 'Noten', fingers: 'Griffe' },
  listen: {
    title: 'So funktioniert „Hör mir zu“',
    steps: [
      { title: 'Einzählen', text: 'Das Tier hüpft über eine Reihe Trittsteine, einen für jeden Klick, dann geht das Lied los.' },
      { title: 'Im Takt spielen', text: 'Das Lied läuft im gewählten Tempo weiter und hält bei Fehlern nicht an.' },
      {
        title: 'Sehen, was zu ändern ist',
        text: 'Ein Stern heißt, die Note war richtig. Ein Pfeil sagt, ob sie zu früh oder zu spät kam oder zu hoch oder zu tief war, und eine Zeile sagt, was zu verbessern ist.',
      },
    ],
    why: 'Einen gleichmäßigen Takt halten und nach einem Patzer weiterspielen fällt Anfängern am schwersten, darum führt der Takt. Die Zeichen zeigen den Weg ohne Punkte, und nichts wird gespeichert oder aufgenommen.',
  },
  screens: {
    title: 'Jeder Bildschirm ein Flötenfreund',
    lead: 'Jeder Bildschirm übt etwas, das junge Flötenspieler brauchen. Die Einzelheiten stehen im Übungsleitfaden.',
    more: 'Wie es hilft',
    library: 'Zur Liedersammlung',
    cards: {
      write: {
        title: 'Ein Lied schreiben und anhören',
        text: 'Lange auf eine Buchstabentaste drücken gibt eine lange Note, kurz tippen eine kurze. Das Lied steht auf echten Notenlinien, und „Spielen“ spielt es mit Flötenklang vor.',
      },
      tuner: {
        title: 'Den Ton nach Hause bringen',
        text: 'Es benennt jeden Ton, der gespielt wird. Einen Ton wählen und die Blase in seinen Ring lenken: Eine Zeile sagt, was zu ändern ist, ohne Zahlen.',
      },
      hold: {
        title: 'Den Ton halten, bis der Ballon platzt',
        text: 'Einen Ton spielen und halten. Der Ballon wächst, solange der Ton klingt, und platzt nach einem ganzen Takt.',
      },
      metronome: {
        title: 'Von der Schnecke bis zum Gepard',
        text: 'Fünf Tiere, von der Schnecke bis zum Gepard, geben das Tempo vor. Der Klick läuft weiter, während Noten in einer anderen App offen sind.',
      },
      find: {
        title: 'Die Note finden',
        text: 'Die Note auf ihre Linie oder in ihren Zwischenraum schieben. In Hören wird ein kurzes Lied nach Gehör aufgeschrieben.',
      },
      tunes: {
        title: 'Noch mehr Lieder zum Spielen',
        text: 'Unsere Liedersammlung hat {count}, kostenlos, von Kinderliedern bis zu Weihnachtsliedern, nach Schwierigkeit und Länge. Sie öffnen sich in der App, und die MusicXML-Datei einer Lehrkraft auch.',
      },
      fingers: {
        title: 'Der Griff für jede Note',
        text: 'Jeder Ton vom c¹ an drei Oktaven hinauf, auf einer Tabelle mit den Klappen der Querflöte, die zu drückenden ausgefüllt.',
      },
    },
  },
  who: {
    title: 'Für Eltern und Flötenlehrkräfte',
    parents: {
      title: 'Eltern',
      points: [
        'Große Knöpfe und fast nichts zu lesen: Ihr Kind findet sich allein zurecht.',
        'Eine Runde eines Spiels oder ein Durchgang eines Liedes dauert ein paar Minuten.',
        'Nach einem Durchgang zeigen die Zeichen, wie es lief. Punkte werden keine gezählt.',
        'Der Übungsleitfaden auf dieser Website zeigt, was jeder Bildschirm übt, und einen kurzen Ablauf für zu Hause.',
      ],
      guide: 'Zum Übungsleitfaden',
    },
    teachers: {
      title: 'Flötenlehrkräfte',
      points: [
        'Wählen Sie das Stück der Woche nach Schwierigkeit und Länge aus der kostenlosen Liedersammlung, oder schicken Sie Ihr eigenes als MusicXML-Datei.',
        'Das Metronom klickt weiter, während die Flötenschule in einer anderen App offen ist.',
        'Die Grifftabelle ist so gezeichnet, wie eine Lehrkraft Griffe von Hand zeichnet.',
      ],
      guide: 'So hilft jeder Bildschirm beim Üben',
      share: 'Diese Seite teilen',
      shareText: 'Flute Assistant: eine kostenlose Flöten-App für Kinder, die gerade anfangen',
      copied: 'Link kopiert',
    },
  },
  access: {
    title: 'Barrierefreiheit',
    items: [
      {
        icon: '🎨',
        title: 'Gut für farbenblinde Kinder',
        text: 'Jede Note zeigt ihren Namen: auf den Tasten, unter den Notenlinien, auf den Ballons und im Stimmgerät. Die Farbe ist nie der einzige Hinweis.',
      },
      {
        icon: '🔊',
        title: 'Zum Teil bereit für TalkBack',
        text: 'Jeder Knopf hat einen Namen, und die Zeilen auf den Bildschirmen Lieder, Stimmgerät und Noten sind zum Vorlesen eingerichtet, wenn sie sich ändern. Die Notenlinien und die Griffbilder zu lesen braucht weiterhin die Augen.',
      },
      {
        icon: '🌙',
        title: 'Tag, Nacht und quer',
        text: 'Ein Nachtbild für das Üben am Abend, eine Queransicht für das Handy auf dem Notenständer, und der Bildschirm bleibt an, solange Ihr Kind spielt.',
      },
    ],
  },
  promises: {
    title: 'Das Wichtige für Erwachsene',
    items: [
      { icon: '🎁', text: 'Kostenlos' },
      { icon: '🚫', text: 'Ohne Werbung' },
      { icon: '🙂', text: 'Kein Konto' },
      { icon: '🔒', text: 'Nichts wird aufgenommen oder gesendet' },
      { icon: '📴', text: 'Funktioniert offline' },
      { icon: '🧒', text: 'PEGI 3' },
    ],
    privacyLink: 'Zur Datenschutzerklärung',
  },
  faq: {
    title: 'Was Eltern fragen',
    items: [
      {
        q: 'Ist Flute Assistant kostenlos?',
        a: 'Ja. Herunterladen und Benutzen kosten nichts, ohne Werbung, ohne In-App-Käufe und ohne Abo.',
      },
      {
        q: 'Für welches Alter ist die App?',
        a: 'Für Kinder im Grundschulalter, etwa 6 bis 12 Jahre, die mit der Querflöte anfangen. Auch ältere Anfänger nutzen sie.',
      },
      {
        q: 'Wie kann ich meinem Kind beim Üben helfen?',
        a: 'Eine kurze Übungszeit kann einer Reihenfolge folgen: auf a¹ stimmen, ein paar lange Töne mit Halten, das Stück mit „Spielen“ anhören, es mit „Hör mir zu“ spielen, dann eine Runde Finden. Der [[Übungsleitfaden|guide]] geht jeden Schritt durch und sagt, was er übt.',
      },
      {
        q: 'Braucht man eine echte Flöte?',
        a: 'Für manche Bildschirme. Ein Lied schreiben und anhören, die Spiele Finden und Hören, das Metronom und die Grifftabelle funktionieren ohne. Das Stimmgerät, „Hör mir zu“ und die Spiele Halten und Tonleitern hören einer echten Flöte zu.',
      },
      {
        q: 'Mit welcher Flöte funktioniert die App?',
        a: 'Mit der Querflöte, vom c¹ an drei Oktaven hinauf: Die digitale Flöte, das Stimmgerät und die Grifftabelle decken diesen Umfang ab. Das Metronom funktioniert für jedes Instrument.',
      },
      {
        q: 'Zeigt die App Flötengriffe?',
        a: 'Ja. Der Bildschirm Griffe zeigt jeden Ton vom c¹ an drei Oktaven hinauf auf einer Tabelle mit den Klappen der Querflöte, die zu drückenden ausgefüllt. Das Stimmgerät zeigt den Griff des Tons, der gerade gestimmt wird.',
      },
      {
        q: 'Ist die App gut für farbenblinde Kinder?',
        a: 'Ja. Jede Note zeigt ihren Namen, auf den Tasten, unter den Notenlinien der Flöte, im Stimmgerät, in Finden und auf den Ballons von Halten, sodass ein Kind, das Farben anders sieht, Noten nie an der Farbe unterscheiden muss.',
      },
      {
        q: 'Kann ein blindes Kind die App benutzen?',
        a: 'Zum Teil. Mit TalkBack, dem Screenreader von Android, hat jeder Knopf einen Namen, das Metronom funktioniert nach Gehör, und die Zeilen auf den Bildschirmen Lieder, Stimmgerät und Noten sind zum Vorlesen eingerichtet, wenn sie sich ändern. Die Notenlinien und die Griffbilder zu lesen braucht die Augen, darum sind die Notenspiele und die Grifftabelle ohne sie schwer zu benutzen.',
      },
      {
        q: 'Wie stimme ich damit eine Flöte?',
        a: 'Öffnen Sie das Stimmgerät, wählen Sie in „Stimmen“ das a¹ und spielen Sie ein langes, ruhiges a¹. Schwebt es über seinem Ring, sagt das Stimmgerät, das Kopfstück ein bisschen herauszuziehen; ein Tipp auf diesen Hinweis zeigt vier Bilder zum Stimmen der Flöte. Bei anderen Tönen sagt es, was zu ändern ist, etwa die Flöte ein bisschen nach innen zu drehen. Kommt der Ton nach Hause, sagt es „Perfekt!“.',
      },
      {
        q: 'Kann ich eigene Lieder hinzufügen?',
        a: 'Ja, als MusicXML-Dateien (.musicxml oder .mxl). Am einfachsten geht es über die [[Liedersammlung]] auf dieser Website: Tippen Sie in der App auf 📂 auf dem Reiter des Liedes, dann auf „Lieder auf der Website“, tippen Sie ein Lied an und öffnen Sie den Download mit Flute Assistant. Für die Datei einer Lehrkraft tippen Sie stattdessen auf „Eine Datei auf dem Handy“. Die App übernimmt einstimmige Lieder mit Vorzeichen, Auftakt und Wiederholungen und sagt Bescheid, wenn eine Datei etwas enthält, das sie noch nicht schreiben kann. Das neue Lied ersetzt das Lied, das offen ist; öffnen Sie also zuerst ein leeres.',
      },
      {
        q: 'Braucht die App Internet?',
        a: 'Nein. Die App funktioniert offline und verbindet sich selbst nie mit dem Internet. Nur die Liedersammlung, eine Seite dieser Website, braucht eine Verbindung.',
      },
      {
        q: 'Warum fragt die App nach dem Mikrofon?',
        a: 'Das Stimmgerät, „Hör mir zu“ und die Spiele Halten und Tonleitern müssen die Flöte hören. Der Klang wird beim Spielen im Speicher des Handys ausgewertet und nie aufgenommen, gespeichert oder irgendwohin gesendet.',
      },
      {
        q: 'Gibt es eine Ecke für Erwachsene?',
        a: 'Ja: Halten Sie den Roboter oben in der App gedrückt. Die Mitwirkenden öffnen sich, mit der Version der App und einem Link zu dieser Website. Neue Lieder kommen auf dem Bildschirm Lieder herein, über 📂 auf dem Reiter des Liedes.',
      },
      {
        q: 'Gibt es eine Version für iPhone oder iPad?',
        a: 'Noch nicht. Flute Assistant ist für Android-Handys und -Tablets (Android 7.0 oder neuer), bei Google Play.',
      },
      {
        q: 'Welche Sprachen spricht die App?',
        a: 'Englisch, Kroatisch, Spanisch, Italienisch, Deutsch und Französisch. Sie folgt der Sprache des Handys, und die Flagge oben auf dem Bildschirm wechselt sie.',
      },
    ],
  },
  cta: {
    title: 'Bereit zum Spielen?',
    text: 'Laden Sie Flute Assistant kostenlos, und Ihr Kind spielt noch heute sein erstes Lied, gern im Schneckentempo.',
    qr: 'Am Computer? Scannen Sie diesen Code mit Ihrem Android-Handy, um Google Play zu öffnen.',
    qrAlt: 'QR-Code, der Flute Assistant bei Google Play öffnet',
  },
  footer: {
    madeBy: 'Entwickelt in Kroatien von Bertlab d.o.o.',
    contact: 'Kontakt',
    privacy: 'Datenschutz',
    home: 'Startseite',
    playTrademark: 'Google Play und das Google Play-Logo sind Marken von Google LLC.',
    robot:
      'Der Android-Roboter wurde aus einem von Google erstellten und geteilten Werk reproduziert oder verändert und wird gemäß den Bedingungen der Lizenz Creative Commons 3.0 Namensnennung verwendet.',
  },
  privacy: {
    title: 'Datenschutzerklärung von Flute Assistant',
    description: 'Wie Flute Assistant und diese Website mit Daten umgehen: Die App sammelt nichts, und nichts verlässt Ihr Gerät.',
    back: 'Zurück zu Flute Assistant',
  },
  tunes: {
    title: 'Liedersammlung',
    metaTitle: 'Kostenlose Flötennoten für Anfänger',
    description:
      'Leichte Flötenlieder für Anfänger, insgesamt {count}: Kinderlieder, die Ode an die Freude und andere bekannte Themen, Weihnachts- und Kirchenlieder, nach Schwierigkeit und Länge.',
    lead: 'Kostenlose Flötennoten für Anfänger: Kinderlieder, Volkslieder, bekannte klassische Themen und Weihnachtslieder als MusicXML-Dateien. Tippen Sie ein Lied an und öffnen Sie es mit der App: Es kommt in das Lied, das offen ist.',
    how: 'Bietet das Handy für ein Lied Flute Assistant nicht an, tippen Sie in der App auf 📂 auf dem Reiter des Liedes, dann auf „Eine Datei auf dem Handy“, und wählen Sie das Lied unter Downloads. „Lieder auf der Website“ in derselben Schublade bringt Sie hierher zurück.',
    levelLabel: 'Schwierigkeit',
    lengthLabel: 'Länge',
    all: 'Alle',
    lengths: ['Kurz', 'Mittel', 'Lang'],
    levelSpoken: 'Schwierigkeit {n} von 3',
    lengthSpoken: ['kurz', 'mittellang', 'lang'],
    noun: { one: 'Lied', other: 'Lieder' },
    nounOf: { one: 'Lied', other: 'Liedern' },
    countAll: '{total} {noun}',
    countSome: '{n} von {total} {noun}',
    jump: 'Zu einem Buchstaben springen',
    empty: 'Kein Lied passt zu dieser Auswahl. Versuchen Sie „Alle“.',
    scales: {
      jump: 'Tonleitern und Dreiklänge ↓',
      title: 'Tonleitern und Dreiklänge',
      lead: 'Öffnen Sie eine in der App und drücken Sie „Hör mir zu“. Jede steht in dem Tempo, das Stufenprüfungen für ihre Stufe vorschlagen.',
      grade: 'Stufe {n}',
      scale: 'Tonleiter',
      arpeggio: 'Dreiklang',
      tongued: 'gestoßen',
      slurred: 'gebunden',
      octave: 'eine Oktave',
      twelfth: 'eine Duodezime',
      twoOctaves: 'zwei Oktaven',
      major: 'Dur',
      minor: 'Moll',
      natural: 'natürlich',
      harmonic: 'harmonisch',
      melodic: 'melodisch',
      chromatic: 'Chromatische Tonleiter ab {note}',
      dominantSeventh: 'Dominantseptakkord in {Note}-Dur',
      diminishedSeventh: 'Verminderter Septakkord ab {note}',
    },
  },
  guide: guideDe,
  suggest: { text: 'Diese Seite gibt es auch auf Deutsch.', open: 'Auf Deutsch lesen', dismiss: 'Nein, danke' },
  notFound: {
    title: 'Seite nicht gefunden',
    text: 'Diese Seite ist davongeflogen wie eine zu kräftig geblasene Note. Hier geht es nach Hause.',
    home: 'Zur Startseite',
  },
  app: {
    description:
      'Eine kostenlose Android-App für Grundschulkinder, die Querflöte lernen, mit digitaler Flöte, Metronom, Flöten-Stimmgerät, Spielen zum Notenlesen und einer Flöten-Grifftabelle.',
    features: [
      'Digitale Flöte mit sieben Buchstabentasten und vier Oktavknöpfen, vom c¹ an drei Oktaven hinauf, mit Kreuz- und b-Vorzeichen und Bindebögen, die das Lied auf Notenlinien schreibt und es mit dem Klang einer echten Flöte vorspielt',
      'Hör mir zu: hört im Takt einem Lied zu, das auf einer echten Flöte gespielt wird, gibt einen Stern für jede richtige Note und sagt, was zu ändern ist',
      'Metronom mit fünf Tiertempos und zwei bis sechs Schlägen im Takt',
      'Flöten-Stimmgerät mit Tipps, Griffen und einer Anleitung zum Stimmen, ohne Zahlen',
      'Vier Notenspiele: Finden (die genannte Note auf die Notenlinien mit Violinschlüssel setzen), Hören (ein kurzes Lied nach Gehör aufschreiben), Halten (einen langen Ton auf der Flöte halten, bis ein Ballon platzt) und Tonleitern (eine Tonleiter oder einen Dreiklang auswendig spielen)',
      'Liedersammlung: kostenlose Lieder auf der Website, die sich in der App öffnen; MusicXML-Dateien auf dem Handy öffnen sich auch',
      'Flöten-Grifftabelle: jeder Ton vom c¹ an drei Oktaven hinauf, mit jeder Klappe der Querflöte',
      'Die Farbe ist nie der einzige Hinweis: Jede Note zeigt ihren Namen, für farbenblinde Kinder; zum Teil bereit für TalkBack (jeder Knopf hat einen Namen, die Zeilen auf den Bildschirmen Lieder, Stimmgerät und Noten sind zum Vorlesen eingerichtet)',
      'Der Bildschirm bleibt an, solange das Kind spielt',
      'Ohne Werbung, ohne Konto, ohne Datensammlung, funktioniert offline',
    ],
    accessibility:
      'Jede Note zeigt ihren Namen, sodass die Farbe für farbenblinde Kinder nie der einzige Hinweis ist. Mit TalkBack hat jeder Knopf einen Namen, und die Zeilen auf den Bildschirmen Lieder, Stimmgerät und Noten sind zum Vorlesen eingerichtet; die Notenlinien und die Griffbilder zu lesen braucht die Augen.',
  },
};
