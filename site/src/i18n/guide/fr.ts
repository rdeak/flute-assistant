// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

import type { Guide } from '../types';

// The practice guide in French, written to a parent or a flute teacher (vous), from the English one: each card tells
// one view of the app as its picture shows it, every reason comes from the app's own design record, nobody is named and
// nothing is promised. No child is gendered: no adjective or participle agrees with "votre enfant", what the child does
// is often said with "on", and a beginner is "quand on débute"; a teacher is "enseignant", in the masculine. What the app names, and what a line in it says, is the app's own French
// (values-fr/strings.xml). A no-break space (U+00A0) stands before : ; ! ? » and after «, as on the Play listing.
export const guideFr: Guide = {
  meta: {
    title: 'Comment Flute Assistant aide à travailler la flûte',
    description:
      'Pour parents et enseignants de flûte : ce que fait chaque écran de Flute Assistant, pourquoi, comment s’en servir à la maison et ce qu’il fait travailler.',
  },
  nav: 'Guide d’entraînement',
  title: 'Comment Flute Assistant aide à s’entraîner',
  lead: 'Un tour de chaque écran : à quoi il sert, pourquoi il marche ainsi et comment en tirer le meilleur à la maison. Pour les parents et les enseignants de flûte. Vous ne savez pas quoi faire dans l’appli ? Touchez le robot en haut, et il fait visiter l’écran ouvert à votre enfant.',
  routine: {
    title: 'Un court entraînement, du début à la fin',
    lead: 'Voici une façon de faire, de l’échauffement au dernier jeu. L’écran reste allumé tant qu’on joue. Touchez une étape pour en lire plus.',
    steps: {
      tune: 'Réchauffer la flûte et l’accorder sur le La³.',
      hold: 'Quelques notes longues, un ballon pour chacune.',
      play: 'Écouter le morceau du jour en suivant les notes.',
      listen: 'Jouer le morceau en mesure et corriger ce que disent les signes.',
      find: 'Finir par une manche de lecture de notes.',
      chart: 'Regarder le doigté dès qu’une note fait hésiter.',
    },
  },
  parts: {
    does: 'Ce que fait votre enfant',
    why: 'Pourquoi ça marche ainsi',
    how: 'Comment s’en servir',
    practises: 'Ce que ça fait travailler',
  },
  skills: {
    beat: 'Une pulsation régulière',
    lengths: 'La durée des notes',
    reading: 'La lecture des notes',
    ear: 'L’oreille',
    intune: 'Jouer juste',
    tone: 'Le son et le souffle',
    fingerings: 'Les doigtés',
    slurs: 'Lié et détaché',
    piece: 'Jouer un morceau jusqu’au bout',
    memory: 'Jouer de mémoire',
  },
  chapters: {
    flute: {
      title: 'Le morceau : sur le papier, à l’oreille, à la flûte',
      lead: 'L’écran Chansons est la maison d’un morceau. On l’écrit, on l’écoute, puis on le joue sur la vraie flûte pendant que le téléphone écoute. À l’installation, Twinkle, Twinkle attend déjà avec un piano qui l’accompagne, et un appui sur le robot donne de l’aide sur la vue ouverte.',
    },
    metronome: {
      title: 'Une pulsation qui porte un nom d’animal',
      lead: 'L’écran Métronome tient la mesure pour tout ce qui se joue en dehors de l’appli : les gammes, la méthode, un morceau sur papier.',
    },
    tuner: {
      title: 'De quel côté, et quoi faire',
      lead: 'L’écran Accordeur répond à deux questions auxquelles on ne sait pas répondre sans aide quand on débute : quelle note je joue, et est-elle juste ?',
    },
    notes: {
      title: 'Lecture, écoute, notes longues et gammes, en jouant',
      lead: 'L’écran Notes propose quatre petits jeux. Deux se jouent du doigt sur la portée et deux à la flûte.',
    },
    fingers: {
      title: 'Chaque doigté, dessiné comme le dessine un enseignant',
      lead: 'L’écran Doigtés est le tableau de doigtés qu’un enseignant écrit à la main, pour chaque note que joue la flûte.',
    },
  },
  cards: {
    write: {
      title: 'Écrire une chanson',
      does: 'Votre enfant appuie sur les touches des notes, et la chanson s’écrit sur une vraie portée, avec le nom des notes. Plus on tient une touche, plus la note est longue, de la double croche à la mesure entière, puis cela recommence. Une ligne bleue montre où ira la note suivante : toucher une note écrit après elle, un second toucher la change.',
      why: 'La portée s’écrit comme dans un livre imprimé, elle correspond donc à la méthode. La durée vient seulement du temps d’appui, sans boutons de figures. Chaque touche montre exactement la note qu’elle écrit, octave comprise : l’appli ne choisit jamais l’octave à la place de votre enfant.',
      how: 'On peut recopier quelques mesures du morceau de la semaine dans une chanson sauvegardée en disant le nom de chaque note, puis en écrire une à soi. En inventer une fait vite entendre ce que font une note longue, un silence ou une liaison.',
      shotAlt:
        'L’écran Chansons : une chanson de sept notes sur une portée avec leurs noms dessous, la dernière qui grandit tant que sa touche reste enfoncée, quatre boutons d’octave, sept touches de notes et les touches des altérations, liaisons, silences et respirations.',
    },
    play: {
      title: 'Jouer : entendre comment ça sonne',
      does: '« Jouer » compte une mesure, puis joue la chanson avec le son d’une vraie flûte enregistrée. Un animal saute de note en note et la portée glisse sous lui, si bien que la note qui sonne reste presque toujours au même endroit de l’écran.',
      why: 'Le décompte est le même que pour « Écoute-moi ». La musique glisse pendant que l’animal reste en place, ce qui rend facile à suivre la note qui sonne.',
      how: 'Écouter une fois en montrant chaque note quand elle sonne. Écouter encore, flûte en main, en posant les doigtés sans souffler. Si la chanson passe trop vite pour être suivie, baisser d’abord la vitesse.',
      shotAlt:
        '« Jouer » au milieu d’une chanson : un lapin au-dessus de la note qui sonne, un rectangle jaune derrière cette note et son nom dans la ligne des noms, et un bouton Arrêter.',
    },
    listen: {
      title: 'Écoute-moi : la jouer sur la vraie flûte',
      does: 'On joue la chanson sur sa propre flûte pendant que le téléphone écoute. Des pierres comptent une mesure, puis la chanson part et n’attend pas. Chaque note reçoit un signe : une étoile si elle est juste, une flèche si elle arrive tôt ou tard, trop aiguë ou trop grave, un sablier ou une main si elle est trop courte ou trop longue.',
      why: 'Une pulsation régulière, et continuer après une erreur, voilà ce qui manque le plus quand on débute : c’est donc la mesure qui mène. Les signes ne donnent pas de points et ne sont pas gardés. Si l’appli ne sait pas quand le clic a été entendu, elle ne dit ni tôt ni tard. Les silences ne sont jamais jugés, rien n’est enregistré.',
      how: 'Commencer plus lentement que nécessaire, avec l’escargot ou la tortue, et faire ce que disent les mots au-dessus de la musique. S’il ne vient presque que des étoiles, monter un peu la vitesse ; après « Essaie plus lentement », ralentir. Poser le téléphone près de la flûte. Pulsation solide ? Essayer la cloche qui coupe le clic.',
      shotAlt:
        '« Écoute-moi » vers la fin d’une chanson : deux étoiles, une flèche vers la droite sous une note arrivée en retard, une flèche vers le bas sous une note trop aiguë et la ligne « Un peu plus grave ».',
    },
    speed: {
      title: 'La vitesse et la mesure',
      does: 'Un toucher sur le tambour au-dessus de la portée ouvre sur place l’anneau du métronome : cinq animaux, de l’escargot au guépard, pour la vitesse, − et + pour deux à six temps par mesure, et une cloche qui active ou coupe le clic dans « Écoute-moi » et dans le décompte de « Jouer ».',
      why: 'L’appli n’a qu’une vitesse : changée ici ou sur l’écran Métronome, elle change partout, et chaque chanson sauvegardée garde la sienne. La cloche existe parce que baisser le volume du téléphone couperait aussi « Jouer ».',
      how: 'Choisir l’animal le plus lent avec lequel la chanson entière se joue sans s’arrêter. Le guépard peut attendre. Régler les temps comme dans le morceau et regarder les barres de mesure de la portée bouger avec eux.',
      shotAlt:
        'Le panneau de vitesse de la flûte : quatre bulles de temps entre − et +, l’anneau du tempo avec ses cinq animaux et le lapin sur la molette, une cloche et un bouton OK.',
    },
    books: {
      title: 'Chansons sauvegardées et bibliothèque de chansons',
      does: 'Six chansons sauvegardées, chacune avec son numéro de 1 à 6 et ses premières notes dessous. 📂 sur l’onglet de la chanson en charge une nouvelle, depuis la bibliothèque de chansons de ce site ou un fichier du téléphone, à la place de celle qui est ouverte.',
      why: 'On retrouve une chanson à son numéro, jamais au nom d’un fichier, et le tiroir montre dans quelle chanson ira la nouvelle avant qu’on choisisse quoi que ce soit.',
      how: 'Y garder les morceaux du cours. Un enseignant peut enregistrer un morceau en MusicXML depuis un logiciel de partitions et l’envoyer à la maison. L’appli prend les chansons à une voix et prévient quand un fichier contient ce qu’elle ne sait pas encore écrire. Une nouvelle chanson remplace celle ouverte ; 🗑️ sous la clé la vide avant.',
      shotAlt:
        'Le tiroir « Chansons sauvegardées » sous l’onglet de la chanson : six chansons, chacune avec son numéro ; la première, ouverte et bleue, montre ses premières notes, les autres sont vides.',
    },
    ring: {
      title: 'L’anneau des animaux',
      does: 'On fait glisser la molette jaune autour de l’anneau, ou on touche un animal : escargot, tortue, canard, lapin ou guépard. − et + règlent deux à six temps par mesure, et le premier temps sonne plus aigu. L’animal saute à chaque temps entendu. Le métronome continue quand une autre appli est ouverte et s’arrête depuis sa notification.',
      why: 'Les indications italiennes de tempo et les battements par minute sont du jargon inconnu à l’école primaire : les vitesses sont donc cinq animaux, avec le nombre de la vitesse au centre de l’anneau. Il n’y a pas de subdivisions, ni rien d’autre à régler que la vitesse et les temps.',
      how: 'S’en servir pour tout ce qui n’est pas dans l’appli : gammes, notes longues, la méthode. Frapper ou dire le rythme avec le clic avant de le jouer, et rester sur un animal lent jusqu’à ce que le morceau sonne régulier.',
      shotAlt:
        'L’écran Métronome en marche : les temps d’une mesure en bulles, l’animal sur celle qui sonne, et l’anneau du tempo avec un escargot, une tortue, un canard, un lapin et un guépard.',
    },
    which: {
      title: 'Laquelle ? Nommer la note jouée',
      does: 'On joue n’importe quelle note. L’accordeur la nomme et fait flotter une bulle au-dessus ou au-dessous de l’anneau de la note, avec son doigté dessous. Si la note n’est pas juste, une ligne dit de quel côté tourner un peu la flûte, vers l’intérieur ou vers l’extérieur. Quand la bulle se pose dans son anneau, la ligne dit « Parfait ! ».',
      why: 'Une aiguille et un nombre disent que quelque chose ne va pas, mais pas quoi faire. L’accordeur ne montre donc aucun chiffre : il dit de quel côté la note s’écarte et quoi changer. Il est aussi un peu plus généreux qu’un accordeur professionnel sur ce qui compte comme juste, car le son tremble quand on débute.',
      how: 'Servez-vous-en quand une note sonne bizarrement : est-ce bien la note voulue ? Si l’accordeur en nomme une autre, cherchez le doigté sur l’écran Doigtés. Demandez une note longue et stable, près du téléphone.',
      shotAlt:
        'La vue « Laquelle ? » de l’accordeur entendant un La³ un peu bas : la bulle sous son anneau, une flèche vers le haut, la ligne « Tourne la flûte un peu vers l’extérieur » et le doigté du La³.',
    },
    tune: {
      title: 'Accorder : une note, tenue jusqu’à ce qu’elle rentre',
      does: 'On choisit une note avec les flèches, on touche l’anneau pour l’entendre, puis on la joue et on ramène la bulle à la maison. Toutes les notes sont là, du Do³ grave sur trois octaves, avec leur doigté. Sur le La³, la ligne parle de la tête de la flûte, ailleurs de tourner la flûte ; une fausse note reçoit « Vérifie tes doigts ».',
      why: 'Une note choisie garde la cible immobile. Une fausse note ne la déplace pas : elle apparaît dans sa propre couleur en haut ou en bas de la fenêtre, et ne se confond pas avec une note pas juste. L’octave au-dessus ou au-dessous demande un souffle plus doux ou plus rapide, car on corrige un son qui octavie avec le souffle.',
      how: 'Commencer chaque entraînement ici, par un La³ long. Puis choisir les deux ou trois notes du morceau qui sonnent faux et tenir chacune jusqu’à ce qu’elle rentre à la maison : des notes longues avec une cible sous les yeux.',
      shotAlt:
        'La vue « Accorder » de l’accordeur : La³ dans son anneau entre les deux flèches qui choisissent la note, la ligne « Joue La3 » et le doigté du La³ dessous.',
    },
    howtotune: {
      title: 'Comment accorder la flûte',
      does: 'Quatre cartes illustrées : réchauffer d’abord la flûte ; s’accorder sur le La³ en enfonçant ou en tirant la tête de l’épaisseur d’une pièce ; vérifier chaque note ; et quoi faire si une note reste fausse. Un toucher sur la ligne de l’accordeur les ouvre chaque fois qu’elle parle de la tête de la flûte ou de tourner la flûte.',
      why: 'Savoir qu’une note est basse ne dit pas quoi changer sur la flûte : les cartes le montrent. Chacune est un dessin avec une ou deux phrases, car c’est celui ou celle qui tient la flûte qui doit la lire.',
      how: 'Parcourir une fois les quatre cartes, flûte en main. Ensuite, les deux premières forment la routine d’avant chaque entraînement : quelques notes longues pour réchauffer la flûte, puis le La³.',
      shotAlt:
        'La deuxième carte de « Comment accorder la flûte » : deux dessins d’une flûte, l’un avec la tête enfoncée, l’autre avec la tête tirée, au-dessus des mots « Accorde sur le La3 ».',
    },
    find: {
      title: 'Trouver : du nom à la place',
      does: 'Le nom d’une note apparaît, on fait glisser un doigt de haut en bas sur la portée jusqu’à sa ligne ou son interligne, puis on lâche. Dix notes font une manche. Les bonnes réponses d’affilée allument des flammes, et la manche se termine par une coupe.',
      why: 'Aucun chiffre à l’écran : une manche se termine par une coupe et les touches des notes demandées, sans score. Un toucher annulé ne compte pas comme réponse, et une note trouvée du premier coup assez souvent gagne une étoile sur sa touche.',
      how: 'Une manche par jour suffit. Avec « Choisir », la manche se limite aux notes du morceau en cours ; ajoutez une note quand l’enseignant le fait.',
      shotAlt:
        'Le jeu Trouver : la note demandée, trouvée sur la portée, avec « C’est ça ! », quatre flammes pour quatre bonnes réponses d’affilée et quatre étoiles pour la manche jusqu’ici.',
    },
    hear: {
      title: 'Écouter : du son au papier',
      does: 'Le téléphone joue une courte phrase et montre sa première note sur la portée. On écrit la suite d’oreille, note après note, en glissant et en lâchant comme dans Trouver. Le bouton haut-parleur rejoue la phrase autant de fois qu’il le faut.',
      why: 'La portée et le geste sont ceux de Trouver ; les notes arrivent par l’oreille. Les phrases commencent avec deux notes, passent à quatre quand elles sont réussies et raccourcissent après une erreur. Elles avancent par degrés et par tierces, car quand on débute, on entend les degrés bien avant les sauts.',
      how: 'Faire chanter la phrase avant de l’écrire. La réécouter est toujours permis. Au début, peu de notes dans « Choisir ».',
      shotAlt:
        'Le jeu Écouter : la première note d’une phrase sur la portée, une case avec un point d’interrogation pour la suivante et le bouton haut-parleur qui rejoue la phrase.',
    },
    hold: {
      title: 'Tenir : des notes longues avec un ballon',
      does: 'On joue la note du ballon et on la tient. Le ballon grandit tant que cette note sonne et éclate quand il est plein, après une mesure de quatre temps lents. Si la note s’arrête, il redescend pour un nouvel essai. Une autre note ne fait rien grandir, et la ligne dit quoi changer. Le doigté est au-dessus.',
      why: 'Le volume, la justesse et le fait de tenir au-delà du plein ne sont jamais jugés, et chaque ballon demande la même mesure entière. Quand le son est forcé, le ballon tremble et la ligne dit « Souffle plus doux ».',
      how: 'Faire une manche en début d’entraînement, juste après l’accord. Inspirer quand la ligne dit « Inspire », puis jouer doux et égal. Avec « Choisir », on choisit les notes ; ajoutez les nouvelles.',
      shotAlt: 'Le jeu Tenir : un ballon marqué Sol³ presque à sa taille pleine, la ligne « Doux et régulier » et le doigté du Sol³ au-dessus.',
    },
    scales: {
      title: 'Gammes : de mémoire, note après note',
      does: 'On joue à la flûte une gamme ou un arpège, et seule la première note est donnée. Chaque note juste apparaît sur la portée, et le jeu attend la suivante. Si ce n’est pas la bonne, la ligne dit « Essaie encore ». Après la deuxième erreur, le jeu montre la note et son doigté, et la gamme reprend de là.',
      why: 'On n’entraîne qu’une chose, la mémoire : quelles notes viennent et dans quel ordre, en montant et en descendant. Rien ne clique donc, et le rythme, le volume et le son ne sont pas jugés. Pour une gamme en mesure, toutes les notes sous les yeux, ouvrez-en une de la bibliothèque de chansons et appuyez sur « Écoute-moi ».',
      how: 'Commencer par la gamme donnée par l’enseignant, sur une octave. Le jeu s’ouvre sur quatre images : gammes, arpèges, chromatiques et septièmes. On en touche une, puis l’autocollant à jouer. Toucher le nom de la gamme l’allonge. Une manche sans aucune note montrée remplit une partie de son autocollant.',
      shotAlt:
        'Le jeu Gammes : Sol majeur sur une octave, les premières notes sur la portée, une place avec un point d’interrogation pour la suivante et la ligne « Joue la note suivante ».',
    },
    pick: {
      title: 'Choisir : choisir les notes',
      does: '« Choisir » ouvre les quinze notes que les jeux peuvent demander, du Do³ sur deux octaves. Un toucher allume ou éteint une note, et un interrupteur décide si une note sonne quand elle est trouvée.',
      why: 'Les notes travaillées se décident à la maison et avec l’enseignant : l’appli n’ajoute donc jamais une note d’elle-même.',
      how: 'Allumer seulement les notes vues en cours. Le même choix vaut pour les trois jeux Trouver, Écouter et Tenir : Écouter et Tenir font donc aussi travailler ces notes.',
      shotAlt: 'Le choix des notes : quinze touches de notes, de Do³ à Sol³ allumées, un interrupteur pour le son et un bouton OK.',
    },
    chart: {
      title: 'Le tableau des doigtés',
      does: 'On touche une note, avec ♯♭ pour un dièse ou un bémol, et on la voit dans chaque octave que joue la flûte : sur une portée, par son nom et en clés de flûte, celles à presser noircies. Main gauche et main droite sont indiquées. Un toucher sur un tableau ouvre cette note dans l’accordeur.',
      why: 'Il est dessiné comme les enseignants de flûte écrivent les doigtés à la main pour leurs élèves : chaque clé d’une flûte traversière là où la met la feuille manuscrite, clés de trille comprises.',
      how: 'Ouvrez-le dès qu’une note du morceau fait hésiter, puis touchez le tableau et vérifiez la note dans l’accordeur.',
      shotAlt:
        'L’écran Doigtés : Sol sur trois octaves, chacun sur une petite portée à côté des clés de la flûte, celles à presser noircies, et les touches des notes dessous.',
    },
  },
  corner: {
    nav: 'Pour les grands',
    title: 'Un coin pour les grands',
    lead: 'Un endroit de l’appli est pour vous, pas pour votre enfant. Il se cache derrière le robot en haut de l’écran.',
    card: 'Les crédits : appuyer longuement sur le robot',
    parts: {
      has: 'Ce qu’on y trouve',
      why: 'Pourquoi c’est caché',
      how: 'Comment s’en servir',
    },
    has: 'Appuyez longuement sur le robot en haut de l’appli et les crédits s’ouvrent, avec la version de l’appli, l’adresse de ce site en lien et les noms derrière l’appli et ses sons.',
    why: 'L’appui long est la porte des grands. Un appui court sur le robot est pour votre enfant : il lance la visite de l’écran ouvert. Les crédits sont pour vous, et rien dedans n’est une commande pour votre enfant.',
    how: 'Regardez-y la version quand vous signalez un problème, et touchez l’adresse pour ouvrir ce site. Les nouveaux morceaux entrent par 📂 sur l’écran Chansons.',
    shotAlt:
      'Les crédits au-dessus de l’écran Chansons : le nom et la version de l’appli, l’adresse du site, le copyright, les lignes sur le robot et sur les sons de la flûte et du piano, et un bouton OK.',
    feedback: {
      title: 'Dites-nous comment ça se passe',
      text: 'Où votre enfant a-t-il bloqué, et qu’est-ce qui lui a plu ? Parents et enseignants de flûte, une ou deux phrases suffisent.',
      link: 'Écrivez-nous',
    },
  },
  toChapters: 'Tous les chapitres',
  cta: {
    title: 'Essayez-la au prochain entraînement',
    text: 'Flute Assistant est gratuite, sans publicité et sans compte à créer.',
  },
};
