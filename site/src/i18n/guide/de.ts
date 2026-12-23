// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

import type { Guide } from '../types';

// The practice guide in German, written to a parent or a flute teacher (Sie), from the English one: each card tells one
// view of the app as its picture shows it, every reason comes from the app's own design record, nobody is named and
// nothing is promised. What the app names, and what a line in it says, is the app's own German (values-de/strings.xml).
export const guideDe: Guide = {
  meta: {
    title: 'Wie Flute Assistant Ihrem Kind beim Flöteüben hilft',
    description:
      'Für Eltern und Flötenlehrkräfte: was jeder Bildschirm von Flute Assistant tut, warum er so funktioniert, wie man ihn zu Hause nutzt und was er übt.',
  },
  nav: 'Übungsleitfaden',
  title: 'Wie Flute Assistant Ihrem Kind beim Üben hilft',
  lead: 'Ein Rundgang durch jeden Bildschirm: wofür er da ist, warum er so funktioniert und wie Sie zu Hause das Beste daraus machen. Für Eltern und Flötenlehrkräfte. Sie wissen in der App nicht weiter? Tippen Sie oben auf den Roboter, und er zeigt Ihrem Kind den geöffneten Bildschirm.',
  routine: {
    title: 'Eine kurze Übungszeit, von Anfang bis Ende',
    lead: 'So kann es gehen, vom Anwärmen bis zum letzten Spiel. Der Bildschirm bleibt an, solange Ihr Kind spielt. Tippen Sie auf einen Schritt, um mehr zu lesen.',
    steps: {
      tune: 'Die Flöte anwärmen und auf a¹ stimmen.',
      hold: 'Ein paar lange Töne, ein Ballon für jeden.',
      play: 'Das Stück von heute anhören und die Noten mitverfolgen.',
      listen: 'Das Stück im Takt spielen und verbessern, was die Zeichen sagen.',
      find: 'Zum Schluss eine Runde Notenlesen.',
      chart: 'Den Griff nachsehen, wann immer Ihr Kind bei einer Note unsicher ist.',
    },
  },
  parts: {
    does: 'Was Ihr Kind tut',
    why: 'Warum es so funktioniert',
    how: 'Wie Sie es nutzen',
    practises: 'Was es übt',
  },
  skills: {
    beat: 'Ein gleichmäßiger Takt',
    lengths: 'Notenlängen',
    reading: 'Noten lesen',
    ear: 'Das Gehör',
    intune: 'Sauber spielen',
    tone: 'Ton und Atem',
    fingerings: 'Griffe',
    slurs: 'Binden und Stoßen',
    piece: 'Ein Stück durchspielen',
    memory: 'Auswendig spielen',
  },
  chapters: {
    flute: {
      title: 'Das Stück: auf dem Papier, im Ohr, auf der Flöte',
      lead: 'Auf dem Bildschirm Lieder wohnt ein Stück. Ihr Kind schreibt es auf, hört es an und spielt es dann auf der echten Flöte, während das Handy zuhört. Nach einer Neuinstallation wartet dort Twinkle, Twinkle mit Klavierbegleitung, und ein Tipp auf den Roboter bringt Hilfe zur gerade geöffneten Ansicht.',
    },
    metronome: {
      title: 'Ein Takt, den ein Kind benennen kann',
      lead: 'Der Bildschirm Metronom hält den Takt für alles, was außerhalb der App gespielt wird: Tonleitern, die Flötenschule, ein Stück auf Papier.',
    },
    tuner: {
      title: 'In welche Richtung, und was dann zu tun ist',
      lead: 'Der Bildschirm Stimmgerät beantwortet zwei Fragen, die ein Kind am Anfang allein nicht beantworten kann: Welchen Ton spiele ich, und ist er sauber?',
    },
    notes: {
      title: 'Lesen, Hören, lange Töne und Tonleitern als Spiele',
      lead: 'Der Bildschirm Noten hat vier kurze Spiele. Zwei werden mit dem Finger auf den Notenlinien gespielt und zwei mit der Flöte.',
    },
    fingers: {
      title: 'Jeder Griff, gezeichnet wie von einer Lehrkraft',
      lead: 'Der Bildschirm Griffe ist die Grifftabelle, die eine Lehrkraft von Hand aufschreibt, für jeden Ton, den die Flöte spielt.',
    },
  },
  cards: {
    write: {
      title: 'Ein Lied schreiben',
      does: 'Ihr Kind drückt die Buchstabentasten, und das Lied erscheint auf echten Notenlinien, mit Notennamen. Länger gehalten schreibt eine Taste eine längere Note, von der Sechzehntel bis zum ganzen Takt, dann von vorn. Eine blaue Linie zeigt, wohin die nächste Note kommt: Ein Tipp auf eine Note schreibt dahinter, ein zweiter ändert sie.',
      why: 'Die Noten stehen da wie in einem gedruckten Heft, passend zur Flötenschule. Die Länge kommt nur vom Halten der Taste, ohne Knöpfe für Notenwerte. Jede Taste zeigt genau die Note, die sie schreibt, samt Oktave: Die App rechnet die Oktave nie für Ihr Kind aus.',
      how: 'Ihr Kind kann ein paar Takte des Stücks der Woche in ein gespeichertes Lied abschreiben und dabei jeden Notennamen sagen, dann ein eigenes Lied schreiben. Etwas zu erfinden zeigt schnell, was eine lange Note, eine Pause oder ein Bindebogen bewirkt.',
      shotAlt:
        'Der Bildschirm Lieder: ein Lied aus sieben Noten auf Notenlinien mit ihren Namen darunter, die letzte wächst, solange ihre Taste gehalten wird, vier Oktavknöpfe, sieben Buchstabentasten und die Tasten für Vorzeichen, Bindebögen, Pausen und Atemzeichen.',
    },
    play: {
      title: 'Spielen: hören, wie es geht',
      does: '„Spielen“ zählt einen Takt ein und spielt dann das Lied mit dem Klang einer echten, aufgenommenen Flöte. Ein Tier hüpft von Note zu Note, und die Notenlinien gleiten darunter mit, sodass die klingende Note meist an einer Stelle bleibt.',
      why: 'Das Einzählen ist dasselbe wie bei „Hör mir zu“. Die Musik gleitet, während das Tier an seinem Platz bleibt, so lässt sich die klingende Note leicht verfolgen.',
      how: 'Einmal anhören und auf jede Note zeigen, wenn sie klingt. Noch einmal anhören, mit der Flöte in der Hand, und ohne zu blasen mitgreifen. Rauscht das Lied zu schnell vorbei, zuerst das Tempo senken.',
      shotAlt:
        '„Spielen“ mitten in einem Lied: ein Hase über der klingenden Note, ein gelbes Rechteck hinter dieser Note und ihrem Namen in der Namenszeile, und ein Stopp-Knopf.',
    },
    listen: {
      title: 'Hör mir zu: auf der echten Flöte spielen',
      does: 'Ihr Kind spielt das Lied auf der eigenen Flöte, während das Handy zuhört. Trittsteine zählen einen Takt ein, dann läuft das Lied und wartet nicht. Jede Note bekommt ein Zeichen: einen Stern, wenn sie stimmt, einen Pfeil für zu früh, zu spät, zu hoch oder zu tief, eine Sanduhr oder eine Hand für zu kurz oder zu lang.',
      why: 'Ein gleichmäßiger Puls und das Weiterspielen nach einem Fehler fehlen am Anfang am meisten, darum führt der Takt. Die Zeichen geben keine Punkte und werden nicht gespeichert. Hört die App den Klick nicht genau, lässt sie früh und spät weg. Pausen werden nie bewertet, und nichts wird aufgenommen.',
      how: 'Langsamer anfangen als nötig scheint, mit Schnecke oder Schildkröte, und tun, was die Worte über der Musik sagen. Kommen fast nur Sterne, das Tempo etwas erhöhen; nach „Probier es langsamer“ langsamer werden. Das Handy nahe an die Flöte stellen. Sitzt der Takt, die Glocke versuchen, die den Klick ausschaltet.',
      shotAlt:
        '„Hör mir zu“ kurz vor dem Ende eines Liedes: zwei Sterne, ein Pfeil nach rechts unter einer Note, die zu spät kam, ein Pfeil nach unten unter einer zu hohen und die Zeile „Ein bisschen tiefer“.',
    },
    speed: {
      title: 'Das Tempo und der Takt',
      does: 'Ein Tipp auf die Trommel über den Notenlinien öffnet genau dort den Ring des Metronoms: fünf Tiere von der Schnecke bis zum Gepard für das Tempo, − und + für zwei bis sechs Schläge im Takt und eine Glocke, die den Klick bei „Hör mir zu“ und beim Einzählen von „Spielen“ ein- oder ausschaltet.',
      why: 'Die App hat ein einziges Tempo: Ob hier oder auf dem Bildschirm Metronom eingestellt, es gilt für beide, und jedes gespeicherte Lied merkt sich sein eigenes. Die Glocke gibt es, weil ein leiser gestelltes Handy auch „Spielen“ stumm machen würde.',
      how: 'Das langsamste Tier wählen, bei dem Ihr Kind das ganze Lied ohne Anhalten spielen kann. Der Gepard kann warten. Die Schläge passend zum Stück einstellen und zusehen, wie die Taktstriche auf den Notenlinien mitwandern.',
      shotAlt:
        'Das Tempofeld der Flöte: vier Schlagblasen zwischen − und +, der Tempo-Ring mit seinen fünf Tieren und dem Hasen auf dem Knopf, eine Glocke und ein OK-Knopf.',
    },
    books: {
      title: 'Gespeicherte Lieder und die Liedersammlung',
      does: 'Sechs gespeicherte Lieder, jedes mit seiner Nummer von 1 bis 6 und den ersten Noten darunter. 📂 auf dem Reiter des Liedes holt ein neues, aus der Liedersammlung dieser Website oder als Datei vom Handy, an die Stelle des Liedes, das offen ist.',
      why: 'Ein Kind findet ein Lied an seiner Nummer, nie an einem Dateinamen, und die Schublade zeigt, in welches Lied das neue kommt, bevor etwas gewählt wird.',
      how: 'Die Unterrichtsstücke dort aufbewahren. Eine Lehrkraft kann ein Stück aus einem Notenprogramm als MusicXML speichern und mitgeben. Die App übernimmt einstimmige Lieder und sagt, wenn eine Datei etwas enthält, das sie noch nicht schreiben kann. Ein neues Lied ersetzt das offene; 🗑️ unter dem Schlüssel leert es vorher.',
      shotAlt:
        'Die Schublade „Gespeicherte Lieder“ unter dem Reiter des Liedes: sechs Lieder, jedes mit seiner Nummer; das erste, offen und blau, zeigt seine ersten Noten, die anderen sind leer.',
    },
    ring: {
      title: 'Der Ring der Tiere',
      does: 'Ihr Kind zieht den gelben Knopf um den Ring oder tippt auf ein Tier: Schnecke, Schildkröte, Ente, Hase oder Gepard. − und + stellen zwei bis sechs Schläge im Takt ein, und der erste Schlag klingt höher. Das Tier hüpft auf jedem hörbaren Schlag. Das Metronom klickt auch neben einer anderen App weiter und hält per Benachrichtigung an.',
      why: 'Italienische Tempoangaben und Schläge pro Minute sind Fachwörter, die ein Grundschulkind nicht kennt, darum sind die Tempos fünf Tiere, mit der Zahl des Tempos in der Mitte des Rings. Es gibt keine Unterteilungen und außer Tempo und Schlägen nichts einzustellen.',
      how: 'Für alles nutzen, was nicht in der App ist: Tonleitern, lange Töne, die Flötenschule. Den Rhythmus zum Klick klatschen oder sprechen, bevor er gespielt wird, und bei einem langsamen Tier bleiben, bis das Stück gleichmäßig klingt.',
      shotAlt:
        'Der Bildschirm Metronom beim Spielen: die Schläge eines Takts als Blasen, das Tier auf der, die gerade klingt, und der Tempo-Ring mit Schnecke, Schildkröte, Ente, Hase und Gepard.',
    },
    which: {
      title: 'Welcher? Den gespielten Ton benennen',
      does: 'Ihr Kind spielt irgendeinen Ton. Das Stimmgerät benennt ihn und lässt eine Blase über oder unter dem Ring des Tons schweben, mit seinem Griff darunter. Liegt der Ton daneben, sagt eine Zeile, wohin die Flöte ein bisschen zu drehen ist, nach innen oder nach außen. Landet die Blase in ihrem Ring, sagt die Zeile „Perfekt!“.',
      why: 'Eine Nadel und eine Zahl sagen einem Kind am Anfang, dass etwas nicht stimmt, aber nicht, was zu tun ist. Darum zeigt das Stimmgerät keine Zahlen: Es sagt, wohin der Ton abweicht und was zu ändern ist. Es ist auch etwas großzügiger als ein Profi-Stimmgerät, denn der Ton eines Kindes wackelt.',
      how: 'Nutzen Sie es, wenn ein Ton seltsam klingt: Ist es überhaupt der Ton, den Ihr Kind spielen wollte? Nennt das Stimmgerät einen anderen, den Griff auf dem Bildschirm Griffe nachsehen. Um einen langen, ruhigen Ton nahe am Handy bitten.',
      shotAlt:
        'Die Ansicht „Welcher?“ des Stimmgeräts hört ein a¹, das ein bisschen zu tief ist: die Blase unter ihrem Ring, ein Pfeil nach oben, die Zeile „Dreh die Flöte ein bisschen nach außen“ und der Griff für a¹.',
    },
    tune: {
      title: 'Stimmen: ein Ton, gehalten, bis er zu Hause ist',
      does: 'Ihr Kind wählt mit den Pfeilen einen Ton, tippt auf den Ring, um ihn zu hören, spielt ihn und lenkt die Blase nach Hause. Jeder Ton vom tiefen c¹ an drei Oktaven hinauf ist da, mit seinem Griff. Bei a¹ spricht die Zeile vom Kopfstück, bei anderen Tönen vom Drehen der Flöte; ein falscher Ton bekommt „Prüf deine Finger“.',
      why: 'Ein gewählter Ton hält das Ziel still. Ein falscher Ton verschiebt es nicht: Er erscheint in seiner eigenen Farbe oben oder unten im Fenster und sieht anders aus als ein unsauberer. Eine Oktave darüber oder darunter verlangt sanftere oder schnellere Luft, denn Überblasen wird mit der Luft behoben.',
      how: 'Jede Übungszeit hier beginnen, mit einem langen a¹. Dann die zwei oder drei Töne des Stücks wählen, die unsauber klingen, und jeden halten, bis er nach Hause kommt: lange Töne üben, mit einem Ziel vor Augen.',
      shotAlt:
        'Die Ansicht „Stimmen“ des Stimmgeräts: a¹ in seinem Ring zwischen den beiden Pfeilen, die den Ton wählen, die Zeile „Spiel a1“ und darunter der Griff für a¹.',
    },
    howtotune: {
      title: 'So wird die Flöte gestimmt',
      does: 'Vier Bildkarten: erst die Flöte anwärmen; auf a¹ stimmen, indem man das Kopfstück um eine Münzdicke hineinschiebt oder herauszieht; jeden Ton prüfen; und was zu tun ist, wenn ein Ton noch daneben liegt. Ein Tipp auf die Zeile des Stimmgeräts öffnet sie, sobald sie vom Kopfstück oder vom Drehen der Flöte spricht.',
      why: 'Zu wissen, dass ein Ton zu tief ist, sagt einem Kind am Anfang nicht, was an der Flöte zu ändern ist, darum zeigen es die Karten. Jede ist ein Bild mit ein oder zwei Sätzen, denn das Kind, das die Flöte hält, muss sie selbst lesen.',
      how: 'Alle vier Karten einmal durchgehen, mit der Flöte in der Hand. Danach sind die ersten zwei der Ablauf vor jeder Übungszeit: ein paar lange Töne zum Anwärmen, dann a¹.',
      shotAlt:
        'Die zweite Karte von „So stimmst du die Flöte“: zwei Zeichnungen einer Flöte, eine mit hineingeschobenem und eine mit herausgezogenem Kopfstück, über den Worten „Stimm auf a1“.',
    },
    find: {
      title: 'Finden: vom Namen zum Platz',
      does: 'Der Name einer Note erscheint, und Ihr Kind schiebt einen Finger auf den Notenlinien hinauf und hinunter zu ihrer Linie oder ihrem Zwischenraum und lässt dann los. Zehn Noten sind eine Runde. Treffer in Folge zünden Flammen an, und die Runde endet mit einem Pokal.',
      why: 'Auf dem Bildschirm stehen keine Zahlen: Eine Runde endet mit einem Pokal und den Tasten der gefragten Noten, ohne Punktzahl. Eine abgebrochene Berührung zählt nicht als Antwort, und eine Note, die oft genug beim ersten Mal gefunden wird, bekommt einen Stern auf ihrer Taste.',
      how: 'Eine Runde am Tag ist genug. Mit „Wählen“ die Runde auf die Noten des aktuellen Stücks beschränken und eine neue Note hinzufügen, sobald die Lehrkraft es tut.',
      shotAlt:
        'Das Spiel Finden: die gefragte Note, auf den Notenlinien gefunden, mit „Genau!“, vier Flammen für vier Treffer in Folge und vier Sternen für die Runde bis hierher.',
    },
    hear: {
      title: 'Hören: vom Klang aufs Papier',
      does: 'Das Handy spielt eine kurze Phrase und zeigt ihre erste Note auf den Notenlinien. Ihr Kind schreibt den Rest nach Gehör, Note für Note, mit demselben Schieben und Loslassen. Der Lautsprecher-Knopf spielt die Phrase noch einmal, so oft wie nötig.',
      why: 'Die Notenlinien und das Schieben sind die von Finden; die Noten kommen nach Gehör. Phrasen beginnen mit zwei Noten, wachsen auf vier, wenn sie gelingen, und schrumpfen nach einem Fehler wieder. Sie gehen in Schritten und Terzen, denn am Anfang hört man Schritte lange vor Sprüngen.',
      how: 'Ihr Kind die Phrase nachsingen lassen, bevor es sie aufschreibt. Noch einmal anhören ist immer erlaubt. Anfangs nur wenige Noten in „Wählen“ einschalten.',
      shotAlt:
        'Das Spiel Hören: die erste Note einer Phrase auf den Notenlinien, ein Feld mit einem Fragezeichen für die nächste und der Lautsprecher-Knopf, der die Phrase noch einmal spielt.',
    },
    hold: {
      title: 'Halten: lange Töne mit einem Ballon',
      does: 'Ihr Kind spielt den Ton auf dem Ballon und hält ihn. Der Ballon wächst, solange dieser Ton klingt, und platzt, wenn er voll ist, nach einem Takt aus vier langsamen Schlägen. Bricht der Ton ab, sinkt er für einen neuen Versuch zurück. Ein anderer Ton lässt nichts wachsen, und die Zeile sagt, was zu ändern ist. Darüber steht der Griff.',
      why: 'Lautstärke, Stimmung und Halten über voll hinaus werden nie bewertet, und jeder Ballon verlangt denselben ganzen Takt. Wird der Ton gepresst, zittert der Ballon, und die Zeile sagt „Sanftere Luft“.',
      how: 'Eine Runde am Anfang der Übungszeit spielen, gleich nach dem Stimmen. Einatmen, wenn die Zeile „Einatmen“ sagt, dann leise und gleichmäßig spielen. Mit „Wählen“ die Töne aussuchen und die neuen dazunehmen.',
      shotAlt: 'Das Spiel Halten: ein Ballon mit g¹, fast in voller Größe, die Zeile „Sanft und ruhig“ und darüber der Griff für g¹.',
    },
    scales: {
      title: 'Tonleitern: auswendig, Ton für Ton',
      does: 'Ihr Kind spielt auf der Flöte eine Tonleiter oder einen Dreiklang, und nur der erste Ton ist vorgegeben. Jeder richtige Ton erscheint auf den Notenlinien, und das Spiel wartet auf den nächsten. Bei einem falschen steht da „Versuch’s noch mal“. Nach dem zweiten Fehler zeigt das Spiel den Ton und seinen Griff, und es geht weiter.',
      why: 'Geübt wird nur eines, das Gedächtnis: welche Töne kommen und in welcher Reihenfolge, hinauf und zurück. Darum klickt nichts, und Rhythmus, Lautstärke und Klang werden nicht bewertet. Für eine Tonleiter im Takt, mit allen Noten vor Augen, öffnen Sie eine aus der Liedersammlung und tippen auf „Hör mir zu“.',
      how: 'Mit der Tonleiter aus dem Unterricht anfangen, über eine Oktave. Das Spiel öffnet sich mit vier Bildern: Tonleitern, Dreiklänge, chromatische Tonleitern und Septakkorde. Eines antippen, dann einen Sticker, und los geht’s. Ein Tipp auf den Namen macht die Tonleiter länger. Eine Runde ohne gezeigten Ton füllt ein Stück ihres Stickers.',
      shotAlt:
        'Das Spiel Tonleitern: G-Dur über eine Oktave, die ersten Töne auf den Notenlinien, ein Platz mit Fragezeichen für den nächsten und die Zeile „Spiel den nächsten Ton“.',
    },
    pick: {
      title: 'Wählen: die Noten aussuchen',
      does: '„Wählen“ öffnet alle fünfzehn Noten, nach denen die Spiele fragen können, vom c¹ an zwei Oktaven hinauf. Ein Tipp schaltet eine Note ein oder aus, und ein Schalter entscheidet, ob eine Note klingt, wenn sie gefunden ist.',
      why: 'Welche Noten geübt werden, entscheiden das Kind und die Lehrkraft, darum fügt die App nie von selbst eine Note hinzu.',
      how: 'Die Noten einschalten, die Ihr Kind im Unterricht kennengelernt hat, und keine anderen. Dieselbe Auswahl gilt für die drei Spiele Finden, Hören und Halten, also üben auch Hören und Halten diese Noten.',
      shotAlt: 'Die Notenauswahl: fünfzehn Notentasten mit c¹ bis g¹ eingeschaltet, ein Schalter für den Klang und ein OK-Knopf.',
    },
    chart: {
      title: 'Die Grifftabelle',
      does: 'Ihr Kind tippt auf einen Buchstaben, mit ♯♭ für ein Kreuz oder ein b, und sieht diese Note in jeder Oktave, die die Flöte spielt: auf Notenlinien, mit Namen und als Klappen der Flöte, die zu drückenden ausgefüllt. Linke und rechte Hand sind beschriftet. Ein Tipp auf eine Tabelle öffnet diese Note im Stimmgerät.',
      why: 'Sie ist so gezeichnet, wie Flötenlehrkräfte Griffe für die Kinder, die sie unterrichten, von Hand aufschreiben: jede Klappe einer Querflöte dort, wo das handgeschriebene Blatt sie hat, die Trillerklappen eingeschlossen.',
      how: 'Öffnen Sie sie, wann immer Ihr Kind bei einer Note des Stücks unsicher ist, tippen Sie dann auf die Tabelle und prüfen Sie die Note im Stimmgerät.',
      shotAlt:
        'Der Bildschirm Griffe: g¹, g² und g³, jedes auf kleinen Notenlinien neben den Klappen der Flöte, die zu drückenden ausgefüllt, und darunter die Buchstabentasten.',
    },
  },
  corner: {
    nav: 'Für Erwachsene',
    title: 'Eine Ecke für Erwachsene',
    lead: 'Ein Ort in der App ist für Sie gedacht, nicht für Ihr Kind. Er versteckt sich hinter dem Roboter oben auf dem Bildschirm.',
    card: 'Die Mitwirkenden: den Roboter gedrückt halten',
    parts: {
      has: 'Was darin steht',
      why: 'Warum es versteckt ist',
      how: 'Wie Sie es nutzen',
    },
    has: 'Halten Sie den Roboter oben in der App gedrückt, und die Mitwirkenden öffnen sich, mit der Version der App, der Adresse dieser Website als Link und den Namen hinter der App und ihren Klängen.',
    why: 'Langes Drücken ist der Weg für Erwachsene. Ein kurzer Tipp auf den Roboter ist für Ihr Kind: Er startet die Tour durch den geöffneten Bildschirm. Die Mitwirkenden sind für Sie da, und nichts darin ist ein Bedienelement für Ihr Kind.',
    how: 'Sehen Sie hier die Version nach, wenn Sie ein Problem melden, und tippen Sie auf die Adresse, um diese Website zu öffnen. Neue Stücke kommen über 📂 auf dem Bildschirm Lieder herein.',
    shotAlt:
      'Die Mitwirkenden über dem Bildschirm Lieder: Name und Version der App, die Adresse der Website, das Copyright, die Zeilen zum Roboter und zu den Klängen von Flöte und Klavier, und ein OK-Knopf.',
    feedback: {
      title: 'Erzählen Sie uns, wie es läuft',
      text: 'Wo kam Ihr Kind nicht weiter, und was hat ihm Spaß gemacht? Liebe Eltern und Flötenlehrkräfte, ein, zwei Sätze genügen.',
      link: 'Schreiben Sie uns',
    },
  },
  toChapters: 'Alle Kapitel',
  cta: {
    title: 'Probieren Sie es beim nächsten Üben aus',
    text: 'Flute Assistant ist kostenlos, ohne Werbung und ohne Konto.',
  },
};
